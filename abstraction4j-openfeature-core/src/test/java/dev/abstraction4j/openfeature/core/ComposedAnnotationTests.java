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

package dev.abstraction4j.openfeature.core;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import dev.openfeature.sdk.EvaluationContext;
import dev.openfeature.sdk.MutableContext;
import dev.openfeature.sdk.OpenFeatureAPI;
import dev.openfeature.sdk.providers.memory.InMemoryProvider;
import org.junit.jupiter.api.Test;
import org.springframework.core.annotation.AliasFor;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Composed annotations that declare the domain, naming and customizers once, and override
 * their attributes with {@code @AliasFor}.
 */
class ComposedAnnotationTests {

	private final AtomicReference<EvaluationContext> captured = new AtomicReference<>();

	@Test
	void composedAnnotation_declaresDomainNamingAndCustomizers() {
		OpenFeatureAPI api = api("checkout", "team_new_flow");

		boolean newFlow = factory(api).create(TeamCheckoutFlags.class).newFlow("alice");

		assertThat(newFlow).isTrue();
		assertThat(this.captured.get().getValue("team").asString()).isEqualTo("payments");
	}

	@Test
	void aliasFor_overridesDomainAndPrefix() {
		OpenFeatureAPI api = api("pricing", "price_new_flow");

		boolean newFlow = factory(api).create(TeamPricingFlags.class).newFlow("alice");

		assertThat(newFlow).isTrue();
		assertThat(this.captured.get().getValue("team").asString()).isEqualTo("payments");
	}

	@Test
	void aliasFor_overridesNamingStrategy() {
		// The composed annotation's prefix applies to the strategy's keys too.
		OpenFeatureAPI api = api("checkout", "team_custom:newFlow");

		assertThat(factory(api).create(StrategyFlags.class).newFlow("alice")).isTrue();
	}

	@Test
	void composedMethodAndParameterAnnotations_work() {
		OpenFeatureAPI api = api(null, "checkout.express");

		boolean express = factory(api).create(MethodLevelFlags.class).express("alice", "GOLD");

		assertThat(express).isTrue();
		assertThat(this.captured.get().getTargetingKey()).isEqualTo("alice");
		assertThat(this.captured.get().getValue("tier").asString()).isEqualTo("GOLD");
		assertThat(this.captured.get().getValue("team")).isNull();
	}

	@Test
	void featureFlagKey_isAnAliasForValue() {
		OpenFeatureAPI api = api(null, "by-key");

		assertThat(factory(api).create(KeyAliasFlags.class).flag()).isTrue();
	}

	private OpenFeatureAPI api(String domain, String key) {
		OpenFeatureAPI api = OpenFeatureAPI.createIsolated();
		InMemoryProvider provider = new InMemoryProvider(Map.of(key, TestFlags.capturing(this.captured)));
		if (domain != null) {
			api.setProviderAndWait(domain, provider);
		}
		else {
			api.setProviderAndWait(provider);
		}
		return api;
	}

	private static FeatureFlagsFactory factory(OpenFeatureAPI api) {
		return FeatureFlagsFactory.builder().api(api).build();
	}

	static class TeamCustomizer implements EvaluationContextCustomizer {

		@Override
		public void customize(FlagInvocation invocation, MutableContext context) {
			context.add("team", "payments");
		}

	}

	static class CustomNaming implements FlagNamingStrategy {

		@Override
		public String flagKey(FlagMethod method) {
			return "custom:" + method.name();
		}

	}

	/**
	 * A team's flags: its domain, naming and customizer, each overridable.
	 */
	@Retention(RetentionPolicy.RUNTIME)
	@Target(ElementType.TYPE)
	@FlagDomain("checkout")
	@FlagNaming(value = FlagNamingStyle.SNAKE_CASE, prefix = "team_")
	@CustomizeContext(TeamCustomizer.class)
	@interface TeamFlags {

		@AliasFor(annotation = FlagDomain.class, attribute = "value")
		String domain() default "checkout";

		@AliasFor(annotation = FlagNaming.class, attribute = "prefix")
		String prefix() default "team_";

		@AliasFor(annotation = FlagNaming.class, attribute = "strategy")
		Class<? extends FlagNamingStrategy> naming() default FlagNamingStrategy.class;

	}

	@TeamFlags
	interface TeamCheckoutFlags extends FeatureFlags {

		boolean newFlow(@TargetingKey String customerId);

	}

	@TeamFlags(domain = "pricing", prefix = "price_")
	interface TeamPricingFlags extends FeatureFlags {

		boolean newFlow(@TargetingKey String customerId);

	}

	@TeamFlags(naming = CustomNaming.class)
	interface StrategyFlags extends FeatureFlags {

		boolean newFlow(@TargetingKey String customerId);

	}

	/**
	 * A flag method that skips the application-level customizers, with an explicit key.
	 */
	@Retention(RetentionPolicy.RUNTIME)
	@Target(ElementType.METHOD)
	@FeatureFlag
	@CustomizeContext(excludeGlobal = true)
	@interface PrivateFlag {

		@AliasFor(annotation = FeatureFlag.class, attribute = "key")
		String value();

	}

	/**
	 * The customer's tier, as a context attribute.
	 */
	@Retention(RetentionPolicy.RUNTIME)
	@Target(ElementType.PARAMETER)
	@ContextAttribute("tier")
	@interface Tier {

	}

	/**
	 * The customer ID, as the targeting key.
	 */
	@Retention(RetentionPolicy.RUNTIME)
	@Target(ElementType.PARAMETER)
	@TargetingKey
	@interface CustomerId {

	}

	interface MethodLevelFlags extends FeatureFlags {

		@PrivateFlag("checkout.express")
		boolean express(@CustomerId String customerId, @Tier String tier);

	}

	interface KeyAliasFlags extends FeatureFlags {

		@FeatureFlag(key = "by-key")
		boolean flag();

	}

}
