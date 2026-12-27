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

package dev.abstraction4j.openfeature.spring.scanned;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import dev.openfeature.sdk.MutableContext;

import dev.abstraction4j.openfeature.core.EvaluationContextCustomizer;
import dev.abstraction4j.openfeature.core.FlagInvocation;

/**
 * Records the order customizers run in.
 */
public class RecordingCustomizer implements EvaluationContextCustomizer {

	public static final List<String> calls = new CopyOnWriteArrayList<>();

	private final String name;

	public RecordingCustomizer() {
		this("declared");
	}

	public RecordingCustomizer(String name) {
		this.name = name;
	}

	@Override
	public void customize(FlagInvocation invocation, MutableContext context) {
		calls.add(this.name + ":" + invocation.flagKey());
	}

}
