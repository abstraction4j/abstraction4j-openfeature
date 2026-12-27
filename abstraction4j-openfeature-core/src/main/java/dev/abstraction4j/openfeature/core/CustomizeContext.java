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
 * Applies {@link EvaluationContextCustomizer}s to every flag method of a
 * {@link FeatureFlags} interface (and of interfaces that extend it), or to one method.
 *
 * <p>
 * Customizers run after the context is built from the method's parameters, from the
 * broadest level to the narrowest: application, then interface (from the most general
 * super-interface to the interface itself), then method; within one annotation, in the
 * order listed. Works as a meta-annotation, so a set of customizers can be declared once:
 *
 * <pre class="code">
 * &#064;Retention(RetentionPolicy.RUNTIME)
 * &#064;Target({ ElementType.TYPE, ElementType.METHOD })
 * &#064;CustomizeContext(TenantCustomizer.class)
 * public &#064;interface TenantAware {
 * }
 * </pre>
 *
 * @author Joe Chambers
 * @since 0.1.0
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ ElementType.TYPE, ElementType.METHOD, ElementType.ANNOTATION_TYPE })
@Documented
public @interface CustomizeContext {

	/**
	 * The customizer classes. Each is the bean of that type, or an instance created by
	 * the bean factory if there is none. For an implementation created directly with
	 * {@link FeatureFlagsFactory}, as in a test, it is an instance registered with the
	 * factory, or one created with its no-argument constructor.
	 * @return the customizer classes
	 */
	Class<? extends EvaluationContextCustomizer>[] value() default {};

	/**
	 * On a method, whether the interface-level customizers also apply.
	 * @return {@code false} to skip the interface-level customizers
	 */
	boolean inherit() default true;

	/**
	 * Whether to skip the application-level customizers, for flags that must not carry
	 * the data they add.
	 * @return {@code true} to skip the application-level customizers
	 */
	boolean excludeGlobal() default false;

	/**
	 * In Spring, the name of the bean to use when several beans have the customizer's
	 * type. Requires exactly one customizer class.
	 * @return the bean name, or empty
	 */
	String beanName() default "";

}
