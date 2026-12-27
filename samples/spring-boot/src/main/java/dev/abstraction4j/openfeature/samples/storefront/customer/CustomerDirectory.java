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

package dev.abstraction4j.openfeature.samples.storefront.customer;

import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Component;

/**
 * The seeded customers, so requests only need a customer ID.
 *
 * @author Joe Chambers
 */
@Component
public class CustomerDirectory {

	private final Map<String, Customer> customers = Map.of("alice", new Customer("alice", Tier.GOLD, "US"), "bob",
			new Customer("bob", Tier.STANDARD, "DE"), "carol", new Customer("carol", Tier.PLATINUM, "US"));

	/**
	 * Find a customer.
	 * @param id the customer ID
	 * @return the customer, if there is one
	 */
	public Optional<Customer> find(String id) {
		return Optional.ofNullable(this.customers.get(id));
	}

}
