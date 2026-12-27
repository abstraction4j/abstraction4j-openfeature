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

package dev.abstraction4j.openfeature.it.modulepath;

import dev.abstraction4j.openfeature.core.ContextObject;
import dev.abstraction4j.openfeature.core.FeatureFlag;
import dev.abstraction4j.openfeature.core.FeatureFlags;

/**
 * A package-private feature flag interface.
 *
 * @author Joe Chambers
 */
interface ShopFlags extends FeatureFlags {

	/**
	 * Flag {@code new-checkout-flow}.
	 * @param shopper the shopper
	 * @return whether to use the new checkout flow
	 */
	boolean newCheckoutFlow(@ContextObject Shopper shopper);

	/**
	 * Flag {@code banner-text}; the body is the default.
	 * @param shopper the shopper
	 * @return the banner
	 */
	@FeatureFlag
	default String bannerText(@ContextObject Shopper shopper) {
		return "DE".equals(shopper.country()) ? "Willkommen" : "Welcome";
	}

}
