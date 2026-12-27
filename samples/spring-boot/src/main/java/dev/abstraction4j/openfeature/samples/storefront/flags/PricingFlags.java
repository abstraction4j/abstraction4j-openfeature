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

import dev.openfeature.sdk.Value;

import dev.abstraction4j.openfeature.core.ContextAttribute;
import dev.abstraction4j.openfeature.core.ContextObject;
import dev.abstraction4j.openfeature.core.FeatureFlag;
import dev.abstraction4j.openfeature.core.FeatureFlags;
import dev.abstraction4j.openfeature.core.FlagDomain;
import dev.abstraction4j.openfeature.core.FlagNaming;
import dev.abstraction4j.openfeature.core.FlagNamingStyle;
import dev.abstraction4j.openfeature.core.TargetingKey;
import dev.abstraction4j.openfeature.samples.storefront.customer.Customer;

/**
 * Pricing flags, evaluated by the {@code pricing} domain's provider, whose keys are
 * snake-case with a {@code pricing_} prefix.
 *
 * @author Joe Chambers
 */
@FlagDomain("pricing")
@FlagNaming(value = FlagNamingStyle.SNAKE_CASE, prefix = "pricing_")
public interface PricingFlags extends FeatureFlags {

	/**
	 * Flag {@code pricing_discount_percent}; 0, the zero value, if the provider can't
	 * evaluate it.
	 * @param customer the customer
	 * @param cartTotal the cart total
	 * @return the discount, in percent
	 */
	double discountPercent(@ContextObject Customer customer, @ContextAttribute("cartTotal") double cartTotal);

	/**
	 * Flag {@code pricing_promotion}, an object flag. Object flags take their default
	 * from a default method body.
	 * @param customerId the customer ID
	 * @return the promotion, or a null value for none
	 */
	@FeatureFlag
	default Value promotion(@TargetingKey String customerId) {
		return new Value();
	}

}
