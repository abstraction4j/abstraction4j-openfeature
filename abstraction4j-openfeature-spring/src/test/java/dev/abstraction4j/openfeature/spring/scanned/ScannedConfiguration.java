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

package dev.abstraction4j.openfeature.spring.scanned;

import java.util.Map;

import dev.openfeature.sdk.OpenFeatureAPI;
import dev.openfeature.sdk.providers.memory.Flag;
import dev.openfeature.sdk.providers.memory.InMemoryProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.abstraction4j.openfeature.core.FlagNaming;
import dev.abstraction4j.openfeature.core.FlagNamingStyle;
import dev.abstraction4j.openfeature.spring.EnableFeatureFlags;
import dev.abstraction4j.openfeature.spring.ProviderDomain;

/**
 * Scans this package with snake-case naming and a declared customizer.
 */
@Configuration(proxyBeanMethods = false)
@EnableFeatureFlags(naming = @FlagNaming(FlagNamingStyle.SNAKE_CASE), customizers = RecordingCustomizer.class)
public class ScannedConfiguration {

	@Bean
	OpenFeatureAPI openFeatureAPI() {
		return OpenFeatureAPI.createIsolated();
	}

	@Bean
	LoyaltyService loyaltyService() {
		return new LoyaltyService();
	}

	@Bean
	InMemoryProvider storeProvider() {
		return new InMemoryProvider(Map.of("new_layout", constant(true), "banner_text", constant("Hello")));
	}

	@Bean
	@ProviderDomain("checkout")
	InMemoryProvider checkoutProvider() {
		Flag<Integer> maxItems = Flag.<Integer>builder()
			.variant("many", 50)
			.variant("few", 5)
			.defaultVariant("few")
			.contextEvaluator((flag,
					context) -> (context.getValue("loyaltyPoints") != null
							&& context.getValue("loyaltyPoints").asInteger() >= 1000) ? 50 : 5)
			.build();
		return new InMemoryProvider(Map.of("max_items", maxItems));
	}

	private static <T> Flag<T> constant(T value) {
		return Flag.<T>builder().variant("only", value).defaultVariant("only").build();
	}

}
