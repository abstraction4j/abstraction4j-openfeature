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

import dev.openfeature.sdk.MutableContext;

import dev.abstraction4j.openfeature.core.EvaluationContextCustomizer;
import dev.abstraction4j.openfeature.core.FlagInvocation;
import dev.abstraction4j.openfeature.samples.storefront.customer.LoyaltyService;

/**
 * Interface level, on {@link CheckoutFlags}: adds {@code loyaltyPoints}, looked up by the
 * targeting key. Not a bean; the library creates it with the {@link LoyaltyService} bean
 * injected.
 *
 * @author Joe Chambers
 */
public class LoyaltyCustomizer implements EvaluationContextCustomizer {

	private final LoyaltyService loyaltyService;

	/**
	 * Create a new instance.
	 * @param loyaltyService the loyalty service
	 */
	public LoyaltyCustomizer(LoyaltyService loyaltyService) {
		this.loyaltyService = loyaltyService;
	}

	@Override
	public void customize(FlagInvocation invocation, MutableContext context) {
		String customerId = context.getTargetingKey();
		if (customerId != null) {
			context.add("loyaltyPoints", this.loyaltyService.points(customerId));
		}
	}

}
