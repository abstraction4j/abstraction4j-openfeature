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
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import dev.openfeature.sdk.FeatureProvider;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.MergedAnnotation;
import org.springframework.core.annotation.MergedAnnotations;
import org.springframework.core.annotation.MergedAnnotations.SearchStrategy;
import org.springframework.core.env.Environment;
import org.springframework.util.Assert;
import org.springframework.util.StringUtils;

import dev.abstraction4j.openfeature.core.FlagDomain;

/**
 * The OpenFeature domains an application uses, read from bean definitions without
 * creating any bean: the domains of {@code FeatureProvider} beans (see
 * {@link ProviderDomain}), the {@link FlagDomain} of registered feature flag interfaces,
 * and the {@code abstraction4j.openfeature.clients} property. These are the domains that
 * get a {@code Client} bean.
 *
 * <p>
 * For libraries that contribute providers: read the known domains while bean definitions
 * are being registered, and register a provider bean definition for the domains that
 * {@link #withoutProvider() have no provider}, labeled with
 * {@link ProviderDomain#DOMAIN_ATTRIBUTE}. To see every feature flag interface and have
 * its providers registered with OpenFeature, read them in either of these:
 * <ul>
 * <li>an {@code ImportBeanDefinitionRegistrar} imported by a Spring Boot
 * auto-configuration ordered after
 * {@code dev.abstraction4j.openfeature.springboot.autoconfigure.OpenFeatureAutoConfiguration};</li>
 * <li>a {@code BeanDefinitionRegistryPostProcessor} that implements {@code Ordered} with
 * an order before {@link #PROVIDER_REGISTRATION_ORDER}, or {@code PriorityOrdered}.</li>
 * </ul>
 * Both run after feature flag interfaces are registered, which happens while
 * configuration classes are processed, and before the provider beans are read.
 *
 * @author Joe Chambers
 * @since 0.1.0
 */
public final class KnownDomains {

	/**
	 * The order of the {@code BeanDefinitionRegistryPostProcessor} that reads the
	 * provider bean definitions and registers the {@code Client} beans. A library's
	 * post-processor that registers providers must have an earlier order, that is, a
	 * lower value.
	 */
	public static final int PROVIDER_REGISTRATION_ORDER = Ordered.LOWEST_PRECEDENCE;

	static final String CLIENTS_PROPERTY = "abstraction4j.openfeature.clients";

	private static final String PROVIDER_DOMAIN_PROPERTY = "abstraction4j.openfeature.providers.%s.domain";

	private static final String PROVIDER_DEFAULT_PROPERTY = "abstraction4j.openfeature.providers.%s.default";

	private final Set<String> providerDomains;

	private final Set<String> featureFlagDomains;

	private final Set<String> clientDomains;

	private KnownDomains(Set<String> providerDomains, Set<String> featureFlagDomains, Set<String> clientDomains) {
		this.providerDomains = Collections.unmodifiableSet(providerDomains);
		this.featureFlagDomains = Collections.unmodifiableSet(featureFlagDomains);
		this.clientDomains = Collections.unmodifiableSet(clientDomains);
	}

	/**
	 * Read the known domains from the bean definitions registered so far.
	 * @param registry the registry, which must be the application's bean factory, as the
	 * one passed to an {@code ImportBeanDefinitionRegistrar} or a
	 * {@code BeanDefinitionRegistryPostProcessor} is
	 * @param environment the environment, for the properties
	 * @return the known domains
	 * @throws IllegalArgumentException if the registry isn't a
	 * {@link ConfigurableListableBeanFactory}
	 * @throws IllegalStateException if a provider bean declares a blank domain or an
	 * attribute of the wrong type
	 */
	public static KnownDomains of(BeanDefinitionRegistry registry, Environment environment) {
		Assert.notNull(registry, "'registry' must not be null");
		Assert.notNull(environment, "'environment' must not be null");
		Assert.isInstanceOf(ConfigurableListableBeanFactory.class, registry,
				"'registry' must be a ConfigurableListableBeanFactory");
		ConfigurableListableBeanFactory beanFactory = (ConfigurableListableBeanFactory) registry;
		Set<String> providerDomains = new LinkedHashSet<>();
		for (Provider provider : providers(beanFactory, environment)) {
			if (provider.domain() != null) {
				providerDomains.add(provider.domain());
			}
		}
		return new KnownDomains(providerDomains, featureFlagDomains(beanFactory), clientDomains(environment));
	}

	/**
	 * Return every known domain: the provider domains, then the feature flag domains,
	 * then the client domains.
	 * @return the domains, in that order
	 */
	public Set<String> all() {
		Set<String> all = new LinkedHashSet<>(this.providerDomains);
		all.addAll(this.featureFlagDomains);
		all.addAll(this.clientDomains);
		return Collections.unmodifiableSet(all);
	}

	/**
	 * Return the domains that a {@code FeatureProvider} bean is registered for.
	 * @return the domains
	 */
	public Set<String> providerDomains() {
		return this.providerDomains;
	}

	/**
	 * Return the domains of registered feature flag interfaces, from their
	 * {@link FlagDomain}.
	 * @return the domains
	 */
	public Set<String> featureFlagDomains() {
		return this.featureFlagDomains;
	}

	/**
	 * Return the domains listed in {@code abstraction4j.openfeature.clients}. The
	 * application may register their providers with the API directly, not as beans.
	 * @return the domains
	 */
	public Set<String> clientDomains() {
		return this.clientDomains;
	}

	/**
	 * Return the known domains that no {@code FeatureProvider} bean is registered for.
	 * @return the domains, in the order of {@link #all()}
	 */
	public Set<String> withoutProvider() {
		Set<String> domains = new LinkedHashSet<>(all());
		domains.removeAll(this.providerDomains);
		return Collections.unmodifiableSet(domains);
	}

	@Override
	public String toString() {
		return "KnownDomains[providers=" + this.providerDomains + ", featureFlags=" + this.featureFlagDomains
				+ ", clients=" + this.clientDomains + "]";
	}

	/**
	 * Resolve the domain and default flag of every {@code FeatureProvider} bean that is
	 * registered with OpenFeature: from {@link ProviderDomain}, then the properties, then
	 * the bean definition attributes.
	 * @param beanFactory the bean factory
	 * @param environment the environment
	 * @return the providers, without validating them against each other
	 */
	static List<Provider> providers(ConfigurableListableBeanFactory beanFactory, Environment environment) {
		List<Provider> providers = new ArrayList<>();
		for (String beanName : beanFactory.getBeanNamesForType(FeatureProvider.class, true, false)) {
			if (beanFactory.findAnnotationOnBean(beanName, DisableProviderRegistration.class, false) != null) {
				continue;
			}
			ProviderDomain annotation = beanFactory.findAnnotationOnBean(beanName, ProviderDomain.class, false);
			if (annotation != null) {
				if (!StringUtils.hasText(annotation.value())) {
					throw new IllegalStateException(
							"@ProviderDomain on provider bean '" + beanName + "' must name a domain");
				}
				providers.add(new Provider(beanName, annotation.value(), annotation.isDefault()));
				continue;
			}
			BeanDefinition definition = beanFactory.containsBeanDefinition(beanName)
					? beanFactory.getBeanDefinition(beanName) : null;
			String domainProperty = PROVIDER_DOMAIN_PROPERTY.formatted(beanName);
			String domain;
			if (environment.containsProperty(domainProperty)) {
				// A blank property takes the domain away, so it can override the
				// attribute.
				domain = environment.getProperty(domainProperty);
			}
			else {
				domain = attribute(definition, ProviderDomain.DOMAIN_ATTRIBUTE, String.class, beanName);
				if (domain != null && !StringUtils.hasText(domain)) {
					throw new IllegalStateException("Bean definition attribute " + ProviderDomain.DOMAIN_ATTRIBUTE
							+ " of provider bean '" + beanName + "' must name a domain");
				}
			}
			Boolean isDefault = environment.getProperty(PROVIDER_DEFAULT_PROPERTY.formatted(beanName), Boolean.class);
			if (isDefault == null) {
				isDefault = attribute(definition, ProviderDomain.DEFAULT_ATTRIBUTE, Boolean.class, beanName);
			}
			providers.add(new Provider(beanName, StringUtils.hasText(domain) ? domain.trim() : null,
					Boolean.TRUE.equals(isDefault)));
		}
		return providers;
	}

	private static <T> @Nullable T attribute(@Nullable BeanDefinition definition, String name, Class<T> type,
			String beanName) {
		Object value = (definition != null) ? definition.getAttribute(name) : null;
		if (value == null) {
			return null;
		}
		if (!type.isInstance(value)) {
			throw new IllegalStateException("Bean definition attribute " + name + " of provider bean '" + beanName
					+ "' must be a " + type.getSimpleName() + " but is a " + value.getClass().getName());
		}
		return type.cast(value);
	}

	static Set<String> featureFlagDomains(ConfigurableListableBeanFactory beanFactory) {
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

	static Set<String> clientDomains(Environment environment) {
		Set<String> domains = new LinkedHashSet<>();
		String[] listed = environment.getProperty(CLIENTS_PROPERTY, String[].class, new String[0]);
		for (String domain : listed) {
			if (StringUtils.hasText(domain)) {
				domains.add(domain.trim());
			}
		}
		// Indexed form, as Spring Boot writes lists in YAML.
		for (int i = 0; environment.containsProperty(CLIENTS_PROPERTY + "[" + i + "]"); i++) {
			String domain = environment.getProperty(CLIENTS_PROPERTY + "[" + i + "]");
			if (StringUtils.hasText(domain)) {
				domains.add(domain.trim());
			}
		}
		return domains;
	}

	/**
	 * A {@code FeatureProvider} bean to register with OpenFeature.
	 *
	 * @param beanName the bean name
	 * @param domain the domain, or {@code null} for none
	 * @param isDefault whether it is declared the default provider
	 */
	record Provider(String beanName, @Nullable String domain, boolean isDefault) {

	}

}
