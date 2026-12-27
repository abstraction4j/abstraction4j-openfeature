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

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import dev.abstraction4j.openfeature.samples.storefront.customer.Customer;
import dev.abstraction4j.openfeature.samples.storefront.flags.HomeLayout;
import dev.abstraction4j.openfeature.samples.storefront.flags.StorefrontFlags;

/**
 * The home page: dark mode, banner, layout and recommendations, from
 * {@link StorefrontFlags}.
 *
 * @author Joe Chambers
 */
@RestController
class StorefrontController {

	private final Customers customers;

	private final StorefrontFlags flags;

	StorefrontController(Customers customers, StorefrontFlags flags) {
		this.customers = customers;
		this.flags = flags;
	}

	@GetMapping("/api/storefront")
	StorefrontView storefront(@RequestParam String customerId) {
		Customer customer = this.customers.get(customerId);
		return new StorefrontView(customer.id(), this.flags.darkModeEnabled(customer.id()),
				this.flags.bannerText(customer.id(), customer.locale()), this.flags.homeLayout(customer),
				this.flags.recommendationsEnabled(customer.id()));
	}

	/**
	 * The home page for one customer.
	 *
	 * @param customerId the customer ID
	 * @param darkMode whether to use dark mode
	 * @param banner the banner text
	 * @param layout the layout
	 * @param recommendations whether to show recommendations
	 */
	record StorefrontView(String customerId, boolean darkMode, String banner, HomeLayout layout,
			boolean recommendations) {

	}

}
