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

/**
 * Puts OpenFeature into the application context: an {@code OpenFeatureAPI} bean (unless
 * there is one already), every {@code FeatureProvider} bean registered with it for its
 * {@link ProviderDomain domain}, a {@code Client} bean for the default provider and for
 * every known domain, and {@link OpenFeatureClients}. Only needed in applications that
 * don't use Spring Boot auto-configuration; {@link EnableFeatureFlags} implies it.
 *
 * @author Joe Chambers
 * @since 0.1.0
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
@Inherited
@Documented
@Import(OpenFeatureImportBeanDefinitionRegistrar.class)
public @interface EnableOpenFeature {

}
