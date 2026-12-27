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
 * Spring support for OpenFeature: {@code OpenFeatureAPI}, provider and client beans with
 * {@code @EnableOpenFeature}, and feature flag interfaces registered as beans with
 * {@code @EnableFeatureFlags}.
 */
@SuppressWarnings("requires-transitive-automatic")
module dev.abstraction4j.openfeature.spring {

	requires transitive dev.abstraction4j.openfeature.core;
	// Feature flag beans implement Spring AOP's SpringProxy and Advised, so callers must
	// read spring.aop.
	requires transitive spring.aop;
	requires transitive spring.beans;
	requires spring.core;

	// Only needed for @EnableOpenFeature and @EnableFeatureFlags, which are used from an
	// application context.
	requires static spring.context;
	// Spring AOT code generation; only used at build time.
	requires static java.compiler;
	requires static org.jspecify;

	exports dev.abstraction4j.openfeature.spring;

	// Spring instantiates the package-private registrars and post-processor reflectively.
	opens dev.abstraction4j.openfeature.spring to spring.beans, spring.context, spring.core;

}
