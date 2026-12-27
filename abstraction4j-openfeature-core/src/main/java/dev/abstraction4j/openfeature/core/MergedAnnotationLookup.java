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

import java.lang.annotation.Annotation;
import java.lang.reflect.AnnotatedElement;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;
import org.springframework.core.annotation.MergedAnnotation;
import org.springframework.core.annotation.MergedAnnotations;
import org.springframework.core.annotation.MergedAnnotations.SearchStrategy;

/**
 * Finds annotations with Spring's {@link MergedAnnotations}, so they can be declared
 * directly or on composed annotations, whose attributes can override them with
 * {@code @AliasFor}. Values are read from the merged annotations rather than from
 * synthesized annotation instances, so no proxies are created. Interfaces are searched
 * here, because {@code @Inherited} doesn't apply to them.
 *
 * @author Joe Chambers
 */
final class MergedAnnotationLookup {

	private MergedAnnotationLookup() {
	}

	/**
	 * Find the nearest annotation of a type declared on an element, directly or on a
	 * composed annotation.
	 * @param <A> the annotation type
	 * @param element the element
	 * @param annotationType the annotation type
	 * @return the merged annotation, which may be missing
	 */
	static <A extends Annotation> MergedAnnotation<A> get(AnnotatedElement element, Class<A> annotationType) {
		return MergedAnnotations.from(element, SearchStrategy.DIRECT).get(annotationType);
	}

	/**
	 * Find every annotation of a type declared on an element, directly or on composed
	 * annotations, nearest first.
	 * @param <A> the annotation type
	 * @param element the element
	 * @param annotationType the annotation type
	 * @return the merged annotations
	 */
	static <A extends Annotation> List<MergedAnnotation<A>> getAll(AnnotatedElement element, Class<A> annotationType) {
		return MergedAnnotations.from(element, SearchStrategy.DIRECT).stream(annotationType).toList();
	}

	/**
	 * Read the nearest declaration of an annotation on an interface or the interfaces it
	 * extends.
	 * @param <A> the annotation type
	 * @param <R> what is read from it
	 * @param type the interface
	 * @param annotationType the annotation type
	 * @param reader reads the attributes that matter, as a value with {@code equals}
	 * @return what was read, or {@code null} if no interface declares the annotation
	 * @throws IllegalArgumentException if the interface inherits different declarations
	 * and declares none itself
	 */
	static <A extends Annotation, R> @Nullable R findOnInterface(Class<?> type, Class<A> annotationType,
			Function<MergedAnnotation<A>, R> reader) {
		MergedAnnotation<A> declared = get(type, annotationType);
		if (declared.isPresent()) {
			return reader.apply(declared);
		}
		Set<R> inherited = new LinkedHashSet<>();
		for (Class<?> superInterface : type.getInterfaces()) {
			R value = findOnInterface(superInterface, annotationType, reader);
			if (value != null) {
				inherited.add(value);
			}
		}
		if (inherited.size() > 1) {
			throw new IllegalArgumentException(type.getName() + " inherits conflicting @"
					+ annotationType.getSimpleName() + " declarations " + inherited + "; declare one on it");
		}
		return inherited.isEmpty() ? null : inherited.iterator().next();
	}

	/**
	 * Return an interface and every interface it extends, the most general first and the
	 * interface itself last.
	 * @param type the interface
	 * @return the interfaces
	 */
	static List<Class<?>> hierarchy(Class<?> type) {
		Set<Class<?>> types = new LinkedHashSet<>();
		addHierarchy(type, types);
		return new ArrayList<>(types);
	}

	private static void addHierarchy(Class<?> type, Set<Class<?>> types) {
		for (Class<?> superInterface : type.getInterfaces()) {
			addHierarchy(superInterface, types);
		}
		types.add(type);
	}

}
