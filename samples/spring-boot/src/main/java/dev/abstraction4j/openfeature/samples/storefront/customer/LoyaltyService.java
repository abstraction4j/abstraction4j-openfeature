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

import org.springframework.stereotype.Service;

/**
 * Loyalty points, as another service would supply them.
 *
 * @author Joe Chambers
 */
@Service
public class LoyaltyService {

	private final Map<String, Integer> points = Map.of("alice", 1500, "bob", 200, "carol", 5000);

	/**
	 * Return a customer's loyalty points.
	 * @param customerId the customer ID
	 * @return the points, 0 for unknown customers
	 */
	public int points(String customerId) {
		return this.points.getOrDefault(customerId, 0);
	}

}
