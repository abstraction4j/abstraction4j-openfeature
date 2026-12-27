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

package dev.abstraction4j.openfeature.spring.expression;

import dev.abstraction4j.openfeature.core.FeatureFlag;
import dev.abstraction4j.openfeature.core.FeatureFlags;

/**
 * Flags whose defaults are property placeholders and SpEL expressions.
 */
public interface ExpressionFlags extends FeatureFlags {

	@FeatureFlag(defaultExpression = "${flags.max-items}")
	int maxItems();

	@FeatureFlag(defaultExpression = "#{@limits.banner}")
	String banner();

	@FeatureFlag(defaultExpression = "${flags.layout:GRID}")
	Layout layout();

	@FeatureFlag(defaultExpression = "#{${flags.max-items} * 1000000000L}")
	long budget();

	enum Layout {

		GRID, CLASSIC

	}

}
