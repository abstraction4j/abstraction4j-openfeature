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
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import dev.openfeature.sdk.Client;
import dev.openfeature.sdk.ErrorCode;
import dev.openfeature.sdk.EvaluationContext;
import dev.openfeature.sdk.FlagEvaluationDetails;
import dev.openfeature.sdk.ImmutableStructure;
import dev.openfeature.sdk.Reason;
import dev.openfeature.sdk.Structure;
import dev.openfeature.sdk.Value;
import org.jspecify.annotations.Nullable;
import org.springframework.util.ClassUtils;

/**
 * How a flag method's return type is evaluated and converted.
 *
 * @author Joe Chambers
 */
final class ResultType {

	private final Kind kind;

	private final Class<?> valueType;

	private final boolean details;

	private ResultType(Kind kind, Class<?> valueType, boolean details) {
		this.kind = kind;
		this.valueType = valueType;
		this.details = details;
	}

	/**
	 * Work out how to evaluate a flag method.
	 * @param method the flag method
	 * @return the result type
	 * @throws IllegalArgumentException if the return type is not supported
	 */
	static ResultType of(Method method) {
		Type type = method.getGenericReturnType();
		boolean details = false;
		if (type instanceof ParameterizedType parameterized
				&& parameterized.getRawType() == FlagEvaluationDetails.class) {
			details = true;
			type = parameterized.getActualTypeArguments()[0];
		}
		Class<?> raw = rawClass(type);
		Kind kind = (raw != null && !(details && raw == FlagEvaluationDetails.class)) ? Kind.of(raw) : null;
		if (raw == null || kind == null) {
			throw new IllegalArgumentException("Flag method " + FlagMethodInvoker.describe(method)
					+ ": unsupported return type " + method.getGenericReturnType().getTypeName()
					+ "; use boolean, String, int, long, double, an enum, Value, Structure, Map, List,"
					+ " or FlagEvaluationDetails of one of them");
		}
		return new ResultType(kind, raw, details);
	}

	private static @Nullable Class<?> rawClass(Type type) {
		if (type instanceof Class<?> type1) {
			return type1;
		}
		if (type instanceof ParameterizedType parameterized && parameterized.getRawType() instanceof Class<?> raw) {
			return raw;
		}
		return null;
	}

	/**
	 * Return the OpenFeature flag type this method evaluates.
	 * @return {@code boolean}, {@code string}, {@code integer}, {@code long},
	 * {@code double} or {@code object}
	 */
	String flagType() {
		return this.kind.flagType;
	}

	/**
	 * Return the default used when none is declared: the type's zero value.
	 * @return the zero value, or {@code null} for enums, which have none
	 */
	@Nullable Object zeroValue() {
		return switch (this.kind) {
			case BOOLEAN -> Boolean.FALSE;
			case STRING -> "";
			case INTEGER -> 0;
			case LONG -> 0L;
			case DOUBLE -> 0.0;
			case ENUM -> null;
			case VALUE -> new Value();
			case STRUCTURE -> new ImmutableStructure();
			case MAP -> Map.of();
			case LIST -> List.of();
		};
	}

	/**
	 * Return the {@link FeatureFlag} attribute that declares a default of this type.
	 * @return the attribute name, or {@code null} for object flags, which have none
	 */
	@Nullable String defaultAttribute() {
		return switch (this.kind) {
			case BOOLEAN -> "defaultBoolean";
			case STRING, ENUM -> "defaultString";
			case INTEGER -> "defaultInt";
			case LONG -> "defaultLong";
			case DOUBLE -> "defaultDouble";
			case VALUE, STRUCTURE, MAP, LIST -> null;
		};
	}

	/**
	 * Return the type a default value must have: the value type, with primitive types as
	 * their wrappers.
	 * @return the default's type
	 */
	Class<?> defaultType() {
		return ClassUtils.resolvePrimitiveIfNecessary(this.valueType);
	}

	/**
	 * Return whether this is an object flag.
	 * @return whether the flag type is {@code object}
	 */
	boolean isObject() {
		return this.kind.flagType.equals("object");
	}

	/**
	 * Convert the value of this type's {@link #defaultAttribute()} into a default value.
	 * @param value the attribute value
	 * @return the default value
	 * @throws IllegalArgumentException if an enum has no constant with that name
	 */
	Object fromAttribute(Object value) {
		return (this.kind == Kind.ENUM) ? enumConstant((String) value) : value;
	}

	@SuppressWarnings({ "unchecked", "rawtypes" })
	private Enum<?> enumConstant(String name) {
		return Enum.valueOf((Class<? extends Enum>) this.valueType, name);
	}

	/**
	 * Convert what a default method body returned into a default value.
	 * @param result the body's result
	 * @return the default value
	 */
	@Nullable Object fromBody(@Nullable Object result) {
		return (this.details && result instanceof FlagEvaluationDetails<?> evaluated) ? evaluated.getValue() : result;
	}

	/**
	 * Evaluate the flag.
	 * @param client the client
	 * @param key the flag key
	 * @param defaultValue the default value
	 * @param context the invocation context
	 * @return the method's result
	 */
	@Nullable Object evaluate(Client client, String key, @Nullable Object defaultValue, EvaluationContext context) {
		FlagEvaluationDetails<?> result = switch (this.kind) {
			case BOOLEAN -> client.getBooleanDetails(key, (Boolean) defaultValue, context);
			case STRING -> client.getStringDetails(key, (String) defaultValue, context);
			case INTEGER -> client.getIntegerDetails(key, (Integer) defaultValue, context);
			case LONG -> client.getLongDetails(key, (Long) defaultValue, context);
			case DOUBLE -> client.getDoubleDetails(key, (Double) defaultValue, context);
			case ENUM ->
				convert(client.getStringDetails(key, (defaultValue != null) ? ((Enum<?>) defaultValue).name() : null,
						context), defaultValue, (name) -> enumConstant(name));
			case VALUE -> client.getObjectDetails(key, toValue(defaultValue), context);
			case STRUCTURE -> convert(client.getObjectDetails(key, toValue(defaultValue), context), defaultValue,
					ResultType::toStructure);
			case MAP -> convert(client.getObjectDetails(key, toValue(defaultValue), context), defaultValue,
					(value) -> ContextValues.toMap(toStructure(value)));
			case LIST ->
				convert(client.getObjectDetails(key, toValue(defaultValue), context), defaultValue, ResultType::toList);
		};
		if (this.details) {
			return result;
		}
		Object value = result.getValue();
		return (value != null) ? value : defaultValue;
	}

	private static Value toValue(@Nullable Object defaultValue) {
		return (defaultValue != null) ? ContextValues.toValue(defaultValue) : new Value();
	}

	private static Structure toStructure(Value value) {
		if (!value.isStructure()) {
			throw new IllegalArgumentException("expected a structure but got " + value);
		}
		return value.asStructure();
	}

	private static List<?> toList(Value value) {
		if (!value.isList()) {
			throw new IllegalArgumentException("expected a list but got " + value);
		}
		return (List<?>) ContextValues.toObject(value);
	}

	// Converts an evaluated value; a failed conversion is an evaluation error that
	// returns the default value.
	private static <S> FlagEvaluationDetails<Object> convert(FlagEvaluationDetails<S> details,
			@Nullable Object defaultValue, Function<S, Object> converter) {
		FlagEvaluationDetails.FlagEvaluationDetailsBuilder<Object> builder = FlagEvaluationDetails.builder()
			.flagKey(details.getFlagKey())
			.variant(details.getVariant())
			.reason(details.getReason())
			.errorCode(details.getErrorCode())
			.errorMessage(details.getErrorMessage())
			.flagMetadata(details.getFlagMetadata());
		S value = details.getValue();
		if (details.getErrorCode() != null || value == null) {
			return builder.value(defaultValue).build();
		}
		try {
			return builder.value(converter.apply(value)).build();
		}
		catch (IllegalArgumentException ex) {
			return builder.value(defaultValue)
				.variant(null)
				.reason(Reason.ERROR.name())
				.errorCode(ErrorCode.TYPE_MISMATCH)
				.errorMessage(ex.getMessage())
				.build();
		}
	}

	/**
	 * The kinds of flag a method can evaluate.
	 */
	private enum Kind {

		BOOLEAN("boolean"), STRING("string"), INTEGER("integer"), LONG("long"), DOUBLE("double"), ENUM("string"),
		VALUE("object"), STRUCTURE("object"), MAP("object"), LIST("object");

		private final String flagType;

		Kind(String flagType) {
			this.flagType = flagType;
		}

		static @Nullable Kind of(Class<?> type) {
			if (type == boolean.class || type == Boolean.class) {
				return BOOLEAN;
			}
			if (type == String.class) {
				return STRING;
			}
			if (type == int.class || type == Integer.class) {
				return INTEGER;
			}
			if (type == long.class || type == Long.class) {
				return LONG;
			}
			if (type == double.class || type == Double.class) {
				return DOUBLE;
			}
			if (type.isEnum()) {
				return ENUM;
			}
			if (type == Value.class) {
				return VALUE;
			}
			if (type == Structure.class) {
				return STRUCTURE;
			}
			if (type == Map.class) {
				return MAP;
			}
			return (type == List.class) ? LIST : null;
		}

	}

}
