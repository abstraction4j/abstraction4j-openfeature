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

package dev.abstraction4j.openfeature.springboot.autoconfigure.library;

import java.util.Map;

import dev.openfeature.sdk.OpenFeatureAPI;
import dev.openfeature.sdk.providers.memory.Flag;
import dev.openfeature.sdk.providers.memory.InMemoryProvider;
import org.springframework.boot.autoconfigure.AutoConfigurationPackage;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.abstraction4j.openfeature.spring.ProviderDomain;

/**
 * An application whose feature flag interfaces are scanned from its auto-configuration
 * package, with its own provider for {@code shipping}.
 */
@Configuration(proxyBeanMethods = false)
@AutoConfigurationPackage
public class LibraryApp {

	@Bean
	OpenFeatureAPI openFeatureAPI() {
		return OpenFeatureAPI.createIsolated();
	}

	@Bean
	@ProviderDomain("shipping")
	InMemoryProvider shippingProvider() {
		return banner("shipping");
	}

	static InMemoryProvider banner(String banner) {
		return new InMemoryProvider(
				Map.of("banner", Flag.<String>builder().variant("only", banner).defaultVariant("only").build()));
	}

}
