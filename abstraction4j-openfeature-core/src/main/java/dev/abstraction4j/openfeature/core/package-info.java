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

/**
 * Feature flag interfaces: declare flags on an interface that extends
 * {@link dev.abstraction4j.openfeature.core.FeatureFlags}, and the Spring modules
 * register an implementation of it as a bean, created by
 * {@link dev.abstraction4j.openfeature.core.FeatureFlagsFactory}.
 */
@NullMarked
package dev.abstraction4j.openfeature.core;

import org.jspecify.annotations.NullMarked;
