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

import java.lang.reflect.AnnotatedElement;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Parameter;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import dev.openfeature.sdk.EvaluationContext;
import dev.openfeature.sdk.MutableContext;
import dev.openfeature.sdk.Value;
import org.jspecify.annotations.Nullable;
import org.springframework.core.annotation.MergedAnnotation;

/**
 * Builds the invocation context of a flag method from its arguments. The parameters are
 * examined once, when the proxy is created.
 *
 * @author Joe Chambers
 */
final class ContextBuilder {

	private final List<Contribution> contributions;

	private ContextBuilder(List<Contribution> contributions) {
		this.contributions = contributions;
	}

	/**
	 * Examine the parameters of a flag method.
	 * @param method the flag method
	 * @return the context builder
	 * @throws IllegalArgumentException if the parameters can't be mapped
	 */
	static ContextBuilder forMethod(Method method) {
		List<Contribution> contexts = new ArrayList<>();
		List<Contribution> others = new ArrayList<>();
		Set<String> names = new HashSet<>();
		int targetingKeys = 0;
		Parameter[] parameters = method.getParameters();
		for (int i = 0; i < parameters.length; i++) {
			Parameter parameter = parameters[i];
			boolean targetingKey = MergedAnnotationLookup.get(parameter, TargetingKey.class).isPresent();
			MergedAnnotation<ContextAttribute> attribute = MergedAnnotationLookup.get(parameter,
					ContextAttribute.class);
			MergedAnnotation<ContextObject> object = MergedAnnotationLookup.get(parameter, ContextObject.class);
			int annotations = (targetingKey ? 1 : 0) + (attribute.isPresent() ? 1 : 0) + (object.isPresent() ? 1 : 0);
			if (annotations > 1) {
				throw invalid(method, "parameter " + parameter.getName()
						+ " has more than one of @TargetingKey, @ContextAttribute and @ContextObject");
			}
			if (targetingKey) {
				targetingKeys++;
				others.add(new TargetingKeyContribution(i));
			}
			else if (object.isPresent()) {
				ObjectContribution contribution = ObjectContribution.of(method, i, parameter.getType(),
						object.getString("prefix"));
				targetingKeys += contribution.targetingKeys();
				contribution.names().forEach((name) -> addName(method, names, name));
				others.add(contribution);
			}
			else if (!attribute.isPresent() && EvaluationContext.class.isAssignableFrom(parameter.getType())) {
				contexts.add(new EvaluationContextContribution(i));
			}
			else {
				String name = attributeName(attribute);
				if (name.isBlank()) {
					name = parameterName(method, parameter);
				}
				addName(method, names, name);
				others.add(new AttributeContribution(i, name));
			}
		}
		if (targetingKeys > 1) {
			throw invalid(method, "more than one @TargetingKey");
		}
		// Context arguments go first so explicitly annotated parameters override them.
		List<Contribution> contributions = new ArrayList<>(contexts);
		contributions.addAll(others);
		return new ContextBuilder(List.copyOf(contributions));
	}

	private static String attributeName(MergedAnnotation<ContextAttribute> attribute) {
		return attribute.isPresent() ? attribute.getString("value") : "";
	}

	private static String parameterName(Method method, Parameter parameter) {
		if (!parameter.isNamePresent()) {
			throw invalid(method, "parameter names are not available; compile with -parameters or annotate "
					+ parameter.getName() + " with @ContextAttribute(\"name\")");
		}
		return parameter.getName();
	}

	private static void addName(Method method, Set<String> names, String name) {
		if (!names.add(name)) {
			throw invalid(method, "more than one context attribute is named '" + name + "'");
		}
	}

	private static IllegalArgumentException invalid(Method method, String problem) {
		return new IllegalArgumentException("Flag method " + FlagMethodInvoker.describe(method) + ": " + problem);
	}

	/**
	 * Build the context for a call.
	 * @param arguments the call's arguments
	 * @return the invocation context
	 */
	MutableContext build(@Nullable Object[] arguments) {
		Target target = new Target();
		for (Contribution contribution : this.contributions) {
			contribution.contribute(arguments, target);
		}
		return (target.targetingKey != null) ? new MutableContext(target.targetingKey, target.attributes)
				: new MutableContext(target.attributes);
	}

	/**
	 * The targeting key and attributes collected for one call.
	 */
	private static final class Target {

		private @Nullable String targetingKey;

		private final Map<String, Value> attributes = new LinkedHashMap<>();

	}

	/**
	 * What one parameter adds to the context.
	 */
	private interface Contribution {

		void contribute(@Nullable Object[] arguments, Target target);

	}

	/**
	 * A parameter that supplies the targeting key.
	 *
	 * @param index the parameter index
	 */
	private record TargetingKeyContribution(int index) implements Contribution {

		@Override
		public void contribute(@Nullable Object[] arguments, Target target) {
			Object argument = arguments[this.index];
			if (argument != null) {
				target.targetingKey = argument.toString();
			}
		}

	}

	/**
	 * A parameter that supplies one attribute.
	 *
	 * @param index the parameter index
	 * @param name the attribute name
	 */
	private record AttributeContribution(int index, String name) implements Contribution {

		@Override
		public void contribute(@Nullable Object[] arguments, Target target) {
			Object argument = arguments[this.index];
			if (argument != null) {
				target.attributes.put(this.name, ContextValues.toValue(argument));
			}
		}

	}

	/**
	 * An {@link EvaluationContext} parameter, merged into the context.
	 *
	 * @param index the parameter index
	 */
	private record EvaluationContextContribution(int index) implements Contribution {

		@Override
		public void contribute(@Nullable Object[] arguments, Target target) {
			if (arguments[this.index] instanceof EvaluationContext context) {
				String targetingKey = context.getTargetingKey();
				if (targetingKey != null && !targetingKey.isEmpty()) {
					target.targetingKey = targetingKey;
				}
				context.asMap().forEach((name, value) -> {
					if (!EvaluationContext.TARGETING_KEY.equals(name) && value != null) {
						target.attributes.put(name, value);
					}
				});
			}
		}

	}

	/**
	 * A {@link ContextObject} parameter: one attribute per record component or JavaBean
	 * property.
	 *
	 * @param index the parameter index
	 * @param properties the properties to read
	 */
	private record ObjectContribution(int index, List<Property> properties) implements Contribution {

		static ObjectContribution of(Method method, int index, Class<?> type, String prefix) {
			List<Property> properties = type.isRecord() ? recordProperties(type, prefix) : beanProperties(type, prefix);
			if (properties.isEmpty()) {
				throw invalid(method, "@ContextObject parameter type " + type.getName()
						+ " has no record components or JavaBean properties");
			}
			return new ObjectContribution(index, List.copyOf(properties));
		}

		private static List<Property> recordProperties(Class<?> type, String prefix) {
			List<Property> properties = new ArrayList<>();
			for (RecordComponent component : type.getRecordComponents()) {
				properties.add(Property.of(ContextValues.accessible(component.getAccessor()), component.getName(),
						component, prefix));
			}
			return properties;
		}

		private static List<Property> beanProperties(Class<?> type, String prefix) {
			List<Property> properties = new ArrayList<>();
			for (Method getter : type.getMethods()) {
				String name = propertyName(getter);
				if (name != null) {
					properties.add(Property.of(ContextValues.accessible(getter), name, getter, prefix));
				}
			}
			properties.sort(Comparator.comparing(Property::name));
			return properties;
		}

		private static @Nullable String propertyName(Method method) {
			if (Modifier.isStatic(method.getModifiers()) || method.getParameterCount() != 0
					|| method.getDeclaringClass() == Object.class) {
				return null;
			}
			String name = method.getName();
			Class<?> type = method.getReturnType();
			if (name.startsWith("get") && name.length() > 3 && type != void.class) {
				return decapitalize(name.substring(3));
			}
			if (name.startsWith("is") && name.length() > 2 && (type == boolean.class || type == Boolean.class)) {
				return decapitalize(name.substring(2));
			}
			return null;
		}

		// The JavaBeans rule, without depending on java.desktop: "URL" stays "URL".
		private static String decapitalize(String name) {
			if (name.length() > 1 && Character.isUpperCase(name.charAt(1)) && Character.isUpperCase(name.charAt(0))) {
				return name;
			}
			return Character.toLowerCase(name.charAt(0)) + name.substring(1);
		}

		int targetingKeys() {
			return (int) this.properties.stream().filter(Property::targetingKey).count();
		}

		List<String> names() {
			return this.properties.stream().filter((property) -> !property.targetingKey()).map(Property::name).toList();
		}

		@Override
		public void contribute(@Nullable Object[] arguments, Target target) {
			Object argument = arguments[this.index];
			if (argument == null) {
				return;
			}
			for (Property property : this.properties) {
				Object value = ContextValues.invoke(property.accessor(), argument);
				if (value == null) {
					continue;
				}
				if (property.targetingKey()) {
					target.targetingKey = value.toString();
				}
				else {
					target.attributes.put(property.name(), ContextValues.toValue(value));
				}
			}
		}

	}

	/**
	 * A record component or JavaBean property of a {@link ContextObject} parameter.
	 *
	 * @param accessor the accessor method
	 * @param name the attribute name, including the prefix
	 * @param targetingKey whether the property supplies the targeting key
	 */
	private record Property(Method accessor, String name, boolean targetingKey) {

		static Property of(Method accessor, String name, AnnotatedElement annotated, String prefix) {
			String attributeName = attributeName(MergedAnnotationLookup.get(annotated, ContextAttribute.class));
			return new Property(accessor, prefix + (attributeName.isBlank() ? name : attributeName),
					MergedAnnotationLookup.get(annotated, TargetingKey.class).isPresent());
		}

	}

}
