/*
 * Copyright 2026-present the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package dev.abstraction4j.openfeature.spring;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import dev.openfeature.sdk.Client;
import dev.openfeature.sdk.FeatureProvider;
import dev.openfeature.sdk.OpenFeatureAPI;
import org.jspecify.annotations.Nullable;
import org.springframework.aot.generate.GenerationContext;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.aot.BeanRegistrationAotContribution;
import org.springframework.beans.factory.aot.BeanRegistrationAotProcessor;
import org.springframework.beans.factory.aot.BeanRegistrationCode;
import org.springframework.beans.factory.aot.BeanRegistrationCodeFragments;
import org.springframework.beans.factory.aot.BeanRegistrationCodeFragmentsDecorator;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.beans.factory.support.AutowireCandidateQualifier;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.beans.factory.support.BeanDefinitionRegistryPostProcessor;
import org.springframework.beans.factory.support.RegisteredBean;
import org.springframework.beans.factory.support.RootBeanDefinition;
import org.springframework.context.EnvironmentAware;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.MergedAnnotation;
import org.springframework.core.annotation.MergedAnnotations;
import org.springframework.core.annotation.MergedAnnotations.SearchStrategy;
import org.springframework.core.env.Environment;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.javapoet.ClassName;
import org.springframework.util.StringUtils;

import dev.abstraction4j.openfeature.core.FlagDomain;

/**
 * {@link BeanDefinitionRegistryPostProcessor} behind {@link EnableOpenFeature}. Registers
 * the {@link OpenFeatureAPI} bean if there is none, {@link OpenFeatureClients}, a
 * {@link Client} bean for the default provider and for every known domain, and the
 * {@link OpenFeatureLifecycle} that registers the provider beans with the API.
 *
 * <p>
 * Provider domains are resolved from bean definitions, without creating any bean, and
 * validated: two providers for one domain, or several providers without a domain and none
 * of them the default, fail. During Spring AOT processing it also contributes the runtime
 * hints each feature flag bean needs. Because it is a
 * {@link BeanRegistrationAotProcessor}, Spring leaves it out of the AOT-generated
 * context: the bean definitions it registers are generated at build time instead.
 *
 * @author Joe Chambers
 */
class OpenFeatureRegistrarPostProcessor
		implements BeanDefinitionRegistryPostProcessor, BeanRegistrationAotProcessor, EnvironmentAware, Ordered {

	static final String API_BEAN_NAME = "openFeatureAPI";

	static final String CLIENTS_BEAN_NAME = "openFeatureClients";

	static final String DEFAULT_CLIENT_BEAN_NAME = "openFeatureClient";

	static final String LIFECYCLE_BEAN_NAME = "openFeatureLifecycle";

	static final String CLIENTS_PROPERTY = "abstraction4j.openfeature.clients";

	private static final String PROVIDER_DOMAIN_PROPERTY = "abstraction4j.openfeature.providers.%s.domain";

	private Environment environment = new StandardEnvironment();

	@Override
	public void setEnvironment(Environment environment) {
		this.environment = environment;
	}

	@Override
	public void postProcessBeanDefinitionRegistry(BeanDefinitionRegistry registry) throws BeansException {
		// Spring always passes its DefaultListableBeanFactory here.
		if (!(registry instanceof ConfigurableListableBeanFactory beanFactory)) {
			throw new IllegalStateException("Expected a ConfigurableListableBeanFactory but got " + registry);
		}

		// Resolve everything first so the registry isn't modified mid-scan.
		boolean registerApi = beanFactory.getBeanNamesForType(OpenFeatureAPI.class, true, false).length == 0;
		List<Binding> providers = providerBindings(beanFactory);
		Set<String> domains = new LinkedHashSet<>();
		providers.stream().map(Binding::domain).filter((domain) -> !domain.isEmpty()).forEach(domains::add);
		domains.addAll(featureFlagsDomains(beanFactory));
		domains.addAll(configuredClients());

		if (registerApi) {
			RootBeanDefinition api = new RootBeanDefinition(OpenFeatureAPI.class);
			api.setFactoryMethodName("getInstance");
			// The API is a JVM-wide singleton: never shut it down with the context.
			api.setDestroyMethodName("");
			registry.registerBeanDefinition(API_BEAN_NAME, api);
		}
		if (!registry.containsBeanDefinition(CLIENTS_BEAN_NAME)) {
			RootBeanDefinition clients = new RootBeanDefinition(OpenFeatureClients.class);
			clients.setAutowireMode(RootBeanDefinition.AUTOWIRE_CONSTRUCTOR);
			registry.registerBeanDefinition(CLIENTS_BEAN_NAME, clients);
		}
		registerClient(registry, DEFAULT_CLIENT_BEAN_NAME, null);
		domains.forEach((domain) -> registerClient(registry, domain + "OpenFeatureClient", domain));
		if (!registry.containsBeanDefinition(LIFECYCLE_BEAN_NAME)) {
			RootBeanDefinition lifecycle = new RootBeanDefinition(OpenFeatureLifecycle.class);
			String[] beanNames = providers.stream().map(Binding::beanName).toArray(String[]::new);
			lifecycle.getConstructorArgumentValues().addIndexedArgumentValue(0, beanNames);
			lifecycle.getConstructorArgumentValues()
				.addIndexedArgumentValue(1, providers.stream().map(Binding::domain).toArray(String[]::new));
			// Create the providers first so they are destroyed after the lifecycle.
			lifecycle.setDependsOn(Arrays.stream(beanNames).distinct().toArray(String[]::new));
			lifecycle.setRole(BeanDefinition.ROLE_INFRASTRUCTURE);
			registry.registerBeanDefinition(LIFECYCLE_BEAN_NAME, lifecycle);
		}
	}

	private List<Binding> providerBindings(ConfigurableListableBeanFactory beanFactory) {
		Map<String, String> domainProviders = new LinkedHashMap<>();
		List<String> defaults = new ArrayList<>();
		List<String> withoutDomain = new ArrayList<>();
		for (String beanName : beanFactory.getBeanNamesForType(FeatureProvider.class, true, false)) {
			if (beanFactory.findAnnotationOnBean(beanName, DisableProviderRegistration.class, false) != null) {
				continue;
			}
			ProviderDomain annotation = beanFactory.findAnnotationOnBean(beanName, ProviderDomain.class, false);
			String domain = (annotation != null) ? annotation.value()
					: this.environment.getProperty(PROVIDER_DOMAIN_PROPERTY.formatted(beanName));
			if (annotation != null && !StringUtils.hasText(domain)) {
				throw new IllegalStateException(
						"@ProviderDomain on provider bean '" + beanName + "' must name a domain");
			}
			if (!StringUtils.hasText(domain)) {
				withoutDomain.add(beanName);
				continue;
			}
			String previous = domainProviders.putIfAbsent(domain, beanName);
			if (previous != null) {
				throw new IllegalStateException("Provider beans '" + previous + "' and '" + beanName
						+ "' are both registered for domain '" + domain + "'");
			}
			if (annotation != null && annotation.isDefault()) {
				defaults.add(beanName);
			}
		}
		String defaultProvider = defaultProvider(beanFactory, defaults, withoutDomain);

		List<Binding> bindings = new ArrayList<>();
		if (defaultProvider != null) {
			bindings.add(new Binding(defaultProvider, ""));
		}
		domainProviders.forEach((domain, beanName) -> bindings.add(new Binding(beanName, domain)));
		return bindings;
	}

	private static @Nullable String defaultProvider(ConfigurableListableBeanFactory beanFactory, List<String> defaults,
			List<String> withoutDomain) {
		List<String> candidates = new ArrayList<>(defaults);
		candidates.addAll(withoutDomain);
		if (defaults.size() > 1) {
			throw new IllegalStateException("Provider beans " + defaults
					+ " are all declared the default provider with @ProviderDomain(isDefault = true)");
		}
		if (candidates.size() <= 1) {
			return candidates.isEmpty() ? null : candidates.get(0);
		}
		List<String> primary = candidates.stream()
			.filter((beanName) -> beanFactory.getMergedBeanDefinition(beanName).isPrimary())
			.toList();
		String defaultProvider = (defaults.size() == 1) ? defaults.get(0)
				: (primary.size() == 1) ? primary.get(0) : null;
		List<String> unused = withoutDomain.stream().filter((beanName) -> !beanName.equals(defaultProvider)).toList();
		if (defaultProvider == null || !unused.isEmpty()) {
			throw new IllegalStateException("Provider beans " + candidates
					+ " have no domain, but only one can be the default provider; give the others a domain with"
					+ " @ProviderDomain, mark the default one @Primary, or exclude them with"
					+ " @DisableProviderRegistration");
		}
		return defaultProvider;
	}

	private static Set<String> featureFlagsDomains(ConfigurableListableBeanFactory beanFactory) {
		Set<String> domains = new LinkedHashSet<>();
		for (String beanName : beanFactory.getBeanDefinitionNames()) {
			if (beanFactory.getBeanDefinition(beanName)
				.getAttribute(FeatureFlagsScanner.FEATURE_FLAGS_INTERFACE_ATTRIBUTE) instanceof Class<?> type) {
				MergedAnnotation<FlagDomain> domain = MergedAnnotations.from(type, SearchStrategy.TYPE_HIERARCHY)
					.get(FlagDomain.class);
				if (domain.isPresent() && StringUtils.hasText(domain.getString("value"))) {
					domains.add(domain.getString("value"));
				}
			}
		}
		return domains;
	}

	private Set<String> configuredClients() {
		Set<String> domains = new LinkedHashSet<>();
		String[] listed = this.environment.getProperty(CLIENTS_PROPERTY, String[].class, new String[0]);
		for (String domain : listed) {
			if (StringUtils.hasText(domain)) {
				domains.add(domain.trim());
			}
		}
		// Indexed form, as Spring Boot writes lists in YAML.
		for (int i = 0; this.environment.containsProperty(CLIENTS_PROPERTY + "[" + i + "]"); i++) {
			String domain = this.environment.getProperty(CLIENTS_PROPERTY + "[" + i + "]");
			if (StringUtils.hasText(domain)) {
				domains.add(domain.trim());
			}
		}
		return domains;
	}

	private static void registerClient(BeanDefinitionRegistry registry, String beanName, @Nullable String domain) {
		if (registry.containsBeanDefinition(beanName)) {
			return;
		}
		RootBeanDefinition client = new RootBeanDefinition();
		client.setFactoryBeanName(CLIENTS_BEAN_NAME);
		client.setTargetType(Client.class);
		if (domain != null) {
			client.setFactoryMethodName("get");
			client.getConstructorArgumentValues().addIndexedArgumentValue(0, domain);
			client.addQualifier(new AutowireCandidateQualifier(FeatureClient.class, domain));
		}
		else {
			client.setFactoryMethodName("getDefault");
			client.setPrimary(true);
		}
		registry.registerBeanDefinition(beanName, client);
	}

	@Override
	public void postProcessBeanFactory(ConfigurableListableBeanFactory beanFactory) throws BeansException {
		// Everything is registered in postProcessBeanDefinitionRegistry.
	}

	@Override
	public @Nullable BeanRegistrationAotContribution processAheadOfTime(RegisteredBean registeredBean) {
		RootBeanDefinition definition = registeredBean.getMergedBeanDefinition();
		if (definition.getAttribute(FeatureFlagsScanner.FEATURE_FLAGS_INTERFACE_ATTRIBUTE) instanceof Class<?> type) {
			return new FeatureFlagsAotContribution(type);
		}
		if (registeredBean.getBeanClass() == FeatureFlagsDefaults.class) {
			return (generationContext, code) -> FeatureFlagsHints.registerDefaults(generationContext.getRuntimeHints(),
					definition.getConstructorArgumentValues());
		}
		return null;
	}

	@Override
	public int getOrder() {
		return Ordered.LOWEST_PRECEDENCE;
	}

	/**
	 * A provider bean bound to a domain, {@code ""} for the default provider.
	 *
	 * @param beanName the provider bean name
	 * @param domain the domain
	 */
	private record Binding(String beanName, String domain) {

	}

	/**
	 * Generates a feature flag bean's registration next to its interface, so that it can
	 * reference interfaces that aren't public, and registers the hints it needs.
	 */
	private static final class FeatureFlagsAotContribution implements BeanRegistrationAotContribution {

		private final Class<?> featureFlagsInterface;

		FeatureFlagsAotContribution(Class<?> featureFlagsInterface) {
			this.featureFlagsInterface = featureFlagsInterface;
		}

		@Override
		public BeanRegistrationCodeFragments customizeBeanRegistrationCodeFragments(GenerationContext generationContext,
				BeanRegistrationCodeFragments codeFragments) {
			return new BeanRegistrationCodeFragmentsDecorator(codeFragments) {

				@Override
				public ClassName getTarget(RegisteredBean registeredBean) {
					return ClassName.get(FeatureFlagsAotContribution.this.featureFlagsInterface);
				}

			};
		}

		@Override
		public void applyTo(GenerationContext generationContext, BeanRegistrationCode beanRegistrationCode) {
			FeatureFlagsHints.registerInterface(generationContext.getRuntimeHints(), this.featureFlagsInterface);
		}

	}

}
