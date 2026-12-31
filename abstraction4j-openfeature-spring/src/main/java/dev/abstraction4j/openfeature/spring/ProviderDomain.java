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
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * The OpenFeature domain a {@code FeatureProvider} bean is registered for, on the
 * provider class or its {@code @Bean} method. A provider without a domain is the default
 * provider.
 *
 * <p>
 * Providers can declare their domain in three ways, and the first that is present wins:
 * <ol>
 * <li>this annotation, which declares both the domain and whether the provider is the
 * default;</li>
 * <li>the properties {@code abstraction4j.openfeature.providers.<beanName>.domain} and
 * {@code abstraction4j.openfeature.providers.<beanName>.default}, each on its own;</li>
 * <li>the bean definition attributes {@link #DOMAIN_ATTRIBUTE} and
 * {@link #DEFAULT_ATTRIBUTE}, each on its own, for libraries that register provider bean
 * definitions in code.</li>
 * </ol>
 * So an application can always override what a library declares.
 *
 * @author Joe Chambers
 * @since 0.1.0
 * @see KnownDomains
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ ElementType.TYPE, ElementType.METHOD, ElementType.ANNOTATION_TYPE })
@Documented
public @interface ProviderDomain {

	/**
	 * Bean definition attribute naming the domain of a {@code FeatureProvider} bean, a
	 * non-blank {@code String}. Lets a library that registers provider bean definitions
	 * in code declare their domain without this annotation.
	 */
	String DOMAIN_ATTRIBUTE = "dev.abstraction4j.openfeature.spring.ProviderDomain.domain";

	/**
	 * Bean definition attribute declaring a {@code FeatureProvider} bean the default
	 * provider, a {@code Boolean}. With {@link #DOMAIN_ATTRIBUTE}, one provider bean is
	 * registered for its domain and as the default.
	 */
	String DEFAULT_ATTRIBUTE = "dev.abstraction4j.openfeature.spring.ProviderDomain.default";

	/**
	 * The OpenFeature domain.
	 * @return the domain
	 */
	String value();

	/**
	 * Whether the provider is also the default provider.
	 * @return {@code true} to register it as the default provider too
	 */
	boolean isDefault() default false;

}
