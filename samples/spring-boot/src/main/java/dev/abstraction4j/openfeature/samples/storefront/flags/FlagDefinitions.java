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

package dev.abstraction4j.openfeature.samples.storefront.flags;

import java.util.Map;
import java.util.function.Predicate;

import dev.openfeature.sdk.EvaluationContext;
import dev.openfeature.sdk.MutableStructure;
import dev.openfeature.sdk.Value;
import dev.openfeature.sdk.providers.memory.Flag;
import dev.openfeature.sdk.providers.memory.InMemoryProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

import dev.abstraction4j.openfeature.spring.ProviderDomain;

/**
 * The storefront's three providers, each an {@link InMemoryProvider} with targeting rules
 * written in Java: the default provider, and one each for the {@code checkout} and
 * {@code pricing} domains. The library registers them with the OpenFeature API and
 * registers a {@code Client} bean for each.
 *
 * @author Joe Chambers
 */
@Configuration(proxyBeanMethods = false)
public class FlagDefinitions {

	/**
	 * The flags of every domain.
	 * @return the flag store
	 */
	@Bean
	public FlagStore flagStore() {
		return new FlagStore(Map.of(FlagStore.DEFAULT_DOMAIN, storefrontFlags(), "checkout", checkoutFlags(), "pricing",
				pricingFlags()));
	}

	/**
	 * The default provider, for {@link StorefrontFlags}.
	 * @param flagStore the flag store
	 * @return the provider
	 */
	@Bean
	@Primary
	public InMemoryProvider storefrontProvider(FlagStore flagStore) {
		return flagStore.provider(FlagStore.DEFAULT_DOMAIN);
	}

	/**
	 * The {@code checkout} domain's provider, for {@link CheckoutFlags}.
	 * @param flagStore the flag store
	 * @return the provider
	 */
	@Bean
	@ProviderDomain("checkout")
	public InMemoryProvider checkoutProvider(FlagStore flagStore) {
		return flagStore.provider("checkout");
	}

	/**
	 * The {@code pricing} domain's provider, for {@link PricingFlags}.
	 * @param flagStore the flag store
	 * @return the provider
	 */
	@Bean
	@ProviderDomain("pricing")
	public InMemoryProvider pricingProvider(FlagStore flagStore) {
		return flagStore.provider("pricing");
	}

	// banner-text is deliberately missing: StorefrontFlags supplies it from a default
	// method.
	private static Map<String, Flag<?>> storefrontFlags() {
		Flag<String> homeLayout = Flag.<String>builder()
			.variant("grid", "GRID")
			.variant("classic", "CLASSIC")
			.defaultVariant("classic")
			.contextEvaluator((flag, context) -> isTier(context, "GOLD", "PLATINUM") ? "GRID" : "CLASSIC")
			.build();
		Flag<Boolean> darkMode = onOff(
				(context) -> "alice".equals(context.getTargetingKey()) || "carol".equals(context.getTargetingKey()));
		Flag<Boolean> recommendations = onOff((context) -> "beta".equals(string(context, "cohort")));
		return Map.of("dark-mode", darkMode, "home-layout", homeLayout, "recommendations-enabled", recommendations);
	}

	private static Map<String, Flag<?>> checkoutFlags() {
		Flag<Boolean> newCheckoutFlow = onOff(
				(context) -> "US".equals(string(context, "country")) && number(context, "cartTotal") >= 50);
		Flag<Integer> maxItems = Flag.<Integer>builder()
			.variant("many", 50)
			.variant("few", 10)
			.defaultVariant("few")
			.contextEvaluator((flag, context) -> (number(context, "loyaltyPoints") >= 1000) ? 50 : 10)
			.build();
		Flag<Boolean> expressShipping = onOff((context) -> "east".equals(string(context, "region")));
		return Map.of("new-checkout-flow", newCheckoutFlow, "max-items", maxItems, "checkout.express-shipping",
				expressShipping);
	}

	private static Map<String, Flag<?>> pricingFlags() {
		Flag<Double> discount = Flag.<Double>builder()
			.variant("none", 0.0)
			.variant("gold", 5.0)
			.variant("platinum", 10.0)
			.defaultVariant("none")
			.contextEvaluator(
					(flag, context) -> isTier(context, "PLATINUM") ? 10.0 : isTier(context, "GOLD") ? 5.0 : 0.0)
			.build();
		Value platinumPromotion = new Value(
				new MutableStructure().add("code", "PLATINUM20").add("message", "20% off your next order"));
		Flag<Value> promotion = Flag.<Value>builder()
			.variant("platinum", platinumPromotion)
			.variant("none", new Value())
			.defaultVariant("none")
			.contextEvaluator(
					(flag, context) -> "carol".equals(context.getTargetingKey()) ? platinumPromotion : new Value())
			.build();
		return Map.of("pricing_discount_percent", discount, "pricing_promotion", promotion);
	}

	private static Flag<Boolean> onOff(Predicate<EvaluationContext> rule) {
		return Flag.<Boolean>builder()
			.variant("on", true)
			.variant("off", false)
			.defaultVariant("off")
			.contextEvaluator((flag, context) -> rule.test(context))
			.build();
	}

	private static boolean isTier(EvaluationContext context, String... tiers) {
		String tier = string(context, "tier");
		for (String candidate : tiers) {
			if (candidate.equals(tier)) {
				return true;
			}
		}
		return false;
	}

	private static String string(EvaluationContext context, String name) {
		Value value = context.getValue(name);
		return (value != null && value.isString()) ? value.asString() : "";
	}

	private static double number(EvaluationContext context, String name) {
		Value value = context.getValue(name);
		return (value != null && value.isNumber()) ? value.asDouble() : 0;
	}

}
