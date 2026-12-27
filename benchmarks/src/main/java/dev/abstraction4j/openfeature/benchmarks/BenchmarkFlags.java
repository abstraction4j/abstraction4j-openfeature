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

package dev.abstraction4j.openfeature.benchmarks;

import dev.openfeature.sdk.FlagEvaluationDetails;

import dev.abstraction4j.openfeature.core.ContextAttribute;
import dev.abstraction4j.openfeature.core.CustomizeContext;
import dev.abstraction4j.openfeature.core.FeatureFlag;
import dev.abstraction4j.openfeature.core.FeatureFlags;
import dev.abstraction4j.openfeature.core.TargetingKey;

/**
 * The feature flag interface the benchmarks call, one method per comparison.
 */
public interface BenchmarkFlags extends FeatureFlags {

	@FeatureFlag("dark-mode")
	boolean darkModeEnabled(@TargetingKey String customerId);

	@FeatureFlag("dark-mode")
	FlagEvaluationDetails<Boolean> darkModeDetails(@TargetingKey String customerId);

	@FeatureFlag(defaultInt = 10)
	int maxItems(@TargetingKey String customerId, @ContextAttribute String country,
			@ContextAttribute int loyaltyPoints);

	@FeatureFlag("express-shipping")
	@CustomizeContext(RegionCustomizer.class)
	boolean expressShipping(@TargetingKey String customerId);

	@FeatureFlag(defaultString = "CLASSIC")
	HomeLayout homeLayout(@TargetingKey String customerId);

	/**
	 * The home page layouts.
	 */
	enum HomeLayout {

		CLASSIC, GRID

	}

}
