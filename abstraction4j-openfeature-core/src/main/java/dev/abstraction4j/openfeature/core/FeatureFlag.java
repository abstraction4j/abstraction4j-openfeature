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

import org.springframework.core.annotation.AliasFor;

/**
 * Declares the key and default value of a flag method on a {@link FeatureFlags}
 * interface. Works as a meta-annotation, and a composed annotation can override its
 * attributes with {@code @AliasFor}.
 *
 * <p>
 * Optional on abstract methods, which are always flags; required on default methods that
 * should be evaluated rather than invoked. A key is used only if it has text: without
 * one, the key is derived from the method name by the {@link FlagNamingStrategy} in
 * effect.
 *
 * <p>
 * The default value is returned when the flag can't be evaluated. It comes from, in
 * order:
 * <ol>
 * <li>a default method body, called with the method's arguments, which must not return
 * {@code null};</li>
 * <li>{@link #defaultExpression()}, resolved when the implementation is created;</li>
 * <li>the typed attribute that matches the return type: {@link #defaultBoolean()},
 * {@link #defaultInt()}, {@link #defaultLong()}, {@link #defaultDouble()} or
 * {@link #defaultString()} (for strings and enum constant names);</li>
 * <li>the return type's zero value: {@code false}, {@code 0}, {@code 0L}, {@code 0.0}, an
 * empty string, a null {@code Value}, or an empty structure, map or list. Enums have
 * none, so they need a default.</li>
 * </ol>
 * A typed attribute counts as declared only if it differs from its zero value, the
 * attribute's own default. Declaring more than one default, a typed attribute that
 * doesn't match the return type, or a default alongside a default method body fails when
 * the implementation is created.
 *
 * @author Joe Chambers
 * @since 0.1.0
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ ElementType.METHOD, ElementType.ANNOTATION_TYPE })
@Documented
public @interface FeatureFlag {

	/**
	 * The flag key. Used as written, without any naming prefix, if it has text; blank
	 * means the key is derived from the method name.
	 * @return the flag key, or blank to derive it
	 * @see #key()
	 */
	@AliasFor("key")
	String value() default "";

	/**
	 * Alias for {@link #value()}.
	 * @return the flag key, or blank to derive it
	 */
	@AliasFor("value")
	String key() default "";

	/**
	 * The default of a {@code boolean} flag.
	 * @return the default value
	 */
	boolean defaultBoolean() default false;

	/**
	 * The default of an {@code int} flag.
	 * @return the default value
	 */
	int defaultInt() default 0;

	/**
	 * The default of a {@code long} flag.
	 * @return the default value
	 */
	long defaultLong() default 0L;

	/**
	 * The default of a {@code double} flag.
	 * @return the default value
	 */
	double defaultDouble() default 0.0;

	/**
	 * The default of a {@code String} flag, or the name of the default constant of an
	 * enum flag.
	 * @return the default value
	 */
	String defaultString() default "";

	/**
	 * An expression for the default value, resolved once, when the implementation is
	 * created, and converted to the return type. In Spring it may contain property
	 * placeholders ({@code ${storefront.max-items:25}}) and SpEL expressions
	 * ({@code #{@limits.maxItems()}}), as {@code @Value} does; without Spring it needs a
	 * {@link DefaultExpressionResolver}. Not supported for object flags.
	 * @return the expression, or empty for none
	 */
	String defaultExpression() default "";

}
