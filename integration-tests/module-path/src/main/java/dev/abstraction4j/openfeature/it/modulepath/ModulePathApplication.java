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

package dev.abstraction4j.openfeature.it.modulepath;

import java.util.Map;

import dev.openfeature.sdk.OpenFeatureAPI;
import dev.openfeature.sdk.providers.memory.Flag;
import dev.openfeature.sdk.providers.memory.InMemoryProvider;
import org.springframework.boot.Banner;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;

import dev.abstraction4j.openfeature.core.FeatureFlagsFactory;
import dev.abstraction4j.openfeature.springboot.autoconfigure.OpenFeatureAutoConfiguration;

/**
 * Uses a feature flag interface created with {@link FeatureFlagsFactory} and one
 * registered by the auto-configuration from a named module, and throws
 * {@link IllegalStateException} if either evaluates a flag wrongly.
 *
 * @author Joe Chambers
 */
@SpringBootApplication(proxyBeanMethods = false)
public class ModulePathApplication {

	/**
	 * The default provider, registered by the auto-configuration.
	 * @return the provider
	 */
	@Bean
	InMemoryProvider provider() {
		return provider(true);
	}

	/**
	 * An isolated API, so the checks don't depend on the global one.
	 * @return the API
	 */
	@Bean
	OpenFeatureAPI openFeatureAPI() {
		return OpenFeatureAPI.createIsolated();
	}

	private static InMemoryProvider provider(boolean usOnly) {
		Flag<Boolean> flag = Flag.<Boolean>builder()
			.variant("on", true)
			.variant("off", false)
			.defaultVariant("off")
			.contextEvaluator((definition, context) -> !usOnly || "US".equals(context.getValue("country").asString()))
			.build();
		return new InMemoryProvider(Map.of("new-checkout-flow", flag));
	}

	/**
	 * Run the checks.
	 * @param args command line arguments
	 */
	public static void main(String[] args) {
		check(ModulePathApplication.class.getModule().isNamed(), "The application is not in a named module.");
		check(FeatureFlagsFactory.class.getModule().isNamed()
				&& OpenFeatureAutoConfiguration.class.getModule().isNamed(),
				"The Abstraction4j modules are not on the module path.");

		OpenFeatureAPI api = OpenFeatureAPI.createIsolated();
		api.setProviderAndWait(provider(true));
		verify("FeatureFlagsFactory", FeatureFlagsFactory.builder().api(api).build().create(ShopFlags.class));
		try (ConfigurableApplicationContext context = new SpringApplicationBuilder(ModulePathApplication.class)
			.web(WebApplicationType.NONE)
			.bannerMode(Banner.Mode.OFF)
			.run(args)) {
			verify("Auto-configured bean", context.getBean(ShopFlags.class));
		}
		System.out.println("Module path checks passed.");
	}

	private static void verify(String name, ShopFlags flags) {
		boolean correct = flags.newCheckoutFlow(new Shopper("alice", "US"))
				&& !flags.newCheckoutFlow(new Shopper("bob", "DE"))
				&& "Willkommen".equals(flags.bannerText(new Shopper("bob", "DE")));
		check(correct, name + " evaluated a flag wrongly.");
		System.out.println(name + " works (" + flags + ")");
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new IllegalStateException(message);
		}
	}

}
