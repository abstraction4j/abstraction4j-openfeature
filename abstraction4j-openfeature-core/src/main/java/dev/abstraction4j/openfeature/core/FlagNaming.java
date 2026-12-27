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
 * How flag keys are derived from method names, for methods without an explicit key in
 * {@link FeatureFlag}.
 *
 * <p>
 * Declared on a method, on a {@link FeatureFlags} interface (and inherited by interfaces
 * that extend it), or for the whole application; the most specific declaration wins as a
 * whole. Works as a meta-annotation, so a team can declare its naming once:
 *
 * <pre class="code">
 * &#064;Retention(RetentionPolicy.RUNTIME)
 * &#064;Target(ElementType.TYPE)
 * &#064;FlagNaming(value = FlagNamingStyle.SNAKE_CASE, prefix = "team_")
 * public &#064;interface TeamFlags {
 * }
 * </pre>
 *
 * @author Joe Chambers
 * @since 0.1.0
 * @see FlagNamingStyle
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ ElementType.TYPE, ElementType.METHOD, ElementType.ANNOTATION_TYPE })
@Documented
public @interface FlagNaming {

	/**
	 * The naming style. Ignored if {@link #strategy()} is set.
	 * @return the naming style
	 */
	FlagNamingStyle value() default FlagNamingStyle.KEBAB_CASE;

	/**
	 * A naming strategy of your own, used instead of {@link #value()}: the bean of that
	 * type, or an instance created by the bean factory if there is none. For an
	 * implementation created directly with {@link FeatureFlagsFactory}, as in a test, an
	 * instance registered with the factory, or one created with its no-argument
	 * constructor.
	 * @return the naming strategy class, or {@code FlagNamingStrategy.class} to use the
	 * style
	 */
	Class<? extends FlagNamingStrategy> strategy() default FlagNamingStrategy.class;

	/**
	 * A prefix put in front of every derived key. Explicit keys never get it.
	 * @return the prefix
	 */
	String prefix() default "";

}
