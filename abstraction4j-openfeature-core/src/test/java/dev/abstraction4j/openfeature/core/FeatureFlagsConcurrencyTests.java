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

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import java.util.stream.IntStream;

import dev.openfeature.sdk.EvaluationContext;
import dev.openfeature.sdk.FlagEvaluationDetails;
import dev.openfeature.sdk.MutableContext;
import dev.openfeature.sdk.OpenFeatureAPI;
import dev.openfeature.sdk.Value;
import dev.openfeature.sdk.providers.memory.Flag;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class FeatureFlagsConcurrencyTests {

	private static final int CALLS = 20_000;

	private static final ThreadLocal<String> cohort = new ThreadLocal<>();

	private OpenFeatureAPI api;

	@BeforeEach
	void setUp() {
		CountingCustomizer.created.set(0);
		this.api = TestFlags.api(Map.of("echo", echo()));
	}

	@Test
	void concurrentCalls_eachSeeOnlyTheirOwnContext() throws Exception {
		ConcurrentFlags flags = FeatureFlagsFactory.builder()
			.api(this.api)
			.customizer(new CohortCustomizer())
			.build()
			.create(ConcurrentFlags.class);

		List<String> results = Concurrently.run(CALLS,
				(i) -> withCohort("cohort-" + i, () -> flags.echo("customer-" + i, "country-" + i)));

		assertThat(results).containsExactlyElementsOf(
				IntStream.range(0, CALLS).mapToObj((i) -> "customer-" + i + "|country-" + i + "|cohort-" + i).toList());
	}

	@Test
	void concurrentCalls_detailsAndDefaultMethodBodiesSeeTheirOwnArguments() throws Exception {
		ConcurrentFlags flags = FeatureFlagsFactory.builder().api(this.api).build().create(ConcurrentFlags.class);

		List<String> results = Concurrently.run(CALLS, (i) -> {
			FlagEvaluationDetails<String> details = flags.echoDetails("customer-" + i, "country-" + i);
			return details.getValue() + "/" + flags.missing("customer-" + i);
		});

		assertThat(results).containsExactlyElementsOf(IntStream.range(0, CALLS)
			.mapToObj((i) -> "customer-" + i + "|country-" + i + "|none/fallback-customer-" + i)
			.toList());
	}

	@Test
	void concurrentCreate_createsOneCustomizerAndWorkingImplementations() throws Exception {
		FeatureFlagsFactory factory = FeatureFlagsFactory.builder().api(this.api).build();

		List<CountedFlags> created = Concurrently.run(Concurrently.THREADS * 4,
				(i) -> factory.create(CountedFlags.class));

		assertThat(CountingCustomizer.created).hasValue(1);
		Set<String> results = ConcurrentHashMap.newKeySet();
		created.forEach((flags) -> results.add(flags.echo("alice", "US")));
		assertThat(results).containsExactly("alice|US|counted");
	}

	private static <T> T withCohort(String value, Supplier<T> call) {
		cohort.set(value);
		try {
			return call.get();
		}
		finally {
			cohort.remove();
		}
	}

	// Echoes the context back, so each call can check it saw only its own values.
	private static Flag<String> echo() {
		return Flag.<String>builder()
			.variant("echo", "")
			.defaultVariant("echo")
			.contextEvaluator((flag, context) -> context.getTargetingKey() + "|" + string(context, "country") + "|"
					+ string(context, "cohort"))
			.build();
	}

	private static String string(EvaluationContext context, String name) {
		Value value = context.getValue(name);
		return (value != null) ? value.asString() : "none";
	}

	interface ConcurrentFlags extends FeatureFlags {

		@FeatureFlag("echo")
		String echo(@TargetingKey String customerId, @ContextAttribute String country);

		@FeatureFlag("echo")
		FlagEvaluationDetails<String> echoDetails(@TargetingKey String customerId, @ContextAttribute String country);

		@FeatureFlag
		default String missing(@TargetingKey String customerId) {
			return "fallback-" + customerId;
		}

	}

	@CustomizeContext(CountingCustomizer.class)
	interface CountedFlags extends FeatureFlags {

		@FeatureFlag("echo")
		String echo(@TargetingKey String customerId, @ContextAttribute String country);

	}

	// Reads a thread-bound value, as a customizer reading the MDC or a request would.
	static class CohortCustomizer implements EvaluationContextCustomizer {

		@Override
		public void customize(FlagInvocation invocation, MutableContext context) {
			String value = cohort.get();
			if (value != null) {
				context.add("cohort", value);
			}
		}

	}

	static class CountingCustomizer implements EvaluationContextCustomizer {

		static final AtomicInteger created = new AtomicInteger();

		CountingCustomizer() {
			created.incrementAndGet();
		}

		@Override
		public void customize(FlagInvocation invocation, MutableContext context) {
			context.add("cohort", "counted");
		}

	}

}
