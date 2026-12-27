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

package dev.abstraction4j.openfeature.spring.aot;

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
 * Processed ahead of time by the AOT tests.
 */
@Configuration(proxyBeanMethods = false)
@EnableFeatureFlags(naming = @FlagNaming(value = FlagNamingStyle.SNAKE_CASE, strategy = AotNaming.class),
		customizers = AotDeclaredCustomizer.class)
public class AotConfiguration {

	@Bean
	OpenFeatureAPI openFeatureAPI() {
		return OpenFeatureAPI.createIsolated();
	}

	@Bean
	@ProviderDomain("checkout")
	InMemoryProvider checkoutProvider() {
		Flag<String> layout = Flag.<String>builder()
			.variant("grid", "GRID")
			.variant("classic", "CLASSIC")
			.defaultVariant("classic")
			.contextEvaluator((flag,
					context) -> ("east".equals(context.getValue("region").asString())
							&& "web".equals(context.getValue("channel").asString())
							&& "US".equals(context.getValue("country").asString())) ? "GRID" : "CLASSIC")
			.build();
		return new InMemoryProvider(Map.of("aot.layout", layout));
	}

	public static String layout(org.springframework.context.ApplicationContext context) {
		return context.getBean(AotFlags.class).layout(new AotFlags.Shopper("alice", "US")).name();
	}

	public static Class<?> flagsType() {
		return AotFlags.class;
	}

}
