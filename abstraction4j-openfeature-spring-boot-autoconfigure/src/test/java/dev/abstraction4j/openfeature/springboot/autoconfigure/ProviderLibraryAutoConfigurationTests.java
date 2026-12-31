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

package dev.abstraction4j.openfeature.springboot.autoconfigure;

import dev.openfeature.sdk.OpenFeatureAPI;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import dev.abstraction4j.openfeature.springboot.autoconfigure.library.BillingFlags;
import dev.abstraction4j.openfeature.springboot.autoconfigure.library.LibraryApp;
import dev.abstraction4j.openfeature.springboot.autoconfigure.library.ProviderLibraryAutoConfiguration;
import dev.abstraction4j.openfeature.springboot.autoconfigure.library.ShippingFlags;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for a library whose auto-configuration contributes providers for the known
 * domains.
 */
class ProviderLibraryAutoConfigurationTests {

	private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
		.withConfiguration(
				AutoConfigurations.of(ProviderLibraryAutoConfiguration.class, OpenFeatureAutoConfiguration.class))
		.withUserConfiguration(LibraryApp.class);

	@Test
	void libraryRegistrar_seesScannedDomainsAndItsProvidersAreRegistered() {
		this.contextRunner.withPropertyValues("abstraction4j.openfeature.clients=reports").run((context) -> {
			assertThat(context).hasNotFailed();
			assertThat(ProviderLibraryAutoConfiguration.Registrar.seen).containsExactly("billing", "reports");
			OpenFeatureAPI api = context.getBean(OpenFeatureAPI.class);
			assertThat(api.getProvider("billing")).isSameAs(context.getBean("billingLibraryProvider"));
			assertThat(api.getProvider("reports")).isSameAs(context.getBean("reportsLibraryProvider"));
			assertThat(api.getProvider("shipping")).isSameAs(context.getBean("shippingProvider"));
			assertThat(context.getBean(BillingFlags.class).banner()).isEqualTo("billing library");
			assertThat(context.getBean(ShippingFlags.class).banner()).isEqualTo("shipping");
		});
	}

}
