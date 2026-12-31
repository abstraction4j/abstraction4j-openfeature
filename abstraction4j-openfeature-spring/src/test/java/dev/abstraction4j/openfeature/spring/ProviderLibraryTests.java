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
import java.util.List;
import java.util.Map;

import dev.openfeature.sdk.Client;
import dev.openfeature.sdk.OpenFeatureAPI;
import dev.openfeature.sdk.providers.memory.InMemoryProvider;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.beans.factory.support.BeanDefinitionRegistryPostProcessor;
import org.springframework.beans.factory.support.RootBeanDefinition;
import org.springframework.beans.factory.support.SimpleBeanDefinitionRegistry;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.EnvironmentAware;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.ImportBeanDefinitionRegistrar;
import org.springframework.context.annotation.Primary;
import org.springframework.core.Ordered;
import org.springframework.core.env.Environment;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.type.AnnotationMetadata;

import dev.abstraction4j.openfeature.core.FeatureFlag;
import dev.abstraction4j.openfeature.core.FeatureFlags;
import dev.abstraction4j.openfeature.core.FlagDomain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/**
 * Tests for libraries that register provider bean definitions in code: the
 * {@link ProviderDomain} attributes and {@link KnownDomains}.
 */
class ProviderLibraryTests {

	private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
		.withUserConfiguration(OpenFeatureWiringTests.IsolatedApiConfiguration.class);

	@Test
	void domainAttribute_registersProviderForDomainWithQualifiedClient() {
		this.contextRunner.withUserConfiguration(EnableWithDefault.class, BillingConsumer.class)
			.withInitializer((context) -> register(context.getBeanFactory(), "billingProvider",
					provider("billing", ProviderDomain.DOMAIN_ATTRIBUTE, "billing")))
			.run((context) -> {
				assertThat(context).hasNotFailed();
				OpenFeatureAPI api = context.getBean(OpenFeatureAPI.class);
				assertThat(api.getProvider("billing")).isSameAs(context.getBean("billingProvider"));
				assertThat(api.getProvider()).isSameAs(context.getBean("storefrontProvider"));
				assertThat(context).hasBean("billingOpenFeatureClient");
				assertThat(context.getBean(BillingConsumer.class).client.getStringValue("banner", "none"))
					.isEqualTo("billing");
			});
	}

	@Test
	void defaultAttribute_makesDomainProviderTheDefaultFromOneBean() {
		this.contextRunner.withUserConfiguration(EnableOnly.class)
			.withInitializer((context) -> register(context.getBeanFactory(), "billingProvider",
					provider("billing", ProviderDomain.DOMAIN_ATTRIBUTE, "billing", ProviderDomain.DEFAULT_ATTRIBUTE,
							true)))
			.run((context) -> {
				assertThat(context).hasNotFailed();
				OpenFeatureAPI api = context.getBean(OpenFeatureAPI.class);
				assertThat(api.getProvider()).isSameAs(context.getBean("billingProvider"));
				assertThat(api.getProvider("billing")).isSameAs(context.getBean("billingProvider"));
				assertThat(context.getBean(Client.class).getStringValue("banner", "none")).isEqualTo("billing");
			});
	}

	@Test
	void defaultAttributeWithoutDomain_isTheDefaultAndOtherProvidersNeedADomain() {
		this.contextRunner.withUserConfiguration(EnableWithDefault.class)
			.withInitializer((context) -> register(context.getBeanFactory(), "libraryProvider",
					provider("library", ProviderDomain.DEFAULT_ATTRIBUTE, true)))
			.run((context) -> assertThat(context).getFailure().hasMessageContaining("have no domain"));
		this.contextRunner.withUserConfiguration(EnableOnly.class)
			.withInitializer((context) -> register(context.getBeanFactory(), "libraryProvider",
					provider("library", ProviderDomain.DEFAULT_ATTRIBUTE, true)))
			.run((context) -> assertThat(context.getBean(OpenFeatureAPI.class).getProvider())
				.isSameAs(context.getBean("libraryProvider")));
	}

	@Test
	void annotation_winsOverPropertiesAndAttributes() {
		this.contextRunner.withUserConfiguration(AnnotatedLibraryProvider.class)
			.withPropertyValues("abstraction4j.openfeature.providers.annotatedProvider.domain=property",
					"abstraction4j.openfeature.providers.annotatedProvider.default=true")
			.run((context) -> {
				assertThat(context).hasNotFailed();
				OpenFeatureAPI api = context.getBean(OpenFeatureAPI.class);
				assertThat(api.getProvider("annotation")).isSameAs(context.getBean("annotatedProvider"));
				assertThat(context).doesNotHaveBean("propertyOpenFeatureClient")
					.doesNotHaveBean("attributeOpenFeatureClient");
				assertThat(api.getProvider()).isNotSameAs(context.getBean("annotatedProvider"));
			});
	}

	@Test
	void properties_winOverAttributes() {
		this.contextRunner.withUserConfiguration(EnableWithDefault.class)
			.withInitializer((context) -> register(context.getBeanFactory(), "libraryProvider",
					provider("library", ProviderDomain.DOMAIN_ATTRIBUTE, "attribute", ProviderDomain.DEFAULT_ATTRIBUTE,
							true)))
			.withPropertyValues("abstraction4j.openfeature.providers.libraryProvider.domain=property",
					"abstraction4j.openfeature.providers.libraryProvider.default=false")
			.run((context) -> {
				assertThat(context).hasNotFailed();
				OpenFeatureAPI api = context.getBean(OpenFeatureAPI.class);
				assertThat(api.getProvider("property")).isSameAs(context.getBean("libraryProvider"));
				assertThat(api.getProvider()).isSameAs(context.getBean("storefrontProvider"));
				assertThat(context).hasBean("propertyOpenFeatureClient").doesNotHaveBean("attributeOpenFeatureClient");
			});
	}

	@Test
	void blankDomainProperty_removesAttributeDomain() {
		this.contextRunner.withUserConfiguration(EnableOnly.class)
			.withInitializer((context) -> register(context.getBeanFactory(), "libraryProvider",
					provider("library", ProviderDomain.DOMAIN_ATTRIBUTE, "attribute")))
			.withPropertyValues("abstraction4j.openfeature.providers.libraryProvider.domain=")
			.run((context) -> {
				assertThat(context).hasNotFailed();
				assertThat(context.getBean(OpenFeatureAPI.class).getProvider())
					.isSameAs(context.getBean("libraryProvider"));
				assertThat(context).doesNotHaveBean("attributeOpenFeatureClient");
			});
	}

	@Test
	void singletonWithoutBeanDefinition_isRegisteredAsTheDefault() {
		InMemoryProvider provider = TestProviders.provider("banner", "singleton");
		this.contextRunner.withUserConfiguration(EnableOnly.class)
			.withInitializer((context) -> context.getBeanFactory().registerSingleton("singletonProvider", provider))
			.run((context) -> {
				assertThat(context).hasNotFailed();
				assertThat(context.getBean(OpenFeatureAPI.class).getProvider()).isSameAs(provider);
			});
	}

	@Test
	void invalidAttributes_failStartup() {
		this.contextRunner.withUserConfiguration(OpenFeatureWiringTests.DomainProvidersConfiguration.class)
			.withInitializer((context) -> register(context.getBeanFactory(), "libraryProvider",
					provider("library", ProviderDomain.DOMAIN_ATTRIBUTE, "checkout")))
			.run((context) -> assertThat(context).getFailure()
				.hasMessageContaining("are both registered for domain 'checkout'"));
		this.contextRunner.withUserConfiguration(OpenFeatureWiringTests.DefaultDomainProviderConfiguration.class)
			.withInitializer((context) -> register(context.getBeanFactory(), "libraryProvider",
					provider("library", ProviderDomain.DOMAIN_ATTRIBUTE, "shipping", ProviderDomain.DEFAULT_ATTRIBUTE,
							true)))
			.run((context) -> assertThat(context).getFailure()
				.hasMessageContaining("are all declared the default provider")
				.hasMessageContaining(ProviderDomain.DEFAULT_ATTRIBUTE));
		this.contextRunner.withUserConfiguration(EnableOnly.class)
			.withInitializer((context) -> register(context.getBeanFactory(), "libraryProvider",
					provider("library", ProviderDomain.DOMAIN_ATTRIBUTE, " ")))
			.run((context) -> assertThat(context).getFailure()
				.hasMessageContaining(ProviderDomain.DOMAIN_ATTRIBUTE + " of provider bean 'libraryProvider'"
						+ " must name a domain"));
		this.contextRunner.withUserConfiguration(EnableOnly.class)
			.withInitializer((context) -> register(context.getBeanFactory(), "libraryProvider",
					provider("library", ProviderDomain.DEFAULT_ATTRIBUTE, "yes")))
			.run((context) -> assertThat(context).getFailure()
				.hasMessageContaining("must be a Boolean but is a java.lang.String"));
	}

	@Test
	void knownDomains_tellsDomainsWithAndWithoutProvidersApart() {
		this.contextRunner.withUserConfiguration(KnownDomainsConfiguration.class)
			.withPropertyValues("abstraction4j.openfeature.clients=reports, shipping",
					"abstraction4j.openfeature.providers.storefrontProvider.domain=storefront")
			.run((context) -> {
				KnownDomains domains = KnownDomains.of((BeanDefinitionRegistry) context.getBeanFactory(),
						context.getEnvironment());

				assertThat(domains.providerDomains()).containsExactly("storefront", "shipping");
				assertThat(domains.featureFlagDomains()).containsExactly("billing", "shipping");
				assertThat(domains.clientDomains()).containsExactly("reports", "shipping");
				assertThat(domains.all()).containsExactly("storefront", "shipping", "billing", "reports");
				assertThat(domains.withoutProvider()).containsExactly("billing", "reports");
				assertThat(domains).hasToString("KnownDomains[providers=[storefront, shipping], featureFlags=[billing,"
						+ " shipping], clients=[reports, shipping]]");
			});
	}

	@Test
	void knownDomains_requiresBeanFactory() {
		assertThatIllegalArgumentException()
			.isThrownBy(() -> KnownDomains.of(new SimpleBeanDefinitionRegistry(), new StandardEnvironment()))
			.withMessageContaining("must be a ConfigurableListableBeanFactory");
	}

	@Test
	void libraryPostProcessor_registersProvidersForKnownDomains() {
		this.contextRunner.withUserConfiguration(LibraryConfiguration.class)
			.withPropertyValues("abstraction4j.openfeature.clients=reports")
			.run((context) -> {
				assertThat(context).hasNotFailed();
				LibraryPostProcessor library = context.getBean(LibraryPostProcessor.class);
				assertThat(library.seen).containsExactly("billing", "reports");
				OpenFeatureAPI api = context.getBean(OpenFeatureAPI.class);
				assertThat(api.getProvider("billing")).isSameAs(context.getBean("billingLibraryProvider"));
				assertThat(api.getProvider("reports")).isSameAs(context.getBean("reportsLibraryProvider"));
				assertThat(api.getProvider("shipping")).isSameAs(context.getBean("shippingProvider"));
				assertThat(context).doesNotHaveBean("shippingLibraryProvider");
				assertThat(context.getBean(BillingFlags.class).banner()).isEqualTo("billing library");
				assertThat(context.getBean(ShippingFlags.class).banner()).isEqualTo("shipping");
			});
	}

	private static void register(ConfigurableListableBeanFactory beanFactory, String beanName,
			RootBeanDefinition definition) {
		((BeanDefinitionRegistry) beanFactory).registerBeanDefinition(beanName, definition);
	}

	private static RootBeanDefinition provider(String banner, Object... attributes) {
		RootBeanDefinition definition = new RootBeanDefinition(InMemoryProvider.class,
				() -> TestProviders.provider("banner", banner));
		for (int i = 0; i < attributes.length; i += 2) {
			definition.setAttribute((String) attributes[i], attributes[i + 1]);
		}
		return definition;
	}

	@Configuration(proxyBeanMethods = false)
	@EnableOpenFeature
	static class EnableOnly {

	}

	@Configuration(proxyBeanMethods = false)
	@EnableOpenFeature
	static class EnableWithDefault {

		@Bean
		InMemoryProvider storefrontProvider() {
			return TestProviders.provider("banner", "storefront");
		}

	}

	static class BillingConsumer {

		final Client client;

		BillingConsumer(@FeatureClient("billing") Client client) {
			this.client = client;
		}

	}

	@Configuration(proxyBeanMethods = false)
	@EnableOpenFeature
	@Import(AnnotatedLibraryProvider.Registrar.class)
	static class AnnotatedLibraryProvider {

		static class Registrar implements ImportBeanDefinitionRegistrar {

			@Override
			public void registerBeanDefinitions(AnnotationMetadata metadata, BeanDefinitionRegistry registry) {
				RootBeanDefinition definition = new RootBeanDefinition(AnnotatedProvider.class);
				definition.setAttribute(ProviderDomain.DOMAIN_ATTRIBUTE, "attribute");
				definition.setAttribute(ProviderDomain.DEFAULT_ATTRIBUTE, true);
				registry.registerBeanDefinition("annotatedProvider", definition);
				registry.registerBeanDefinition("storefrontProvider", new RootBeanDefinition(InMemoryProvider.class,
						() -> TestProviders.provider("banner", "storefront")));
			}

		}

	}

	@ProviderDomain("annotation")
	static class AnnotatedProvider extends InMemoryProvider {

		AnnotatedProvider() {
			super(Map.of("banner", TestProviders.constant("annotation")));
		}

	}

	@FlagDomain("billing")
	interface BillingFlags extends FeatureFlags {

		@FeatureFlag(defaultString = "none")
		String banner();

	}

	@FlagDomain("shipping")
	interface ShippingFlags extends FeatureFlags {

		@FeatureFlag(defaultString = "none")
		String banner();

	}

	@Configuration(proxyBeanMethods = false)
	@EnableFeatureFlags(interfaces = { BillingFlags.class, ShippingFlags.class })
	static class KnownDomainsConfiguration {

		@Bean
		InMemoryProvider storefrontProvider() {
			return TestProviders.provider("banner", "storefront");
		}

		@Bean
		@Primary
		InMemoryProvider defaultProvider() {
			return TestProviders.provider("banner", "default");
		}

		@Bean
		@ProviderDomain("shipping")
		InMemoryProvider shippingProvider() {
			return TestProviders.provider("banner", "shipping");
		}

		@Bean
		@DisableProviderRegistration
		@ProviderDomain("disabled")
		InMemoryProvider disabledProvider() {
			return TestProviders.provider("banner", "disabled");
		}

	}

	@Configuration(proxyBeanMethods = false)
	@EnableFeatureFlags(interfaces = { BillingFlags.class, ShippingFlags.class })
	static class LibraryConfiguration {

		@Bean
		@ProviderDomain("shipping")
		InMemoryProvider shippingProvider() {
			return TestProviders.provider("banner", "shipping");
		}

		@Bean
		static LibraryPostProcessor libraryPostProcessor() {
			return new LibraryPostProcessor();
		}

	}

	/**
	 * A provider library's post-processor: registers a provider for each known domain
	 * that has none.
	 */
	static class LibraryPostProcessor implements BeanDefinitionRegistryPostProcessor, EnvironmentAware, Ordered {

		final List<String> seen = new ArrayList<>();

		private Environment environment = new StandardEnvironment();

		@Override
		public void setEnvironment(Environment environment) {
			this.environment = environment;
		}

		@Override
		public void postProcessBeanDefinitionRegistry(BeanDefinitionRegistry registry) {
			for (String domain : KnownDomains.of(registry, this.environment).withoutProvider()) {
				this.seen.add(domain);
				RootBeanDefinition definition = new RootBeanDefinition(InMemoryProvider.class,
						() -> TestProviders.provider("banner", domain + " library"));
				definition.setAttribute(ProviderDomain.DOMAIN_ATTRIBUTE, domain);
				registry.registerBeanDefinition(domain + "LibraryProvider", definition);
			}
		}

		@Override
		public void postProcessBeanFactory(ConfigurableListableBeanFactory beanFactory) {
		}

		@Override
		public int getOrder() {
			return KnownDomains.PROVIDER_REGISTRATION_ORDER - 1;
		}

	}

}
