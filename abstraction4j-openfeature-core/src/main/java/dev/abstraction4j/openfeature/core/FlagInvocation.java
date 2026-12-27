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

import java.lang.reflect.Method;
import java.util.List;

import org.jspecify.annotations.Nullable;

/**
 * A call on a flag method, as seen by an {@link EvaluationContextCustomizer}.
 *
 * @param featureFlagsInterface the interface being proxied
 * @param method the flag method
 * @param flagKey the key of the flag being evaluated
 * @param domain the OpenFeature domain, or {@code null} for the default provider
 * @param arguments the call's arguments, unmodifiable
 * @author Joe Chambers
 * @since 0.1.0
 */
public record FlagInvocation(Class<?> featureFlagsInterface, Method method, String flagKey, @Nullable String domain,
		List<@Nullable Object> arguments) {

}
