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

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.RecordComponent;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import dev.openfeature.sdk.MutableStructure;
import dev.openfeature.sdk.Structure;
import dev.openfeature.sdk.Value;
import org.jspecify.annotations.Nullable;

/**
 * Converts between Java objects and OpenFeature {@link Value}s.
 *
 * @author Joe Chambers
 */
final class ContextValues {

	private static final ClassValue<List<Method>> RECORD_ACCESSORS = new ClassValue<>() {

		@Override
		protected List<Method> computeValue(Class<?> type) {
			List<Method> accessors = new ArrayList<>();
			for (RecordComponent component : type.getRecordComponents()) {
				accessors.add(accessible(component.getAccessor()));
			}
			return accessors;
		}

	};

	private ContextValues() {
	}

	/**
	 * Convert an object to a context value.
	 * @param value the object
	 * @return the value
	 * @throws IllegalArgumentException if a {@code long} doesn't fit in an integer
	 */
	static Value toValue(Object value) {
		return switch (value) {
			case Value v -> v;
			case String string -> new Value(string);
			case Boolean bool -> new Value(bool);
			case Integer integer -> new Value(integer);
			case Double number -> new Value(number);
			case Float number -> new Value(number.doubleValue());
			case Long number -> new Value(toInteger(number));
			case Short number -> new Value(number.intValue());
			case Byte number -> new Value(number.intValue());
			case Instant instant -> new Value(instant);
			case Structure structure -> new Value(structure);
			case Map<?, ?> map -> new Value(toStructure(map));
			case Collection<?> collection -> new Value(toList(collection));
			case Enum<?> constant -> new Value(constant.name());
			default -> value.getClass().isRecord() ? new Value(recordToStructure(value)) : new Value(value.toString());
		};
	}

	private static Integer toInteger(Long number) {
		if (number < Integer.MIN_VALUE || number > Integer.MAX_VALUE) {
			throw new IllegalArgumentException(
					number + " doesn't fit in an integer context attribute; pass it as a String or a double");
		}
		return number.intValue();
	}

	private static Structure toStructure(Map<?, ?> map) {
		Map<String, Value> values = new LinkedHashMap<>();
		map.forEach((key, value) -> {
			if (key != null && value != null) {
				values.put(key.toString(), toValue(value));
			}
		});
		return new MutableStructure(values);
	}

	private static List<Value> toList(Collection<?> collection) {
		List<Value> values = new ArrayList<>();
		for (Object element : collection) {
			values.add((element != null) ? toValue(element) : new Value());
		}
		return values;
	}

	private static Structure recordToStructure(Object record) {
		Map<String, Value> values = new LinkedHashMap<>();
		for (Method accessor : RECORD_ACCESSORS.get(record.getClass())) {
			Object component = invoke(accessor, record);
			if (component != null) {
				values.put(accessor.getName(), toValue(component));
			}
		}
		return new MutableStructure(values);
	}

	/**
	 * Convert a flag value to plain Java objects: maps, lists, strings, booleans, numbers
	 * and instants.
	 * @param value the value
	 * @return the object, or {@code null} for a null value
	 */
	static @Nullable Object toObject(Value value) {
		if (value.isNull()) {
			return null;
		}
		if (value.isStructure()) {
			return toMap(value.asStructure());
		}
		if (value.isList()) {
			List<@Nullable Object> list = new ArrayList<>();
			for (Value element : value.asList()) {
				list.add(toObject(element));
			}
			return list;
		}
		return value.asObject();
	}

	/**
	 * Convert a structure to a map of plain Java objects.
	 * @param structure the structure
	 * @return the map
	 */
	static Map<String, @Nullable Object> toMap(Structure structure) {
		Map<String, @Nullable Object> map = new LinkedHashMap<>();
		structure.asMap().forEach((key, value) -> map.put(key, (value != null) ? toObject(value) : null));
		return map;
	}

	/**
	 * Make a method accessible if it can be, so that accessors of non-public records and
	 * beans can be called.
	 * @param method the method
	 * @return the method
	 */
	static Method accessible(Method method) {
		method.trySetAccessible();
		return method;
	}

	/**
	 * Call an accessor, rethrowing what it throws.
	 * @param accessor the accessor
	 * @param target the object to call it on
	 * @return the result
	 */
	static @Nullable Object invoke(Method accessor, Object target) {
		try {
			return accessor.invoke(target);
		}
		catch (InvocationTargetException ex) {
			Throwable cause = ex.getCause();
			if (cause instanceof RuntimeException runtimeException) {
				throw runtimeException;
			}
			if (cause instanceof Error error) {
				throw error;
			}
			throw new IllegalStateException("Accessor " + accessor + " failed", cause);
		}
		catch (IllegalAccessException ex) {
			throw new IllegalStateException("Can't call " + accessor
					+ "; on the module path, open its package to dev.abstraction4j.openfeature.core", ex);
		}
	}

}
