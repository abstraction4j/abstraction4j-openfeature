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

import java.util.Map;
import java.util.concurrent.TimeUnit;

import dev.openfeature.sdk.Client;
import dev.openfeature.sdk.EvaluationContext;
import dev.openfeature.sdk.FlagEvaluationDetails;
import dev.openfeature.sdk.ImmutableContext;
import dev.openfeature.sdk.MutableContext;
import dev.openfeature.sdk.OpenFeatureAPI;
import dev.openfeature.sdk.Value;
import dev.openfeature.sdk.providers.memory.Flag;
import dev.openfeature.sdk.providers.memory.InMemoryProvider;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.Warmup;

import dev.abstraction4j.openfeature.benchmarks.BenchmarkFlags.HomeLayout;
import dev.abstraction4j.openfeature.core.FeatureFlagsFactory;

/**
 * Compares each kind of flag call made through a feature flag interface with the
 * equivalent call on the OpenFeature {@link Client}: same flag, same context, same
 * default. Benchmarks are paired by name, {@code client*} and {@code flags*}; the
 * difference is the cost of the interface (proxy, context built from parameters,
 * customizers, defaults and conversion).
 *
 * <p>
 * Flags are evaluated by the SDK's {@code InMemoryProvider}, which is cheap, so the
 * overhead isn't hidden by a slow provider.
 */
@State(Scope.Benchmark)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
@Fork(1)
public class FlagEvaluationBenchmarks {

	static final String CUSTOMER_ID = "alice";

	static final String COUNTRY = "US";

	static final int LOYALTY_POINTS = 1200;

	private Client client;

	private BenchmarkFlags flags;

	@Setup
	public void setUp() {
		OpenFeatureAPI api = OpenFeatureAPI.createIsolated();
		api.setProviderAndWait(new InMemoryProvider(flags()));
		this.client = api.getClient();
		this.flags = FeatureFlagsFactory.builder()
			.api(api)
			.instance(new RegionCustomizer())
			.build()
			.create(BenchmarkFlags.class);
	}

	@Benchmark
	public boolean clientBoolean() {
		return this.client.getBooleanValue("dark-mode", false, new ImmutableContext(CUSTOMER_ID));
	}

	@Benchmark
	public boolean flagsBoolean() {
		return this.flags.darkModeEnabled(CUSTOMER_ID);
	}

	@Benchmark
	public FlagEvaluationDetails<Boolean> clientDetails() {
		return this.client.getBooleanDetails("dark-mode", false, new ImmutableContext(CUSTOMER_ID));
	}

	@Benchmark
	public FlagEvaluationDetails<Boolean> flagsDetails() {
		return this.flags.darkModeDetails(CUSTOMER_ID);
	}

	@Benchmark
	public int clientContextAttributes() {
		EvaluationContext context = new ImmutableContext(CUSTOMER_ID,
				Map.of("country", new Value(COUNTRY), "loyaltyPoints", new Value(LOYALTY_POINTS)));
		return this.client.getIntegerValue("max-items", 10, context);
	}

	@Benchmark
	public int flagsContextAttributes() {
		return this.flags.maxItems(CUSTOMER_ID, COUNTRY, LOYALTY_POINTS);
	}

	@Benchmark
	public boolean clientCustomizer() {
		MutableContext context = new MutableContext(CUSTOMER_ID);
		context.add("region", RegionCustomizer.REGION);
		return this.client.getBooleanValue("express-shipping", false, context);
	}

	@Benchmark
	public boolean flagsCustomizer() {
		return this.flags.expressShipping(CUSTOMER_ID);
	}

	@Benchmark
	public HomeLayout clientEnum() {
		String name = this.client.getStringValue("home-layout", HomeLayout.CLASSIC.name(),
				new ImmutableContext(CUSTOMER_ID));
		try {
			return HomeLayout.valueOf(name);
		}
		catch (IllegalArgumentException ex) {
			return HomeLayout.CLASSIC;
		}
	}

	@Benchmark
	public HomeLayout flagsEnum() {
		return this.flags.homeLayout(CUSTOMER_ID);
	}

	static Map<String, Flag<?>> flags() {
		Flag<Boolean> darkMode = Flag.<Boolean>builder()
			.variant("on", true)
			.variant("off", false)
			.defaultVariant("off")
			.contextEvaluator((flag, context) -> CUSTOMER_ID.equals(context.getTargetingKey()))
			.build();
		Flag<Integer> maxItems = Flag.<Integer>builder()
			.variant("many", 50)
			.variant("few", 10)
			.defaultVariant("few")
			.contextEvaluator((flag,
					context) -> (COUNTRY.equals(context.getValue("country").asString())
							&& context.getValue("loyaltyPoints").asInteger() >= 1000) ? 50 : 10)
			.build();
		Flag<Boolean> expressShipping = Flag.<Boolean>builder()
			.variant("on", true)
			.variant("off", false)
			.defaultVariant("off")
			.contextEvaluator((flag, context) -> RegionCustomizer.REGION.equals(context.getValue("region").asString()))
			.build();
		Flag<String> homeLayout = Flag.<String>builder()
			.variant("grid", "GRID")
			.variant("classic", "CLASSIC")
			.defaultVariant("classic")
			.contextEvaluator((flag, context) -> CUSTOMER_ID.equals(context.getTargetingKey()) ? "GRID" : "CLASSIC")
			.build();
		return Map.of("dark-mode", darkMode, "max-items", maxItems, "express-shipping", expressShipping, "home-layout",
				homeLayout);
	}

}
