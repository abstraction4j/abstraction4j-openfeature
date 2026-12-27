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
import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.core.annotation.MergedAnnotation;

/**
 * Works out the default value of a flag method when its implementation is created: a
 * default method body, {@link FeatureFlag#defaultExpression()}, the typed attribute that
 * matches the return type, or the type's zero value. A default method body is called on
 * every evaluation, and must not return {@code null}.
 *
 * @author Joe Chambers
 */
final class FlagDefaults {

	private FlagDefaults() {
	}

	/**
	 * Return the default value of a flag method.
	 * @param method the flag method
	 * @param featureFlag its {@link FeatureFlag} annotation, which may be missing
	 * @param resultType its result type
	 * @param expressionResolver resolves {@link FeatureFlag#defaultExpression()}, if set
	 * @return the default value
	 * @throws IllegalArgumentException if the method declares no usable default, or
	 * conflicting ones
	 */
	static FlagMethodInvoker.DefaultValue of(Method method, MergedAnnotation<FeatureFlag> featureFlag,
			ResultType resultType, @Nullable DefaultExpressionResolver expressionResolver) {
		String expression = featureFlag.isPresent() ? featureFlag.getString("defaultExpression") : "";
		List<String> declared = declaredAttributes(featureFlag);
		if (!expression.isBlank()) {
			declared.add(0, "defaultExpression");
		}
		if (method.isDefault()) {
			if (!declared.isEmpty()) {
				throw invalid(method, "its body supplies the default; remove " + declared.get(0));
			}
			DefaultMethods.Invoker body = DefaultMethods.invoker(method);
			String description = FlagMethodInvoker.describe(method);
			return (proxy, arguments) -> {
				Object value = resultType.fromBody(body.invoke(proxy, arguments));
				if (value == null) {
					throw new IllegalStateException(
							"Default method " + description + " returned null; it must return a default value");
				}
				return value;
			};
		}
		if (declared.size() > 1) {
			throw invalid(method, "declares more than one default: " + String.join(", ", declared));
		}
		Object value;
		if (!expression.isBlank()) {
			value = resolve(method, expression, resultType, expressionResolver);
		}
		else if (!declared.isEmpty()) {
			value = fromAttribute(method, featureFlag, declared.get(0), resultType);
		}
		else {
			value = resultType.zeroValue();
			if (value == null) {
				throw invalid(method, "needs a default value, because an enum has no zero value; set"
						+ " @FeatureFlag(defaultString) or @FeatureFlag(defaultExpression), or make it a default method");
			}
		}
		Object defaultValue = value;
		return (proxy, arguments) -> defaultValue;
	}

	// A typed attribute counts as declared if it differs from its zero value.
	private static List<String> declaredAttributes(MergedAnnotation<FeatureFlag> featureFlag) {
		List<String> declared = new ArrayList<>();
		if (!featureFlag.isPresent()) {
			return declared;
		}
		if (featureFlag.getBoolean("defaultBoolean")) {
			declared.add("defaultBoolean");
		}
		if (featureFlag.getInt("defaultInt") != 0) {
			declared.add("defaultInt");
		}
		if (featureFlag.getLong("defaultLong") != 0L) {
			declared.add("defaultLong");
		}
		if (Double.compare(featureFlag.getDouble("defaultDouble"), 0.0) != 0) {
			declared.add("defaultDouble");
		}
		if (!featureFlag.getString("defaultString").isEmpty()) {
			declared.add("defaultString");
		}
		return declared;
	}

	private static Object fromAttribute(Method method, MergedAnnotation<FeatureFlag> featureFlag, String attribute,
			ResultType resultType) {
		String expected = resultType.defaultAttribute();
		if (expected == null) {
			throw invalid(method, "object flags can't declare " + attribute + "; use a default method instead");
		}
		if (!expected.equals(attribute)) {
			throw invalid(method, attribute + " doesn't match the return type "
					+ method.getGenericReturnType().getTypeName() + "; use " + expected);
		}
		Object value = featureFlag.getValue(attribute).orElseThrow();
		try {
			return resultType.fromAttribute(value);
		}
		catch (IllegalArgumentException ex) {
			throw invalid(method, "invalid " + attribute + " '" + value + "': " + ex.getMessage(), ex);
		}
	}

	private static Object resolve(Method method, String expression, ResultType resultType,
			@Nullable DefaultExpressionResolver expressionResolver) {
		if (resultType.isObject()) {
			throw invalid(method, "object flags can't declare defaultExpression; use a default method instead");
		}
		if (expressionResolver == null) {
			throw invalid(method, "defaultExpression '" + expression
					+ "' needs a DefaultExpressionResolver; the Spring modules set one");
		}
		Class<?> type = resultType.defaultType();
		Object value;
		try {
			value = expressionResolver.resolve(expression, type);
		}
		catch (RuntimeException ex) {
			throw invalid(method, "can't resolve defaultExpression '" + expression + "': " + ex.getMessage(), ex);
		}
		if (value == null) {
			throw invalid(method, "defaultExpression '" + expression + "' resolved to null");
		}
		if (!type.isInstance(value)) {
			throw invalid(method, "defaultExpression '" + expression + "' resolved to a " + value.getClass().getName()
					+ ", not a " + type.getName());
		}
		return value;
	}

	private static IllegalArgumentException invalid(Method method, String message) {
		return new IllegalArgumentException("Flag method " + FlagMethodInvoker.describe(method) + ": " + message);
	}

	private static IllegalArgumentException invalid(Method method, String message, Exception cause) {
		return new IllegalArgumentException("Flag method " + FlagMethodInvoker.describe(method) + ": " + message,
				cause);
	}

}
