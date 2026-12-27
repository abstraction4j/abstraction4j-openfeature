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
 * Resolves {@link FeatureFlag#defaultExpression()} values. The Spring modules resolve
 * property placeholders and SpEL expressions from the bean factory, as {@code @Value}
 * does.
 *
 * @author Joe Chambers
 * @since 0.1.0
 * @see FeatureFlagsFactory.Builder#defaultExpressionResolver(DefaultExpressionResolver)
 */
@FunctionalInterface
public interface DefaultExpressionResolver {

	/**
	 * Resolve an expression and convert the result.
	 * @param expression the expression
	 * @param type the type to convert to: the flag's value type, with primitive types as
	 * their wrappers
	 * @return the value, or {@code null} if the expression resolved to nothing
	 * @throws RuntimeException if the expression can't be resolved or converted
	 */
	@Nullable Object resolve(String expression, Class<?> type);

}
