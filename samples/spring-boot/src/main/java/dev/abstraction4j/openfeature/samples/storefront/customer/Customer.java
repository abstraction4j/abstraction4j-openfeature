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

import java.util.Locale;

import dev.abstraction4j.openfeature.core.TargetingKey;

/**
 * A customer. Passed to flag methods as a {@code @ContextObject}, it adds {@code tier}
 * and {@code country} to the evaluation context, and its ID is the targeting key.
 *
 * @param id the customer ID
 * @param tier the loyalty tier
 * @param country the country code
 * @author Joe Chambers
 */
public record Customer(@TargetingKey String id, Tier tier, String country) {

	/**
	 * Return the customer's locale, from their country.
	 * @return the locale
	 */
	public Locale locale() {
		return "DE".equals(this.country) ? Locale.GERMANY : Locale.US;
	}

}
