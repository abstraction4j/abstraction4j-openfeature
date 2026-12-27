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

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

import org.jspecify.annotations.Nullable;

/**
 * Calls the body of a default method on a proxy.
 *
 * @author Joe Chambers
 */
final class DefaultMethods {

	private DefaultMethods() {
	}

	/**
	 * Return an invoker for a default method.
	 * @param method the default method
	 * @return the invoker
	 */
	static Invoker invoker(Method method) {
		Class<?> declaringClass = method.getDeclaringClass();
		if (Modifier.isPublic(declaringClass.getModifiers())) {
			return (proxy, arguments) -> InvocationHandler.invokeDefault(proxy, method, arguments);
		}
		// invokeDefault rejects interfaces this module can't access, such as
		// package-private ones; a private lookup in the interface can still call them.
		try {
			// A private lookup needs this module to read the interface's module.
			DefaultMethods.class.getModule().addReads(declaringClass.getModule());
			MethodHandle handle = MethodHandles.privateLookupIn(declaringClass, MethodHandles.lookup())
				.unreflectSpecial(method, declaringClass);
			return (proxy, arguments) -> handle.bindTo(proxy).invokeWithArguments(arguments);
		}
		catch (IllegalAccessException ex) {
			throw new IllegalArgumentException("Can't call default method " + FlagMethodInvoker.describe(method)
					+ "; on the module path, open its package to dev.abstraction4j.openfeature.core", ex);
		}
	}

	/**
	 * Calls a default method body.
	 */
	@FunctionalInterface
	interface Invoker {

		@Nullable Object invoke(Object proxy, @Nullable Object[] arguments) throws Throwable;

	}

}
