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

package dev.abstraction4j.openfeature.spring;

import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;

import org.springframework.aop.framework.AopProxyUtils;
import org.springframework.aot.hint.BindingReflectionHintsRegistrar;
import org.springframework.aot.hint.MemberCategory;
import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.TypeReference;
import org.springframework.beans.factory.config.ConstructorArgumentValues;
import org.springframework.core.annotation.MergedAnnotation;
import org.springframework.core.annotation.MergedAnnotations;
import org.springframework.core.annotation.MergedAnnotations.SearchStrategy;
import org.springframework.util.ObjectUtils;

import dev.abstraction4j.openfeature.core.ContextObject;
import dev.abstraction4j.openfeature.core.CustomizeContext;
import dev.abstraction4j.openfeature.core.FlagNaming;
import dev.abstraction4j.openfeature.core.FlagNamingStrategy;

/**
 * Runtime hints a GraalVM native image needs for feature flag beans.
 *
 * @author Joe Chambers
 */
final class FeatureFlagsHints {

	private static final BindingReflectionHintsRegistrar bindingHints = new BindingReflectionHintsRegistrar();

	/**
	 * Reflective access to declared fields: {@code ACCESS_DECLARED_FIELDS} from Spring
	 * Framework 7, {@code DECLARED_FIELDS} before it. Looked up by name, because each is
	 * missing from, or deprecated for removal in, the other.
	 */
	static final MemberCategory ACCESS_DECLARED_FIELDS = MemberCategory
		.valueOf(ObjectUtils.containsConstant(MemberCategory.values(), "ACCESS_DECLARED_FIELDS")
				? "ACCESS_DECLARED_FIELDS" : "DECLARED_FIELDS");

	private FeatureFlagsHints() {
	}

	/**
	 * Register the hints for a feature flag interface: its Spring AOP proxy, its methods,
	 * the records and beans its parameters are read from, the enums it returns, and the
	 * customizer and naming strategy classes created for it.
	 * @param hints the hints to add to
	 * @param featureFlagsInterface the interface
	 */
	static void registerInterface(RuntimeHints hints, Class<?> featureFlagsInterface) {
		hints.proxies().registerJdkProxy(AopProxyUtils.completeJdkProxyInterfaces(featureFlagsInterface));
		registerAnnotated(hints, featureFlagsInterface);
		for (Class<?> superInterface : featureFlagsInterface.getInterfaces()) {
			hints.reflection().registerType(superInterface, MemberCategory.INVOKE_PUBLIC_METHODS);
			registerAnnotated(hints, superInterface);
		}
		hints.reflection().registerType(featureFlagsInterface, MemberCategory.INVOKE_PUBLIC_METHODS);
		for (Method method : featureFlagsInterface.getMethods()) {
			registerAnnotated(hints, method);
			registerReturnType(hints, method.getGenericReturnType());
			for (Parameter parameter : method.getParameters()) {
				registerAnnotated(hints, parameter);
				Class<?> type = parameter.getType();
				if (parameter.isAnnotationPresent(ContextObject.class) || type.isRecord()) {
					bindingHints.registerReflectionHints(hints.reflection(), type);
				}
				else if (type.isEnum()) {
					hints.reflection().registerType(type, MemberCategory.INVOKE_PUBLIC_METHODS);
				}
			}
		}
	}

	private static void registerReturnType(RuntimeHints hints, Type type) {
		Type valueType = (type instanceof ParameterizedType parameterized) ? parameterized.getActualTypeArguments()[0]
				: type;
		if (valueType instanceof Class<?> valueClass && valueClass.isEnum()) {
			hints.reflection().registerType(valueClass, MemberCategory.INVOKE_PUBLIC_METHODS);
		}
	}

	private static void registerAnnotated(RuntimeHints hints, java.lang.reflect.AnnotatedElement element) {
		MergedAnnotations annotations = MergedAnnotations.from(element, SearchStrategy.DIRECT);
		// Merged annotations read the attributes of composed annotations reflectively.
		annotations.stream()
			.map(MergedAnnotation::getType)
			.filter((type) -> !type.getName().startsWith("java."))
			.distinct()
			.forEach((type) -> hints.reflection().registerType(type, MemberCategory.INVOKE_DECLARED_METHODS));
		annotations.stream(CustomizeContext.class)
			.flatMap((annotation) -> java.util.Arrays.stream(annotation.getClassArray("value")))
			.forEach((type) -> registerCreatable(hints, type));
		MergedAnnotation<FlagNaming> naming = annotations.get(FlagNaming.class);
		if (naming.isPresent() && naming.getClass("strategy") != FlagNamingStrategy.class) {
			registerCreatable(hints, naming.getClass("strategy"));
		}
	}

	/**
	 * Register the hints for the classes of an {@link EnableFeatureFlags} declaration.
	 * @param hints the hints to add to
	 * @param arguments the constructor arguments of its {@link FeatureFlagsDefaults} bean
	 */
	static void registerDefaults(RuntimeHints hints, ConstructorArgumentValues arguments) {
		ConstructorArgumentValues.ValueHolder strategy = arguments.getIndexedArgumentValue(1, null);
		if (strategy != null && strategy.getValue() instanceof String name && !name.isEmpty()) {
			registerCreatable(hints, TypeReference.of(name));
		}
		ConstructorArgumentValues.ValueHolder customizers = arguments.getIndexedArgumentValue(3, null);
		if (customizers != null && customizers.getValue() instanceof String[] names) {
			for (String name : names) {
				registerCreatable(hints, TypeReference.of(name));
			}
		}
	}

	private static void registerCreatable(RuntimeHints hints, Class<?> type) {
		registerCreatable(hints, TypeReference.of(type));
	}

	// Customizers and strategies that aren't beans are created by the bean factory.
	private static void registerCreatable(RuntimeHints hints, TypeReference type) {
		hints.reflection()
			.registerType(type, MemberCategory.INVOKE_DECLARED_CONSTRUCTORS, MemberCategory.INVOKE_DECLARED_METHODS,
					ACCESS_DECLARED_FIELDS);
	}

}
