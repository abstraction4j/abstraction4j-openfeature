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

import org.jspecify.annotations.Nullable;

/**
 * Derives the flag key of a flag method that has no explicit key in {@link FeatureFlag}.
 * {@link FlagNamingStyle} covers the common cases.
 *
 * <p>
 * Keys are derived once, when a proxy is created. Proxy creation fails if a strategy
 * returns {@code null} or a blank key.
 *
 * @author Joe Chambers
 * @since 0.1.0
 */
@FunctionalInterface
public interface FlagNamingStrategy {

	/**
	 * Derive the flag key for a method.
	 * @param method the flag method
	 * @return the flag key, which must have text
	 */
	@Nullable String flagKey(FlagMethod method);

	/**
	 * Return a strategy that puts a prefix in front of every key this one derives.
	 * @param prefix the prefix
	 * @return the prefixed strategy, or this strategy if the prefix is empty
	 */
	default FlagNamingStrategy withPrefix(String prefix) {
		if (prefix.isEmpty()) {
			return this;
		}
		return (method) -> {
			String key = flagKey(method);
			return (key != null && !key.isBlank()) ? prefix + key : key;
		};
	}

}
