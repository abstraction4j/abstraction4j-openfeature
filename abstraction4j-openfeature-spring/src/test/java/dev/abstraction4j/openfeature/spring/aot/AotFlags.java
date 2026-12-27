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

package dev.abstraction4j.openfeature.spring.aot;

import dev.abstraction4j.openfeature.core.ContextObject;
import dev.abstraction4j.openfeature.core.CustomizeContext;
import dev.abstraction4j.openfeature.core.FeatureFlag;
import dev.abstraction4j.openfeature.core.FeatureFlags;
import dev.abstraction4j.openfeature.core.FlagDomain;
import dev.abstraction4j.openfeature.core.FlagNaming;
import dev.abstraction4j.openfeature.core.TargetingKey;

/**
 * Package-private, so its generated registration must live next to it.
 */
@FlagDomain("checkout")
@CustomizeContext(AotCustomizer.class)
@FlagNaming(strategy = AotNaming.class)
interface AotFlags extends FeatureFlags {

	@FeatureFlag(defaultString = "CLASSIC")
	Layout layout(@ContextObject Shopper shopper);

	boolean express(@TargetingKey String customerId, Tier tier);

	enum Layout {

		GRID, CLASSIC

	}

	enum Tier {

		GOLD

	}

	record Shopper(@TargetingKey String id, String country) {

	}

}
