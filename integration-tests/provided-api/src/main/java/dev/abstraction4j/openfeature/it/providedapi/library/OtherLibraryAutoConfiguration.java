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

package dev.abstraction4j.openfeature.it.providedapi.library;

import java.util.Map;

import dev.openfeature.sdk.OpenFeatureAPI;
import dev.openfeature.sdk.providers.memory.Flag;
import dev.openfeature.sdk.providers.memory.InMemoryProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;

import dev.abstraction4j.openfeature.springboot.autoconfigure.OpenFeatureAutoConfiguration;

/**
 * Another library's auto-configuration: it supplies the {@link OpenFeatureAPI} bean and
 * registers its providers with it directly, without exposing them as beans.
 *
 * @author Joe Chambers
 */
@AutoConfiguration(before = OpenFeatureAutoConfiguration.class)
public class OtherLibraryAutoConfiguration {

	/**
	 * The library's providers. Not {@code FeatureProvider} beans: the library registers
	 * them with the API itself.
	 * @return the providers
	 */
	@Bean
	public LibraryProviders libraryProviders() {
		return new LibraryProviders(new InMemoryProvider(Map.of("monthly-report", constant(true))),
				new InMemoryProvider(Map.of("pdf-export", constant(true))));
	}

	/**
	 * The API, with the library's providers registered.
	 * @param providers the providers
	 * @return the API
	 */
	// Spring would otherwise infer OpenFeatureAPI.shutdown() as the destroy method.
	@Bean(destroyMethod = "")
	public OpenFeatureAPI libraryOpenFeatureAPI(LibraryProviders providers) {
		OpenFeatureAPI api = OpenFeatureAPI.createIsolated();
		api.setProviderAndWait("legacy", providers.legacy());
		api.setProviderAndWait("reports", providers.reports());
		return api;
	}

	private static Flag<Boolean> constant(boolean value) {
		return Flag.<Boolean>builder().variant("only", value).defaultVariant("only").build();
	}

	/**
	 * The library's providers.
	 *
	 * @param legacy the {@code legacy} domain's provider
	 * @param reports the {@code reports} domain's provider
	 */
	public record LibraryProviders(InMemoryProvider legacy, InMemoryProvider reports) {

	}

}
