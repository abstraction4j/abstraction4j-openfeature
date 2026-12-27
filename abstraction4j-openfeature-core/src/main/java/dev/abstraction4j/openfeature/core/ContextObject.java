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
 * Adds one evaluation context attribute per record component or JavaBean property of a
 * flag method parameter. A component or getter annotated with {@link TargetingKey}
 * supplies the targeting key instead, and one annotated with {@link ContextAttribute} is
 * renamed. Values are converted as for {@link ContextAttribute}; nested records become
 * structures.
 *
 * @author Joe Chambers
 * @since 0.1.0
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ ElementType.PARAMETER, ElementType.ANNOTATION_TYPE })
@Documented
public @interface ContextObject {

	/**
	 * A prefix for the attribute names, for example {@code "customer."}.
	 * @return the prefix
	 */
	String prefix() default "";

}
