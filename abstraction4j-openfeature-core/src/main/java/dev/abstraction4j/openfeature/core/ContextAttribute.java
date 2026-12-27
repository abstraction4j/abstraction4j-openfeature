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

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Adds a flag method parameter to the evaluation context as an attribute; on a record
 * component or JavaBean getter of a {@link ContextObject} parameter, renames that
 * attribute.
 *
 * <p>
 * Strings, booleans, integers, doubles, {@code Instant}s, {@code Structure}s,
 * {@code Value}s, maps and lists map directly; {@code long}, {@code short} and
 * {@code byte} values become integers if they fit and fail otherwise; floats become
 * doubles; enums use {@code name()}; records become structures; anything else is
 * converted with {@code toString()}. {@code null} adds nothing.
 *
 * @author Joe Chambers
 * @since 0.1.0
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ ElementType.PARAMETER, ElementType.RECORD_COMPONENT, ElementType.METHOD, ElementType.ANNOTATION_TYPE })
@Documented
public @interface ContextAttribute {

	/**
	 * The attribute name; blank means the parameter or property name.
	 * @return the attribute name
	 */
	String value() default "";

}
