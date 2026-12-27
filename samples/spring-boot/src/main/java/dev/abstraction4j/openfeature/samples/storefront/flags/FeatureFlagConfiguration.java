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

package dev.abstraction4j.openfeature.samples.storefront.flags;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.abstraction4j.openfeature.core.FlagNaming;
import dev.abstraction4j.openfeature.core.FlagNamingStyle;
import dev.abstraction4j.openfeature.spring.EnableFeatureFlags;

/**
 * Registers the feature flag interfaces in this package, with kebab-case keys and
 * {@link RegionCustomizer} as an application-level customizer. Spring Boot would scan the
 * application's packages on its own; declaring {@code @EnableFeatureFlags} sets the
 * naming and customizers for the interfaces it registers.
 *
 * @author Joe Chambers
 */
@Configuration(proxyBeanMethods = false)
@EnableFeatureFlags(naming = @FlagNaming(FlagNamingStyle.KEBAB_CASE), customizers = RegionCustomizer.class)
public class FeatureFlagConfiguration {

	/**
	 * An application-level customizer, as a bean.
	 * @return the customizer
	 */
	@Bean
	public ChannelCustomizer channelCustomizer() {
		return new ChannelCustomizer();
	}

}
