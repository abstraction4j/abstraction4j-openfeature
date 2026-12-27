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

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Modifier;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.jspecify.annotations.Nullable;

/**
 * {@link InstanceResolver} used when the factory is built without one, as in tests: an
 * instance registered with the factory, or one created with the class's no-argument
 * constructor.
 *
 * @author Joe Chambers
 */
final class DefaultInstanceResolver implements InstanceResolver {

	private final List<Object> instances;

	private final Map<Class<?>, Object> created = new ConcurrentHashMap<>();

	DefaultInstanceResolver(List<Object> instances) {
		this.instances = List.copyOf(instances);
	}

	@Override
	public Object resolve(Class<?> type, @Nullable String name) {
		for (Object instance : this.instances) {
			if (instance.getClass() == type) {
				return instance;
			}
		}
		List<Object> candidates = this.instances.stream().filter(type::isInstance).toList();
		if (candidates.size() > 1) {
			throw new IllegalArgumentException(
					"More than one registered instance is a " + type.getName() + ": " + candidates);
		}
		if (candidates.size() == 1) {
			return candidates.get(0);
		}
		return this.created.computeIfAbsent(type, DefaultInstanceResolver::instantiate);
	}

	private static Object instantiate(Class<?> type) {
		if (type.isInterface() || Modifier.isAbstract(type.getModifiers())) {
			throw new IllegalArgumentException("Can't create an instance of " + type.getName()
					+ "; register one with FeatureFlagsFactory.Builder.instance(...)");
		}
		try {
			Constructor<?> constructor = type.getDeclaredConstructor();
			constructor.trySetAccessible();
			return constructor.newInstance();
		}
		catch (NoSuchMethodException ex) {
			throw new IllegalArgumentException(type.getName() + " has no no-argument constructor;"
					+ " register an instance with FeatureFlagsFactory.Builder.instance(...)", ex);
		}
		catch (InvocationTargetException ex) {
			throw new IllegalArgumentException("Creating " + type.getName() + " failed", ex.getCause());
		}
		catch (ReflectiveOperationException ex) {
			throw new IllegalArgumentException("Can't create an instance of " + type.getName(), ex);
		}
	}

}
