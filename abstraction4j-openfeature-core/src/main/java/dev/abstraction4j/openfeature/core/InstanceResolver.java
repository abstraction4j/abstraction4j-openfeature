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

import org.jspecify.annotations.Nullable;

/**
 * Resolves the instances of the classes named in {@link CustomizeContext} and in
 * {@link FlagNaming#strategy()}. The Spring modules resolve them from the bean factory.
 *
 * @author Joe Chambers
 * @since 0.1.0
 * @see FeatureFlagsFactory.Builder#instanceResolver(InstanceResolver)
 */
@FunctionalInterface
public interface InstanceResolver {

	/**
	 * Return the instance to use for a class.
	 * @param type the class
	 * @param name the name of the instance, for example a bean name, or {@code null}
	 * @return an instance of {@code type}
	 * @throws IllegalArgumentException if no instance can be resolved
	 */
	Object resolve(Class<?> type, @Nullable String name);

}
