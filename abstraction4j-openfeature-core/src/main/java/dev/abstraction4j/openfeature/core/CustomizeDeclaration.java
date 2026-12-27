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

import java.util.List;

import org.springframework.core.annotation.MergedAnnotation;

/**
 * The attributes of a {@link CustomizeContext} declaration, merged with those of any
 * composed annotation it is declared on.
 *
 * @param customizers the customizer classes
 * @param inherit whether interface-level customizers apply to the method
 * @param excludeGlobal whether to skip the application-level customizers
 * @param beanName the bean name, or empty
 * @author Joe Chambers
 */
record CustomizeDeclaration(List<Class<?>> customizers, boolean inherit, boolean excludeGlobal, String beanName) {

	static CustomizeDeclaration of(MergedAnnotation<CustomizeContext> customization) {
		return new CustomizeDeclaration(List.of(customization.getClassArray("value")),
				customization.getBoolean("inherit"), customization.getBoolean("excludeGlobal"),
				customization.getString("beanName"));
	}

}
