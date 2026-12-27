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

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

import dev.openfeature.sdk.Client;
import dev.openfeature.sdk.MutableContext;
import org.jspecify.annotations.Nullable;

/**
 * Evaluates one flag method: builds the context, runs the customizers, works out the
 * default and evaluates the flag. Everything but the call itself is resolved when the
 * proxy is created.
 *
 * @author Joe Chambers
 */
final class FlagMethodInvoker {

	private final Class<?> featureFlagsInterface;

	private final Method method;

	private final String key;

	private final @Nullable String domain;

	private final Client client;

	private final ResultType resultType;

	private final DefaultValue defaultValue;

	private final ContextBuilder contextBuilder;

	private final List<EvaluationContextCustomizer> customizers;

	FlagMethodInvoker(Class<?> featureFlagsInterface, Method method, String key, @Nullable String domain, Client client,
			ResultType resultType, DefaultValue defaultValue, ContextBuilder contextBuilder,
			List<EvaluationContextCustomizer> customizers) {
		this.featureFlagsInterface = featureFlagsInterface;
		this.method = method;
		this.key = key;
		this.domain = domain;
		this.client = client;
		this.resultType = resultType;
		this.defaultValue = defaultValue;
		this.contextBuilder = contextBuilder;
		this.customizers = customizers;
	}

	String key() {
		return this.key;
	}

	@Nullable Object invoke(Object proxy, @Nullable Object[] arguments) throws Throwable {
		MutableContext context = this.contextBuilder.build(arguments);
		if (!this.customizers.isEmpty()) {
			FlagInvocation invocation = new FlagInvocation(this.featureFlagsInterface, this.method, this.key,
					this.domain, Collections.unmodifiableList(Arrays.asList(arguments)));
			for (EvaluationContextCustomizer customizer : this.customizers) {
				customizer.customize(invocation, context);
			}
		}
		Object defaultValue = this.defaultValue.get(proxy, arguments);
		return this.resultType.evaluate(this.client, this.key, defaultValue, context);
	}

	/**
	 * Describe a method for error messages, for example
	 * {@code CheckoutFlags.maxItems(Customer)}.
	 * @param method the method
	 * @return the description
	 */
	static String describe(Method method) {
		return method.getDeclaringClass().getSimpleName() + "." + method.getName()
				+ Arrays.stream(method.getParameterTypes())
					.map(Class::getSimpleName)
					.collect(Collectors.joining(", ", "(", ")"));
	}

	/**
	 * Supplies the default value of a call.
	 */
	@FunctionalInterface
	interface DefaultValue {

		@Nullable Object get(Object proxy, @Nullable Object[] arguments) throws Throwable;

	}

}
