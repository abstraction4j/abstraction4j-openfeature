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

package dev.abstraction4j.openfeature.core;

import dev.openfeature.sdk.MutableContext;

/**
 * Applies a customizer only to flags of one domain.
 *
 * @param domain the OpenFeature domain
 * @param delegate the customizer
 * @author Joe Chambers
 */
record DomainCustomizer(String domain, EvaluationContextCustomizer delegate) implements EvaluationContextCustomizer {

	@Override
	public void customize(FlagInvocation invocation, MutableContext context) {
		if (this.domain.equals(invocation.domain())) {
			this.delegate.customize(invocation, context);
		}
	}

	/**
	 * Return the customizer behind any domain limits.
	 * @param customizer a customizer
	 * @return the customizer it delegates to
	 */
	static EvaluationContextCustomizer unwrap(EvaluationContextCustomizer customizer) {
		EvaluationContextCustomizer unwrapped = customizer;
		while (unwrapped instanceof DomainCustomizer domainCustomizer) {
			unwrapped = domainCustomizer.delegate();
		}
		return unwrapped;
	}

}
