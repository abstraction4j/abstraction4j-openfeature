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
 * The OpenFeature domain, and so the client and provider, that a {@link FeatureFlags}
 * interface evaluates its flags with. Inherited by interfaces that extend the annotated
 * one. Without it, flags are evaluated with the default provider.
 *
 * <p>
 * On an application-level {@link EvaluationContextCustomizer} (its class or, in Spring,
 * its {@code @Bean} method), it limits the customizer to interfaces of that domain.
 *
 * @author Joe Chambers
 * @since 0.1.0
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ ElementType.TYPE, ElementType.METHOD, ElementType.ANNOTATION_TYPE })
@Documented
public @interface FlagDomain {

	/**
	 * The OpenFeature domain.
	 * @return the domain
	 */
	String value();

}
