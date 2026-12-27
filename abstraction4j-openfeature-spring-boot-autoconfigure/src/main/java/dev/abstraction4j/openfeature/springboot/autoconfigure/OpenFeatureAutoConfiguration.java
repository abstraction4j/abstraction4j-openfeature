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

package dev.abstraction4j.openfeature.springboot.autoconfigure;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;

import dev.abstraction4j.openfeature.core.FlagNamingStrategy;
import dev.abstraction4j.openfeature.core.FlagNamingStyle;
import dev.abstraction4j.openfeature.spring.EnableOpenFeature;
import dev.abstraction4j.openfeature.spring.FeatureFlagsFactoryBean;

/**
 * Spring Boot auto-configuration for OpenFeature: applies {@link EnableOpenFeature}, and
 * registers a bean for every {@code FeatureFlags} interface in the auto-configuration
 * packages unless the application declares {@code @EnableFeatureFlags} itself.
 *
 * <p>
 * Enabled by default; set {@code abstraction4j.openfeature.enabled=false} to turn it off,
 * or {@code abstraction4j.openfeature.feature-flags.scan=false} to turn off only the
 * scanning. An {@code OpenFeatureAPI} bean from the application or another library is
 * used instead of {@code OpenFeatureAPI.getInstance()}; libraries that supply one should
 * order their auto-configuration before this one.
 *
 * @author Joe Chambers
 * @since 0.1.0
 */
@AutoConfiguration
@ConditionalOnBooleanProperty(name = "abstraction4j.openfeature.enabled", matchIfMissing = true)
@EnableOpenFeature
public class OpenFeatureAutoConfiguration {

	static final String NAMING_PROPERTY = "abstraction4j.openfeature.feature-flags.naming";

	static final String NAMING_PREFIX_PROPERTY = "abstraction4j.openfeature.feature-flags.naming-prefix";

	/**
	 * Create a new instance. Called by Spring Boot.
	 */
	public OpenFeatureAutoConfiguration() {
	}

	/**
	 * The application-level naming for derived flag keys, from the
	 * {@code abstraction4j.openfeature.feature-flags.naming} and {@code naming-prefix}
	 * properties.
	 * @param environment the environment
	 * @return the naming strategy
	 */
	@Bean
	@ConditionalOnMissingBean
	public FlagNamingStrategy flagNamingStrategy(Environment environment) {
		Binder binder = Binder.get(environment);
		FlagNamingStyle style = binder.bind(NAMING_PROPERTY, FlagNamingStyle.class).orElse(FlagNamingStyle.KEBAB_CASE);
		return style.withPrefix(binder.bind(NAMING_PREFIX_PROPERTY, String.class).orElse(""));
	}

	/**
	 * Scans the auto-configuration packages for feature flag interfaces, unless the
	 * application has registered some itself.
	 */
	@Configuration(proxyBeanMethods = false)
	@ConditionalOnMissingBean(FeatureFlagsFactoryBean.class)
	@ConditionalOnBooleanProperty(name = "abstraction4j.openfeature.feature-flags.scan", matchIfMissing = true)
	@Import(AutoConfiguredFeatureFlagsRegistrar.class)
	static class FeatureFlagsScanConfiguration {

	}

}
