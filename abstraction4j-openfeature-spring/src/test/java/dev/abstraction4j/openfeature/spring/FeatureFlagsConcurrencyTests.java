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

package dev.abstraction4j.openfeature.spring;

import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import dev.openfeature.sdk.Client;
import dev.openfeature.sdk.EvaluationContext;
import dev.openfeature.sdk.MutableContext;
import dev.openfeature.sdk.OpenFeatureAPI;
import dev.openfeature.sdk.Value;
import dev.openfeature.sdk.providers.memory.Flag;
import dev.openfeature.sdk.providers.memory.InMemoryProvider;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.abstraction4j.openfeature.core.ContextAttribute;
import dev.abstraction4j.openfeature.core.EvaluationContextCustomizer;
import dev.abstraction4j.openfeature.core.FeatureFlag;
import dev.abstraction4j.openfeature.core.FlagInvocation;
import dev.abstraction4j.openfeature.core.TargetingKey;

import static org.assertj.core.api.Assertions.assertThat;

class FeatureFlagsConcurrencyTests {

	private static final int CALLS = 20_000;

	private static final ThreadLocal<String> cohort = new ThreadLocal<>();

	private final ApplicationContextRunner contextRunner = new ApplicationContextRunner();

	@Test
	void concurrentCallsOnBean_eachSeeOnlyTheirOwnContext() {
		this.contextRunner.withUserConfiguration(ConcurrencyConfiguration.class).run((context) -> {
			EchoFlags flags = context.getBean(EchoFlags.class);

			List<String> results = Concurrently.run(CALLS, (i) -> {
				cohort.set("cohort-" + i);
				try {
					return flags.echo("customer-" + i, "country-" + i);
				}
				finally {
					cohort.remove();
				}
			});

			assertThat(results).containsExactlyElementsOf(IntStream.range(0, CALLS)
				.mapToObj((i) -> "customer-" + i + "|country-" + i + "|cohort-" + i)
				.toList());
		});
	}

	@Test
	void concurrentClientLookups_returnOneClientPerDomain() throws Exception {
		OpenFeatureClients clients = new OpenFeatureClients(OpenFeatureAPI.createIsolated());

		List<Client> results = Concurrently.run(CALLS, (i) -> switch (i % 3) {
			case 0 -> clients.getDefault();
			case 1 -> clients.get("billing");
			default -> clients.get("checkout");
		});

		assertThat(results).doesNotContainNull();
		assertThat(results.stream().distinct()).containsExactlyInAnyOrder(clients.getDefault(), clients.get("billing"),
				clients.get("checkout"));
	}

	private static String string(EvaluationContext context, String name) {
		Value value = context.getValue(name);
		return (value != null) ? value.asString() : "none";
	}

	interface EchoFlags {

		@FeatureFlag("echo")
		String echo(@TargetingKey String customerId, @ContextAttribute String country);

	}

	@Configuration(proxyBeanMethods = false)
	@EnableFeatureFlags(interfaces = EchoFlags.class)
	static class ConcurrencyConfiguration {

		@Bean
		OpenFeatureAPI openFeatureAPI() {
			return OpenFeatureAPI.createIsolated();
		}

		@Bean
		InMemoryProvider provider() {
			Flag<String> echo = Flag.<String>builder()
				.variant("echo", "")
				.defaultVariant("echo")
				.contextEvaluator((flag, context) -> context.getTargetingKey() + "|" + string(context, "country") + "|"
						+ string(context, "cohort"))
				.build();
			return new InMemoryProvider(Map.of("echo", echo));
		}

		// A customizer bean that reads a thread-bound value, as one reading the MDC
		// would.
		@Bean
		EvaluationContextCustomizer cohortCustomizer() {
			return (FlagInvocation invocation, MutableContext context) -> {
				String value = cohort.get();
				if (value != null) {
					context.add("cohort", value);
				}
			};
		}

	}

}
