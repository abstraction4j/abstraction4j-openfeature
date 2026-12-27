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

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.springframework.context.annotation.Import;
import org.springframework.core.annotation.AliasFor;

import dev.abstraction4j.openfeature.core.EvaluationContextCustomizer;
import dev.abstraction4j.openfeature.core.FeatureFlags;
import dev.abstraction4j.openfeature.core.FlagNaming;

/**
 * Registers a bean for every interface that extends
 * {@link dev.abstraction4j.openfeature.core.FeatureFlags}, or the
 * {@link #markerInterface()} instead, in the given packages, as
 * {@code @EnableJdbcRepositories} does for repositories. Interfaces annotated with
 * {@link dev.abstraction4j.openfeature.core.NoFeatureFlagsBean} are skipped. To skip
 * scanning, list the interfaces in {@link #interfaces()}. Implies
 * {@link EnableOpenFeature}.
 *
 * <pre class="code">
 * &#064;Configuration
 * &#064;EnableFeatureFlags(basePackages = "com.example.flags",
 *     naming = &#064;FlagNaming(value = FlagNamingStyle.SNAKE_CASE, prefix = "shop."),
 *     customizers = RequestIdCustomizer.class)
 * class FeatureFlagConfiguration {
 * }
 * </pre>
 *
 * Each bean is named after its interface ({@code checkoutFlags}) and validated at
 * startup.
 *
 * @author Joe Chambers
 * @since 0.1.0
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
@Inherited
@Documented
@EnableOpenFeature
@Import(FeatureFlagsImportRegistrar.class)
public @interface EnableFeatureFlags {

	/**
	 * Alias for {@link #basePackages()}.
	 * @return the packages to scan
	 */
	@AliasFor("basePackages")
	String[] value() default {};

	/**
	 * The packages to scan for feature flag interfaces. Without packages,
	 * {@link #basePackageClasses()} or {@link #interfaces()}, the package of the
	 * annotated class is scanned.
	 * @return the packages to scan
	 */
	@AliasFor("value")
	String[] basePackages() default {};

	/**
	 * Classes whose packages are scanned, a type-safe alternative to
	 * {@link #basePackages()}.
	 * @return the classes whose packages are scanned
	 */
	Class<?>[] basePackageClasses() default {};

	/**
	 * The marker interface to scan for: every interface that extends it, except the
	 * marker itself, is registered. Defaults to
	 * {@link dev.abstraction4j.openfeature.core.FeatureFlags}; an application can use one
	 * of its own, so its interfaces don't depend on this library's types.
	 * @return the marker interface
	 */
	Class<?> markerInterface() default FeatureFlags.class;

	/**
	 * The feature flag interfaces to register, instead of scanning. They don't need to
	 * extend the marker interface. Can't be combined with {@link #basePackages()},
	 * {@link #basePackageClasses()} or {@link #markerInterface()}, which only apply to
	 * scanning.
	 * @return the interfaces, or empty to scan
	 */
	Class<?>[] interfaces() default {};

	/**
	 * The application-level naming for the interfaces this declaration registers: at most
	 * one {@link FlagNaming}. Without one, the {@code FlagNamingStrategy} bean is used if
	 * there is exactly one, and {@code KEBAB_CASE} otherwise.
	 * @return the naming, or empty
	 */
	FlagNaming[] naming() default {};

	/**
	 * Application-level customizers for the interfaces this declaration registers. They
	 * run in the order listed, before the {@link EvaluationContextCustomizer} beans, and
	 * are resolved like {@link dev.abstraction4j.openfeature.core.CustomizeContext}
	 * classes.
	 * @return the customizer classes
	 */
	Class<? extends EvaluationContextCustomizer>[] customizers() default {};

}
