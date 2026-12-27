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

import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import dev.openfeature.sdk.EvaluationContext;
import dev.openfeature.sdk.OpenFeatureAPI;
import dev.openfeature.sdk.providers.memory.Flag;
import dev.openfeature.sdk.providers.memory.InMemoryProvider;

/**
 * Flags and isolated OpenFeature APIs for tests, so no test touches the global API.
 */
final class TestFlags {

	private TestFlags() {
	}

	static OpenFeatureAPI api(Map<String, Flag<?>> flags) {
		OpenFeatureAPI api = OpenFeatureAPI.createIsolated();
		api.setProviderAndWait(new InMemoryProvider(flags));
		return api;
	}

	static <T> Flag<T> constant(T value) {
		return Flag.<T>builder().variant("only", value).defaultVariant("only").build();
	}

	static Flag<Boolean> capturing(AtomicReference<EvaluationContext> captured) {
		return Flag.<Boolean>builder()
			.variant("on", true)
			.variant("off", false)
			.defaultVariant("off")
			.contextEvaluator((flag, context) -> {
				captured.set(context);
				return true;
			})
			.build();
	}

}
