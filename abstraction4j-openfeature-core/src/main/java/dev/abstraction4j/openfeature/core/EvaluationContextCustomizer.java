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
import org.springframework.util.Assert;

/**
 * Adds to the evaluation context of a flag method call context that doesn't belong in the
 * method's signature, such as the current tenant or user.
 *
 * <p>
 * Customizers run on the calling thread after the context has been built from the
 * method's parameters, so they can read and enrich it. A customizer that must not
 * override an explicit argument checks for the attribute before setting it. Customizers
 * must be thread-safe. Exceptions they throw propagate to the caller.
 *
 * @author Joe Chambers
 * @since 0.1.0
 * @see CustomizeContext
 */
@FunctionalInterface
public interface EvaluationContextCustomizer {

	/**
	 * Customize the evaluation context of a flag method call.
	 * @param invocation the call
	 * @param context the invocation context, already holding the method's parameters
	 */
	void customize(FlagInvocation invocation, MutableContext context);

	/**
	 * Return a customizer that applies the given one only to flags of a domain.
	 * @param domain the OpenFeature domain
	 * @param customizer the customizer
	 * @return the domain-limited customizer
	 */
	static EvaluationContextCustomizer forDomain(String domain, EvaluationContextCustomizer customizer) {
		Assert.hasText(domain, "'domain' must not be empty");
		Assert.notNull(customizer, "'customizer' must not be null");
		return new DomainCustomizer(domain, customizer);
	}

}
