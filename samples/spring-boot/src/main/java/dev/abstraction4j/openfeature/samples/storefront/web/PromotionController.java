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

package dev.abstraction4j.openfeature.samples.storefront.web;

import java.util.Map;

import dev.openfeature.sdk.Value;
import org.jspecify.annotations.Nullable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import dev.abstraction4j.openfeature.samples.storefront.customer.Customer;
import dev.abstraction4j.openfeature.samples.storefront.flags.PricingFlags;

/**
 * A customer's promotion, from an object flag.
 *
 * @author Joe Chambers
 */
@RestController
class PromotionController {

	private final Customers customers;

	private final PricingFlags pricing;

	PromotionController(Customers customers, PricingFlags pricing) {
		this.customers = customers;
		this.pricing = pricing;
	}

	@GetMapping("/api/promotions")
	PromotionView promotion(@RequestParam String customerId) {
		Customer customer = this.customers.get(customerId);
		Value promotion = this.pricing.promotion(customer.id());
		return new PromotionView(customer.id(), promotion.isStructure() ? promotion.asStructure().asObjectMap() : null);
	}

	/**
	 * A customer's promotion.
	 *
	 * @param customerId the customer ID
	 * @param promotion the promotion, or {@code null} for none
	 */
	record PromotionView(String customerId, @Nullable Map<String, Object> promotion) {

	}

}
