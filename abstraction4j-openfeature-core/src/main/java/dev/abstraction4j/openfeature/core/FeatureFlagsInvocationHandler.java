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

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.util.Map;

import org.jspecify.annotations.Nullable;

/**
 * {@link InvocationHandler} behind every feature flag proxy: evaluates flag methods,
 * calls other default methods, and answers {@code equals}, {@code hashCode} and
 * {@code toString} itself.
 *
 * @author Joe Chambers
 */
final class FeatureFlagsInvocationHandler implements InvocationHandler {

	private static final Object[] NO_ARGUMENTS = {};

	private final String description;

	private final Map<Method, FlagMethodInvoker> flags;

	private final Map<Method, DefaultMethods.Invoker> defaultMethods;

	FeatureFlagsInvocationHandler(String description, Map<Method, FlagMethodInvoker> flags,
			Map<Method, DefaultMethods.Invoker> defaultMethods) {
		this.description = description;
		this.flags = flags;
		this.defaultMethods = defaultMethods;
	}

	@Override
	public @Nullable Object invoke(Object proxy, Method method, @Nullable Object @Nullable [] args) throws Throwable {
		@Nullable Object[] arguments = (args != null) ? args : NO_ARGUMENTS;
		FlagMethodInvoker flag = this.flags.get(method);
		if (flag != null) {
			return flag.invoke(proxy, arguments);
		}
		DefaultMethods.Invoker defaultMethod = this.defaultMethods.get(method);
		if (defaultMethod != null) {
			return defaultMethod.invoke(proxy, arguments);
		}
		return switch (method.getName()) {
			case "equals" -> proxy == arguments[0];
			case "hashCode" -> System.identityHashCode(proxy);
			case "toString" -> this.description;
			default -> throw new IllegalStateException("Unexpected method " + method);
		};
	}

}
