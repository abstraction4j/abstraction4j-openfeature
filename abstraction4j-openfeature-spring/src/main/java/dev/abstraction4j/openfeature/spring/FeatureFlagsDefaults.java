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

import java.util.List;

import org.jspecify.annotations.Nullable;

import dev.abstraction4j.openfeature.core.EvaluationContextCustomizer;
import dev.abstraction4j.openfeature.core.FlagNamingStrategy;
import dev.abstraction4j.openfeature.core.FlagNamingStyle;

/**
 * The application-level naming and customizers of one {@link EnableFeatureFlags}
 * declaration, registered as a bean for the feature flag beans it scans.
 *
 * @author Joe Chambers
 */
class FeatureFlagsDefaults {

	private final @Nullable FlagNamingStyle namingStyle;

	private final String namingStrategy;

	private final String namingPrefix;

	private final List<String> customizers;

	/**
	 * Create a new instance. Classes are passed by name so that AOT-generated code can
	 * refer to classes that aren't public.
	 * @param namingStyle the naming style, or {@code null} if no naming is declared
	 * @param namingStrategy the naming strategy class name, or empty to use the style
	 * @param namingPrefix the naming prefix
	 * @param customizers the customizer class names
	 */
	FeatureFlagsDefaults(@Nullable FlagNamingStyle namingStyle, String namingStrategy, String namingPrefix,
			String[] customizers) {
		this.namingStyle = namingStyle;
		this.namingStrategy = namingStrategy;
		this.namingPrefix = namingPrefix;
		this.customizers = List.of(customizers);
	}

	/**
	 * Return the declared naming.
	 * @param resolver resolves a naming strategy class
	 * @return the naming strategy, or {@code null} if none is declared
	 */
	@Nullable FlagNamingStrategy naming(BeanFactoryInstanceResolver resolver) {
		FlagNamingStrategy strategy = this.namingStyle;
		if (!this.namingStrategy.isEmpty()) {
			strategy = (FlagNamingStrategy) resolver.resolve(resolver.load(this.namingStrategy), null);
		}
		return (strategy != null) ? strategy.withPrefix(this.namingPrefix) : null;
	}

	/**
	 * Return the declared customizers.
	 * @param resolver resolves a customizer class
	 * @return the customizers, in order
	 */
	List<EvaluationContextCustomizer> customizers(BeanFactoryInstanceResolver resolver) {
		return this.customizers.stream()
			.map((type) -> (EvaluationContextCustomizer) resolver.resolve(resolver.load(type), null))
			.toList();
	}

}
