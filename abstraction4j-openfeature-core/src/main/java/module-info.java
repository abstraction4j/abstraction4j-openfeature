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
 * Feature flag interfaces for OpenFeature: {@code FeatureFlags}, its annotations and a
 * factory for their Spring AOP proxies. Uses Spring AOP and merged annotations, but not the
 * Spring container.
 */
@SuppressWarnings("requires-transitive-automatic")
module dev.abstraction4j.openfeature.core {

	requires transitive dev.openfeature.sdk;
	// Feature flag proxies implement Spring AOP's SpringProxy and Advised.
	requires transitive spring.aop;
	// MergedAnnotations and @AliasFor, for composed annotations.
	requires transitive spring.core;
	requires static org.jspecify;

	exports dev.abstraction4j.openfeature.core;

}
