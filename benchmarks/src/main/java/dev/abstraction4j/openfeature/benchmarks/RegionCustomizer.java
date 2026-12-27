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

import dev.openfeature.sdk.MutableContext;

import dev.abstraction4j.openfeature.core.EvaluationContextCustomizer;
import dev.abstraction4j.openfeature.core.FlagInvocation;

/**
 * Adds the caller's region, as a customizer that reads a request or thread-bound value
 * would.
 */
public class RegionCustomizer implements EvaluationContextCustomizer {

	static final String REGION = "east";

	@Override
	public void customize(FlagInvocation invocation, MutableContext context) {
		context.add("region", REGION);
	}

}
