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

/**
 * The default marker interface for feature flag interfaces, in the style of Spring Data's
 * {@code Repository}. Extend it and declare one method per flag:
 *
 * <pre class="code">
 * &#064;FlagDomain("checkout")
 * public interface CheckoutFlags extends FeatureFlags {
 *
 *     boolean newCheckoutFlow(&#064;TargetingKey String customerId);
 *
 *     &#064;FeatureFlag(value = "checkout.max-items", defaultInt = 25)
 *     int maxItems(&#064;ContextObject Customer customer);
 *
 * }
 * </pre>
 *
 * Every abstract method is a flag, evaluated under the key in {@link FeatureFlag} or one
 * derived from the method name by a {@link FlagNamingStrategy}. Default methods are flags
 * only when annotated with {@link FeatureFlag}; their body supplies the default value.
 * Implementations are created by {@link FeatureFlagsFactory}, or registered as beans by
 * the Spring modules.
 *
 * <p>
 * Extending it is how the Spring modules find feature flag interfaces when they scan. An
 * application can scan for a marker interface of its own instead, with
 * {@code @EnableFeatureFlags(markerInterface = ...)}, or list its interfaces with
 * {@code @EnableFeatureFlags(interfaces = ...)}; those interfaces don't need to extend
 * this one.
 *
 * @author Joe Chambers
 * @since 0.1.0
 */
public interface FeatureFlags {

}
