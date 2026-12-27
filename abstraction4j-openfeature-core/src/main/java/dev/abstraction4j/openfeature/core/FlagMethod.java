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

/**
 * A flag method whose key a {@link FlagNamingStrategy} derives.
 *
 * @param featureFlagsInterface the interface being proxied
 * @param method the method, which may be declared by an interface that
 * {@code featureFlagsInterface} extends
 * @author Joe Chambers
 * @since 0.1.0
 */
public record FlagMethod(Class<?> featureFlagsInterface, Method method) {

	/**
	 * Return the interface that declares the method.
	 * @return the declaring interface
	 */
	public Class<?> declaringInterface() {
		return this.method.getDeclaringClass();
	}

	/**
	 * Return the method name.
	 * @return the method name
	 */
	public String name() {
		return this.method.getName();
	}

}
