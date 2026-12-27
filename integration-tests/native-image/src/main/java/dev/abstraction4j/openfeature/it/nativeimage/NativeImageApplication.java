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

package dev.abstraction4j.openfeature.it.nativeimage;

import java.util.Map;

import dev.openfeature.sdk.EvaluationContext;
import dev.openfeature.sdk.OpenFeatureAPI;
import dev.openfeature.sdk.Value;
import dev.openfeature.sdk.providers.memory.Flag;
import dev.openfeature.sdk.providers.memory.InMemoryProvider;
import org.springframework.aop.framework.Advised;
import org.springframework.boot.Banner;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ImportRuntimeHints;
import org.springframework.context.annotation.Primary;

import dev.abstraction4j.openfeature.core.EvaluationContextCustomizer;
import dev.abstraction4j.openfeature.core.FeatureFlagsFactory;
import dev.abstraction4j.openfeature.spring.ProviderDomain;

/**
 * Uses a scanned feature flag interface and one created by hand with
 * {@link FeatureFlagsFactory}, with customizers at all three levels, and throws
 * {@link IllegalStateException} if any flag evaluates wrongly.
 *
 * @author Joe Chambers
 */
@SpringBootApplication(proxyBeanMethods = false)
@ImportRuntimeHints(ManualFlagsHints.class)
public class NativeImageApplication {

	/**
	 * The default provider.
	 * @return the provider
	 */
	@Bean
	@Primary
	InMemoryProvider defaultProvider() {
		return new InMemoryProvider(Map.of("layout", layout()));
	}

	/**
	 * The {@code checkout} domain's provider.
	 * @return the provider
	 */
	@Bean
	@ProviderDomain("checkout")
	InMemoryProvider checkoutProvider() {
		Flag<Boolean> beta = Flag.<Boolean>builder()
			.variant("on", true)
			.variant("off", false)
			.defaultVariant("off")
			.contextEvaluator((flag, context) -> bool(context, "tester"))
			.build();
		return new InMemoryProvider(Map.of("layout", layout(), "beta", beta));
	}

	/**
	 * Application-level customizer, as a bean.
	 * @return the customizer
	 */
	@Bean
	EvaluationContextCustomizer channelCustomizer() {
		return (invocation, context) -> context.add("channel", "web");
	}

	/**
	 * The dependency of {@link TesterCustomizer}.
	 * @return the testers
	 */
	@Bean
	Testers testers() {
		return new Testers();
	}

	private static Flag<String> layout() {
		return Flag.<String>builder()
			.variant("grid", "GRID")
			.variant("classic", "CLASSIC")
			.defaultVariant("classic")
			.contextEvaluator((flag,
					context) -> ("GOLD".equals(string(context, "tier"))
							&& ("east".equals(string(context, "region")) || "manual".equals(string(context, "region")))
							&& "web".equals(string(context, "channel"))) ? "GRID" : "CLASSIC")
			.build();
	}

	private static String string(EvaluationContext context, String name) {
		Value value = context.getValue(name);
		return (value != null && value.isString()) ? value.asString() : "";
	}

	private static boolean bool(EvaluationContext context, String name) {
		Value value = context.getValue(name);
		return value != null && value.isBoolean() && value.asBoolean();
	}

	/**
	 * Run the checks.
	 * @param args command line arguments
	 */
	public static void main(String[] args) {
		try (ConfigurableApplicationContext context = new SpringApplicationBuilder(NativeImageApplication.class)
			.web(WebApplicationType.NONE)
			.bannerMode(Banner.Mode.OFF)
			.run(args)) {
			CheckoutFlags checkout = context.getBean(CheckoutFlags.class);
			check(checkout instanceof Advised, "Scanned interface: not a Spring AOP proxy, so it");
			check(checkout.layout(new Shopper("alice", "GOLD", "US")) == Layout.GRID
					&& checkout.layout(new Shopper("bob", "STANDARD", "DE")) == Layout.CLASSIC,
					"Scanned interface: interface- and application-level customizers or @ContextObject");
			check(checkout.beta("carol") && !checkout.beta("alice"), "Scanned interface: method-level customizer");
			check("Willkommen".equals(checkout.banner(new Shopper("bob", "STANDARD", "DE"))),
					"Scanned interface: default method");
			System.out.println("Scanned interface works (" + checkout + ")");

			ManualFlags manual = FeatureFlagsFactory.builder()
				.api(context.getBean(OpenFeatureAPI.class))
				.customizer((invocation, flagContext) -> flagContext.add("region", "manual").add("channel", "web"))
				.build()
				.create(ManualFlags.class);
			check(manual.layout(new Shopper("alice", "GOLD", "US")) == Layout.GRID, "FeatureFlagsFactory proxy");
			System.out.println("FeatureFlagsFactory proxy works (" + manual + ")");
		}
		System.out.println("Native image checks passed.");
	}

	private static void check(boolean condition, String what) {
		if (!condition) {
			throw new IllegalStateException(what + " evaluated a flag wrongly.");
		}
	}

}
