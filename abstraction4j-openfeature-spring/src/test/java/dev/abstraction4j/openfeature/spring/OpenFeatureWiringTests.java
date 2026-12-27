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

import java.util.Map;
import java.util.concurrent.CountDownLatch;

import dev.openfeature.sdk.Client;
import dev.openfeature.sdk.EvaluationContext;
import dev.openfeature.sdk.Hook;
import dev.openfeature.sdk.ImmutableContext;
import dev.openfeature.sdk.NoOpProvider;
import dev.openfeature.sdk.OpenFeatureAPI;
import dev.openfeature.sdk.ProviderState;
import dev.openfeature.sdk.TransactionContextPropagator;
import dev.openfeature.sdk.providers.memory.InMemoryProvider;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.core.annotation.Order;

import static org.assertj.core.api.Assertions.assertThat;

class OpenFeatureWiringTests {

	private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
		.withUserConfiguration(IsolatedApiConfiguration.class);

	@Test
	void enableOpenFeature_registersApiClientsAndDefaultProvider() {
		this.contextRunner.withUserConfiguration(DefaultProviderConfiguration.class).run((context) -> {
			assertThat(context).hasNotFailed();
			OpenFeatureAPI api = context.getBean(OpenFeatureAPI.class);
			assertThat(api.getProvider()).isSameAs(context.getBean("storefrontProvider"));
			Client client = context.getBean(Client.class);
			assertThat(context).hasBean("openFeatureClient").hasSingleBean(OpenFeatureClients.class);
			assertThat(client).isSameAs(context.getBean(OpenFeatureClients.class).getDefault());
			assertThat(client.getStringValue("banner", "none")).isEqualTo("storefront");
		});
	}

	@Test
	void missingApiBean_registersGlobalApiWithoutShuttingItDown() {
		new ApplicationContextRunner().withUserConfiguration(DefaultProviderConfiguration.class).run((context) -> {
			assertThat(context.getBean(OpenFeatureAPI.class)).isSameAs(OpenFeatureAPI.getInstance());
			assertThat(OpenFeatureAPI.getInstance().getProvider()).isSameAs(context.getBean("storefrontProvider"));
		});

		assertThat(OpenFeatureAPI.getInstance().getProvider()).isInstanceOf(NoOpProvider.class);
	}

	@Test
	void domainProviders_getQualifiedClients() {
		this.contextRunner.withUserConfiguration(DomainProvidersConfiguration.class, ClientConsumer.class)
			.withPropertyValues("abstraction4j.openfeature.providers.pricingProvider.domain=pricing")
			.run((context) -> {
				assertThat(context).hasNotFailed();
				OpenFeatureAPI api = context.getBean(OpenFeatureAPI.class);
				assertThat(api.getProvider("checkout")).isSameAs(context.getBean("checkoutProvider"));
				assertThat(api.getProvider("pricing")).isSameAs(context.getBean("pricingProvider"));
				assertThat(context).hasBean("checkoutOpenFeatureClient").hasBean("pricingOpenFeatureClient");
				ClientConsumer consumer = context.getBean(ClientConsumer.class);
				assertThat(consumer.checkout.getStringValue("banner", "none")).isEqualTo("checkout");
				assertThat(consumer.pricing.getStringValue("banner", "none")).isEqualTo("pricing");
				assertThat(consumer.defaultClient.getStringValue("banner", "none")).isEqualTo("storefront");
			});
	}

	@Test
	void defaultAndDomainProvider_isRegisteredForBoth() {
		this.contextRunner.withUserConfiguration(DefaultDomainProviderConfiguration.class).run((context) -> {
			assertThat(context).hasNotFailed();
			OpenFeatureAPI api = context.getBean(OpenFeatureAPI.class);
			assertThat(api.getProvider()).isSameAs(context.getBean("billingProvider"));
			assertThat(api.getProvider("billing")).isSameAs(context.getBean("billingProvider"));
		});
	}

	@Test
	void primaryProvider_isDefaultWhenAlone() {
		this.contextRunner.withUserConfiguration(PrimaryProviderConfiguration.class).run((context) -> {
			assertThat(context).hasNotFailed();
			assertThat(context.getBean(OpenFeatureAPI.class).getProvider()).isSameAs(context.getBean("primary"));
		});
	}

	@Test
	void invalidProviderSetups_failStartup() {
		this.contextRunner.withUserConfiguration(TwoDefaultProvidersConfiguration.class)
			.run((context) -> assertThat(context).getFailure().hasMessageContaining("have no domain"));
		this.contextRunner.withUserConfiguration(DuplicateDomainConfiguration.class)
			.run((context) -> assertThat(context).getFailure()
				.hasMessageContaining("are both registered for domain 'checkout'"));
		this.contextRunner.withUserConfiguration(TwoDeclaredDefaultsConfiguration.class)
			.run((context) -> assertThat(context).getFailure()
				.hasMessageContaining("are all declared the default provider"));
		this.contextRunner.withUserConfiguration(BlankDomainConfiguration.class)
			.run((context) -> assertThat(context).getFailure().hasMessageContaining("must name a domain"));
		this.contextRunner
			.withUserConfiguration(DefaultDomainProviderConfiguration.class, DefaultProviderConfiguration.class)
			.run((context) -> assertThat(context).getFailure().hasMessageContaining("have no domain"));
	}

	@Test
	void disabledProvider_isNotRegistered() {
		this.contextRunner.withUserConfiguration(DisabledProviderConfiguration.class).run((context) -> {
			assertThat(context).hasNotFailed();
			assertThat(context.getBean(OpenFeatureAPI.class).getProvider()).isNotSameAs(context.getBean("disabled"));
		});
	}

	@Test
	void providerAlreadyRegistered_isLeftAlone() {
		InMemoryProvider provider = TestProviders.provider("banner", "external");
		OpenFeatureAPI api = OpenFeatureAPI.createIsolated();
		api.setProviderAndWait(provider);
		new ApplicationContextRunner().withBean(OpenFeatureAPI.class, () -> api)
			.withBean("externalProvider", InMemoryProvider.class, () -> provider)
			.withUserConfiguration(EnableOnly.class)
			.run((context) -> assertThat(context).hasNotFailed());

		assertThat(api.getProvider()).isSameAs(provider);
	}

	@Test
	void close_replacesRegisteredProvidersWithNoOp() {
		OpenFeatureAPI api = OpenFeatureAPI.createIsolated();
		new ApplicationContextRunner().withBean(OpenFeatureAPI.class, () -> api)
			.withUserConfiguration(DomainProvidersConfiguration.class)
			.withPropertyValues("abstraction4j.openfeature.providers.pricingProvider.domain=pricing")
			.run((context) -> assertThat(api.getProvider("checkout")).isSameAs(context.getBean("checkoutProvider")));

		assertThat(api.getProvider()).isInstanceOf(NoOpProvider.class);
		assertThat(api.getProvider("checkout")).isInstanceOf(NoOpProvider.class);
	}

	@Test
	void waitForProvidersFalse_doesNotWaitForInitialization() {
		CountDownLatch latch = new CountDownLatch(1);
		this.contextRunner.withBean("slowProvider", SlowProvider.class, () -> new SlowProvider(latch))
			.withUserConfiguration(EnableOnly.class)
			.withPropertyValues("abstraction4j.openfeature.wait-for-providers=false")
			.run((context) -> {
				assertThat(context).hasNotFailed();
				Client client = context.getBean(Client.class);
				assertThat(client.getProviderState()).isEqualTo(ProviderState.NOT_READY);
				latch.countDown();
			});
	}

	@Test
	void failingProvider_failsStartup() {
		this.contextRunner.withBean("failingProvider", FailingProvider.class, FailingProvider::new)
			.withUserConfiguration(EnableOnly.class)
			.run((context) -> assertThat(context).hasFailed());
	}

	@Test
	void hooksAndPropagator_areAppliedAndRemovedOnClose() {
		OpenFeatureAPI api = OpenFeatureAPI.createIsolated();
		Hook<?> existing = new Hook<>() {
		};
		api.addHooks(existing);
		new ApplicationContextRunner().withBean(OpenFeatureAPI.class, () -> api)
			.withUserConfiguration(HookConfiguration.class)
			.run((context) -> {
				assertThat(context).hasNotFailed();
				assertThat(api.getHooks()).containsExactly(existing, context.getBean("second", Hook.class),
						context.getBean("first", Hook.class));
				assertThat(context.getBean("checkoutOpenFeatureClient", Client.class).getHooks())
					.containsExactly(context.getBean("checkoutHook", Hook.class));
				assertThat(api.getTransactionContextPropagator())
					.isSameAs(context.getBean(TransactionContextPropagator.class));
			});

		assertThat(api.getHooks()).containsExactly(existing);
		assertThat(api.getTransactionContextPropagator()).isNotInstanceOf(TestPropagator.class);
	}

	@Test
	void clientsProperty_registersClients() {
		this.contextRunner.withUserConfiguration(EnableOnly.class)
			.withPropertyValues("abstraction4j.openfeature.clients=billing, reports",
					"abstraction4j.openfeature.clients[0]=audit")
			.run((context) -> assertThat(context).hasBean("billingOpenFeatureClient")
				.hasBean("reportsOpenFeatureClient")
				.hasBean("auditOpenFeatureClient"));
	}

	@Test
	void openFeatureClients_cachesClientsPerDomain() {
		OpenFeatureClients clients = new OpenFeatureClients(OpenFeatureAPI.createIsolated());

		assertThat(clients.get("billing")).isSameAs(clients.get("billing")).isNotSameAs(clients.get("other"));
		assertThat(clients.get(null)).isSameAs(clients.getDefault()).isSameAs(clients.getDefault());
		assertThat(clients.get("billing").getMetadata().getDomain()).isEqualTo("billing");
	}

	@Configuration(proxyBeanMethods = false)
	static class IsolatedApiConfiguration {

		@Bean
		OpenFeatureAPI openFeatureAPI() {
			return OpenFeatureAPI.createIsolated();
		}

	}

	@Configuration(proxyBeanMethods = false)
	@EnableOpenFeature
	static class EnableOnly {

	}

	@Configuration(proxyBeanMethods = false)
	@EnableOpenFeature
	static class DefaultProviderConfiguration {

		@Bean
		InMemoryProvider storefrontProvider() {
			return TestProviders.provider("banner", "storefront");
		}

	}

	@Configuration(proxyBeanMethods = false)
	@EnableOpenFeature
	static class DomainProvidersConfiguration {

		@Bean
		@Primary
		InMemoryProvider storefrontProvider() {
			return TestProviders.provider("banner", "storefront");
		}

		@Bean
		@ProviderDomain("checkout")
		InMemoryProvider checkoutProvider() {
			return TestProviders.provider("banner", "checkout");
		}

		@Bean
		InMemoryProvider pricingProvider() {
			return TestProviders.provider("banner", "pricing");
		}

	}

	static class ClientConsumer {

		final Client checkout;

		final Client pricing;

		final Client defaultClient;

		ClientConsumer(@FeatureClient("checkout") Client checkout, @FeatureClient("pricing") Client pricing,
				Client defaultClient) {
			this.checkout = checkout;
			this.pricing = pricing;
			this.defaultClient = defaultClient;
		}

	}

	@Configuration(proxyBeanMethods = false)
	@EnableOpenFeature
	static class DefaultDomainProviderConfiguration {

		@Bean
		@ProviderDomain(value = "billing", isDefault = true)
		InMemoryProvider billingProvider() {
			return TestProviders.provider("banner", "billing");
		}

	}

	@Configuration(proxyBeanMethods = false)
	@EnableOpenFeature
	static class PrimaryProviderConfiguration {

		@Bean
		@Primary
		InMemoryProvider primary() {
			return TestProviders.provider("banner", "primary");
		}

	}

	@Configuration(proxyBeanMethods = false)
	@EnableOpenFeature
	static class TwoDefaultProvidersConfiguration {

		@Bean
		InMemoryProvider first() {
			return TestProviders.provider("banner", "first");
		}

		@Bean
		InMemoryProvider second() {
			return TestProviders.provider("banner", "second");
		}

	}

	@Configuration(proxyBeanMethods = false)
	@EnableOpenFeature
	static class DuplicateDomainConfiguration {

		@Bean
		@ProviderDomain("checkout")
		InMemoryProvider first() {
			return TestProviders.provider("banner", "first");
		}

		@Bean
		@ProviderDomain("checkout")
		InMemoryProvider second() {
			return TestProviders.provider("banner", "second");
		}

	}

	@Configuration(proxyBeanMethods = false)
	@EnableOpenFeature
	static class TwoDeclaredDefaultsConfiguration {

		@Bean
		@ProviderDomain(value = "a", isDefault = true)
		InMemoryProvider first() {
			return TestProviders.provider("banner", "first");
		}

		@Bean
		@ProviderDomain(value = "b", isDefault = true)
		InMemoryProvider second() {
			return TestProviders.provider("banner", "second");
		}

	}

	@Configuration(proxyBeanMethods = false)
	@EnableOpenFeature
	static class BlankDomainConfiguration {

		@Bean
		@ProviderDomain(" ")
		InMemoryProvider blank() {
			return TestProviders.provider("banner", "blank");
		}

	}

	@Configuration(proxyBeanMethods = false)
	@EnableOpenFeature
	static class DisabledProviderConfiguration {

		@Bean
		@DisableProviderRegistration
		InMemoryProvider disabled() {
			return TestProviders.provider("banner", "disabled");
		}

	}

	@Configuration(proxyBeanMethods = false)
	@EnableOpenFeature
	static class HookConfiguration {

		@Bean
		@Order(2)
		Hook<?> first() {
			return new Hook<>() {
			};
		}

		@Bean
		@Order(1)
		Hook<?> second() {
			return new Hook<>() {
			};
		}

		@Bean
		@FeatureClient("checkout")
		Hook<?> checkoutHook() {
			return new Hook<>() {
			};
		}

		@Bean
		@ProviderDomain("checkout")
		InMemoryProvider checkoutProvider() {
			return TestProviders.provider("banner", "checkout");
		}

		@Bean
		TestPropagator propagator() {
			return new TestPropagator();
		}

	}

	static class TestPropagator implements TransactionContextPropagator {

		@Override
		public EvaluationContext getTransactionContext() {
			return new ImmutableContext();
		}

		@Override
		public void setTransactionContext(EvaluationContext evaluationContext) {
		}

	}

	static class SlowProvider extends InMemoryProvider {

		private final CountDownLatch latch;

		SlowProvider(CountDownLatch latch) {
			super(Map.of());
			this.latch = latch;
		}

		@Override
		public void initialize(EvaluationContext evaluationContext) throws Exception {
			this.latch.await();
			super.initialize(evaluationContext);
		}

	}

	static class FailingProvider extends InMemoryProvider {

		FailingProvider() {
			super(Map.of());
		}

		@Override
		public void initialize(EvaluationContext evaluationContext) {
			throw new IllegalStateException("can't connect");
		}

	}

}
