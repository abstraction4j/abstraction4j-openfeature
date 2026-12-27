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

import org.springframework.beans.factory.annotation.Qualifier;

/**
 * Qualifies the OpenFeature {@code Client} of a domain for injection:
 *
 * <pre class="code">
 * BillingService(&#064;FeatureClient("billing") Client client) {
 *     this.client = client;
 * }
 * </pre>
 *
 * On a {@code Hook} bean (its class or {@code @Bean} method), adds the hook to that
 * domain's client instead of the API.
 *
 * @author Joe Chambers
 * @since 0.1.0
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ ElementType.FIELD, ElementType.METHOD, ElementType.PARAMETER, ElementType.TYPE, ElementType.ANNOTATION_TYPE })
@Documented
@Qualifier
public @interface FeatureClient {

	/**
	 * The OpenFeature domain.
	 * @return the domain
	 */
	String value();

}
