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

import java.util.List;

import dev.openfeature.sdk.FlagEvaluationDetails;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import dev.abstraction4j.openfeature.samples.storefront.customer.Customer;
import dev.abstraction4j.openfeature.samples.storefront.flags.CheckoutFlags;
import dev.abstraction4j.openfeature.samples.storefront.flags.PricingFlags;

/**
 * Checks out a cart, with flags from two named domains: {@link CheckoutFlags} and
 * {@link PricingFlags}.
 *
 * @author Joe Chambers
 */
@RestController
class CheckoutController {

	private final Customers customers;

	private final CheckoutFlags checkout;

	private final PricingFlags pricing;

	CheckoutController(Customers customers, CheckoutFlags checkout, PricingFlags pricing) {
		this.customers = customers;
		this.checkout = checkout;
		this.pricing = pricing;
	}

	@PostMapping("/api/checkout")
	CheckoutResult checkout(@RequestBody CheckoutRequest request) {
		Customer customer = this.customers.get(request.customerId());
		int maxItems = this.checkout.maxItems(customer);
		if (request.items().size() > maxItems) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"The cart has " + request.items().size() + " items, but at most " + maxItems + " are allowed");
		}
		double discount = this.pricing.discountPercent(customer, request.total());
		FlagEvaluationDetails<Boolean> express = this.checkout.expressShipping(customer);
		return new CheckoutResult(customer.id(), request.items().size(), maxItems,
				this.checkout.newCheckoutFlow(customer, request.total()), discount,
				request.total() * (100 - discount) / 100,
				new ExpressShipping(express.getValue(), express.getVariant(), express.getReason()));
	}

	/**
	 * A cart to check out.
	 *
	 * @param customerId the customer ID
	 * @param items the items
	 * @param total the cart total
	 */
	record CheckoutRequest(String customerId, List<String> items, double total) {

	}

	/**
	 * The result of a checkout.
	 *
	 * @param customerId the customer ID
	 * @param items the number of items
	 * @param maxItems the most items allowed
	 * @param newCheckoutFlow whether the new checkout flow applies
	 * @param discountPercent the discount, in percent
	 * @param totalAfterDiscount the total after the discount
	 * @param expressShipping whether express shipping is offered, and why
	 */
	record CheckoutResult(String customerId, int items, int maxItems, boolean newCheckoutFlow, double discountPercent,
			double totalAfterDiscount, ExpressShipping expressShipping) {

	}

	/**
	 * Whether express shipping is offered, with the evaluation's variant and reason.
	 *
	 * @param offered whether it is offered
	 * @param variant the variant
	 * @param reason the reason
	 */
	record ExpressShipping(boolean offered, String variant, String reason) {

	}

}
