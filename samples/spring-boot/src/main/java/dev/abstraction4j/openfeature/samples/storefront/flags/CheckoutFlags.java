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

import dev.openfeature.sdk.FlagEvaluationDetails;

import dev.abstraction4j.openfeature.core.ContextAttribute;
import dev.abstraction4j.openfeature.core.ContextObject;
import dev.abstraction4j.openfeature.core.CustomizeContext;
import dev.abstraction4j.openfeature.core.FeatureFlag;
import dev.abstraction4j.openfeature.core.FeatureFlags;
import dev.abstraction4j.openfeature.core.FlagDomain;
import dev.abstraction4j.openfeature.samples.storefront.customer.Customer;

/**
 * Checkout flags, evaluated by the {@code checkout} domain's provider.
 * {@link LoyaltyCustomizer} adds {@code loyaltyPoints} to every one of them.
 *
 * @author Joe Chambers
 */
@FlagDomain("checkout")
@CustomizeContext(LoyaltyCustomizer.class)
public interface CheckoutFlags extends FeatureFlags {

	/**
	 * Flag {@code new-checkout-flow}.
	 * @param customer the customer
	 * @param cartTotal the cart total, added to the context as {@code cartTotal}
	 * @return whether to use the new checkout flow
	 */
	boolean newCheckoutFlow(@ContextObject Customer customer, @ContextAttribute("cartTotal") double cartTotal);

	/**
	 * Flag {@code max-items}. The default comes from the
	 * {@code storefront.checkout.default-max-items} property, or 25 if it isn't set.
	 * @param customer the customer
	 * @return the most items a cart may hold
	 */
	@FeatureFlag(defaultExpression = "${storefront.checkout.default-max-items:25}")
	int maxItems(@ContextObject Customer customer);

	/**
	 * Flag {@code checkout.express-shipping}, an explicit key, with the full evaluation
	 * details.
	 * @param customer the customer
	 * @return the evaluation details
	 */
	@FeatureFlag("checkout.express-shipping")
	FlagEvaluationDetails<Boolean> expressShipping(@ContextObject Customer customer);

}
