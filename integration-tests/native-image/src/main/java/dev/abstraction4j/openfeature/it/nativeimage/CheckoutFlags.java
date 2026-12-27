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

package dev.abstraction4j.openfeature.it.nativeimage;

import dev.abstraction4j.openfeature.core.ContextObject;
import dev.abstraction4j.openfeature.core.CustomizeContext;
import dev.abstraction4j.openfeature.core.FeatureFlag;
import dev.abstraction4j.openfeature.core.FeatureFlags;
import dev.abstraction4j.openfeature.core.TargetingKey;

/**
 * Scanned by the auto-configuration: a named domain and an interface-level customizer
 * from a composed annotation, a method-level customizer, an enum return type and a
 * default method.
 *
 * @author Joe Chambers
 */
@CheckoutFeature
interface CheckoutFlags extends FeatureFlags {

	/**
	 * Flag {@code layout}: {@code GRID} for gold shoppers in the east region on the web.
	 * @param shopper the shopper
	 * @return the layout
	 */
	@FeatureFlag(defaultString = "CLASSIC")
	Layout layout(@ContextObject Shopper shopper);

	/**
	 * Flag {@code beta}: on when the method-level customizer marks the shopper as a
	 * tester.
	 * @param customerId the customer ID
	 * @return whether beta features are on
	 */
	@CustomizeContext(TesterCustomizer.class)
	boolean beta(@TargetingKey String customerId);

	/**
	 * Flag {@code banner}; the body is the default.
	 * @param shopper the shopper
	 * @return the banner
	 */
	@FeatureFlag
	default String banner(@ContextObject Shopper shopper) {
		return "DE".equals(shopper.country()) ? "Willkommen" : "Welcome";
	}

}
