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

import java.util.Locale;

import dev.abstraction4j.openfeature.core.ContextObject;
import dev.abstraction4j.openfeature.core.CustomizeContext;
import dev.abstraction4j.openfeature.core.FeatureFlag;
import dev.abstraction4j.openfeature.core.FeatureFlags;
import dev.abstraction4j.openfeature.core.TargetingKey;
import dev.abstraction4j.openfeature.samples.storefront.customer.Customer;

/**
 * Browsing flags, evaluated by the default provider. Keys are derived in kebab-case, as
 * {@link FeatureFlagConfiguration} declares.
 *
 * @author Joe Chambers
 */
public interface StorefrontFlags extends FeatureFlags {

	/**
	 * Flag {@code dark-mode}: the simplest kind of flag, a boolean with an explicit key,
	 * evaluated for the customer.
	 * @param customerId the customer ID, the targeting key
	 * @return whether the customer gets dark mode
	 */
	@FeatureFlag("dark-mode")
	boolean darkModeEnabled(@TargetingKey String customerId);

	/**
	 * Flag {@code banner-text}. The provider doesn't define it, so the body, called with
	 * the same arguments, supplies the value.
	 * @param customerId the customer ID
	 * @param locale the customer's locale, added to the context as {@code locale}
	 * @return the banner text
	 */
	@FeatureFlag
	default String bannerText(@TargetingKey String customerId, Locale locale) {
		return locale.getLanguage().equals("de") ? "Willkommen" : "Welcome";
	}

	/**
	 * Flag {@code home-layout}, a string flag returned as an enum.
	 * @param customer the customer, whose tier and country are added to the context
	 * @return the layout
	 */
	@FeatureFlag(defaultString = "CLASSIC")
	HomeLayout homeLayout(@ContextObject Customer customer);

	/**
	 * Flag {@code recommendations-enabled}, on for the {@code beta} cohort, which
	 * {@link CohortCustomizer} adds from the MDC for this method only.
	 * @param customerId the customer ID
	 * @return whether to show recommendations
	 */
	@CustomizeContext(CohortCustomizer.class)
	boolean recommendationsEnabled(@TargetingKey String customerId);

}
