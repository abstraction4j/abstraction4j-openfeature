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

package dev.abstraction4j.openfeature.benchmarks;

import dev.openfeature.sdk.Reason;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import dev.abstraction4j.openfeature.benchmarks.BenchmarkFlags.HomeLayout;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Checks that each pair of benchmarks does the same work, so the comparison stays fair:
 * both sides evaluate the targeted variant, not the default.
 */
class FlagEvaluationBenchmarksTests {

	private final FlagEvaluationBenchmarks benchmarks = new FlagEvaluationBenchmarks();

	@BeforeEach
	void setUp() {
		this.benchmarks.setUp();
	}

	@Test
	void boolean_sameResult() {
		assertThat(this.benchmarks.clientBoolean()).isTrue();
		assertThat(this.benchmarks.flagsBoolean()).isTrue();
	}

	@Test
	void details_sameResult() {
		assertThat(this.benchmarks.clientDetails().getValue()).isTrue();
		assertThat(this.benchmarks.flagsDetails().getValue()).isTrue();
		assertThat(this.benchmarks.flagsDetails().getReason()).isEqualTo(this.benchmarks.clientDetails().getReason())
			.isEqualTo(Reason.TARGETING_MATCH.name());
	}

	@Test
	void contextAttributes_sameResult() {
		assertThat(this.benchmarks.clientContextAttributes()).isEqualTo(50);
		assertThat(this.benchmarks.flagsContextAttributes()).isEqualTo(50);
	}

	@Test
	void customizer_sameResult() {
		assertThat(this.benchmarks.clientCustomizer()).isTrue();
		assertThat(this.benchmarks.flagsCustomizer()).isTrue();
	}

	@Test
	void enum_sameResult() {
		assertThat(this.benchmarks.clientEnum()).isEqualTo(HomeLayout.GRID);
		assertThat(this.benchmarks.flagsEnum()).isEqualTo(HomeLayout.GRID);
	}

}
