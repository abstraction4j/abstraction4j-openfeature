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

package dev.abstraction4j.openfeature.samples.storefront.flags;

import dev.openfeature.sdk.MutableContext;
import org.slf4j.MDC;

import dev.abstraction4j.openfeature.core.EvaluationContextCustomizer;
import dev.abstraction4j.openfeature.core.FlagInvocation;

/**
 * Method level, on {@link StorefrontFlags#recommendationsEnabled(String)}: adds
 * {@code cohort} from the MDC, where {@code CohortFilter} puts the request's
 * {@code X-Cohort} header so that log lines carry it too. It only passes the value on;
 * the provider's targeting rule decides what each cohort gets. Not a bean; the library
 * creates it.
 *
 * @author Joe Chambers
 */
public class CohortCustomizer implements EvaluationContextCustomizer {

	/**
	 * The MDC key that holds the current request's cohort.
	 */
	public static final String MDC_KEY = "cohort";

	@Override
	public void customize(FlagInvocation invocation, MutableContext context) {
		String cohort = MDC.get(MDC_KEY);
		if (cohort != null) {
			context.add("cohort", cohort);
		}
	}

}
