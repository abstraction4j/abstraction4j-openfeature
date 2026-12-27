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

package dev.abstraction4j.openfeature.it.providedapi;

import dev.openfeature.sdk.Client;
import dev.openfeature.sdk.OpenFeatureAPI;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;

import dev.abstraction4j.openfeature.it.providedapi.library.OtherLibraryAutoConfiguration.LibraryProviders;
import dev.abstraction4j.openfeature.spring.FeatureClient;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = "abstraction4j.openfeature.clients=reports")
class ProvidedApiApplicationTests {

	@Autowired
	private ApplicationContext context;

	@Test
	void libraryApi_isTheOnlyApiBean() {
		assertThat(this.context.getBeansOfType(OpenFeatureAPI.class)).containsOnlyKeys("libraryOpenFeatureAPI");
	}

	@Test
	void libraryProviders_areLeftAlone() {
		OpenFeatureAPI api = this.context.getBean(OpenFeatureAPI.class);
		LibraryProviders providers = this.context.getBean(LibraryProviders.class);

		assertThat(api.getProvider("legacy")).isSameAs(providers.legacy());
		assertThat(api.getProvider("reports")).isSameAs(providers.reports());
	}

	@Test
	void clients_areRegisteredForFlagDomainsAndListedDomains(@Autowired @FeatureClient("reports") Client reports) {
		assertThat(this.context.containsBean("legacyOpenFeatureClient")).isTrue();
		assertThat(reports.getBooleanValue("pdf-export", false)).isTrue();
	}

	@Test
	void featureFlags_evaluateWithLibraryProvider(@Autowired LegacyFlags flags) {
		assertThat(flags.monthlyReport()).isTrue();
	}

	@Test
	void closingTheContext_leavesLibraryProvidersRegistered() {
		ConfigurableApplicationContext other = SpringApplication.run(ProvidedApiApplication.class);
		OpenFeatureAPI api = other.getBean(OpenFeatureAPI.class);
		LibraryProviders providers = other.getBean(LibraryProviders.class);

		other.close();

		assertThat(api.getProvider("legacy")).isSameAs(providers.legacy());
	}

}
