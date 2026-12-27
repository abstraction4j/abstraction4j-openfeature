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

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import dev.openfeature.sdk.EvaluationContext;
import dev.openfeature.sdk.MutableContext;
import dev.openfeature.sdk.OpenFeatureAPI;
import dev.openfeature.sdk.providers.memory.InMemoryProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

class CustomizeContextTests {

	private static final List<String> calls = new ArrayList<>();

	private final AtomicReference<EvaluationContext> captured = new AtomicReference<>();

	private OpenFeatureAPI api;

	@BeforeEach
	void setUp() {
		calls.clear();
		this.api = TestFlags.api(Map.of("flag", TestFlags.capturing(this.captured)));
		this.api.setProviderAndWait("checkout",
				new InMemoryProvider(Map.of("flag", TestFlags.capturing(this.captured))));
	}

	@Test
	void customizers_runFromBroadestToNarrowestAfterParameters() {
		FeatureFlagsFactory factory = FeatureFlagsFactory.builder()
			.api(this.api)
			.customizer(new Recording("application"))
			.build();

		factory.create(LayeredFlags.class).flag("alice");

		assertThat(calls).containsExactly("application", "base", "layered", "method:alice");
		assertThat(this.captured.get().getValue("level").asString()).isEqualTo("method");
	}

	@Test
	void customizer_seesInvocation() {
		AtomicReference<FlagInvocation> invocation = new AtomicReference<>();
		FeatureFlagsFactory factory = FeatureFlagsFactory.builder()
			.api(this.api)
			.customizer((call, context) -> invocation.set(call))
			.build();

		factory.create(LayeredFlags.class).flag("alice");

		assertThat(invocation.get().featureFlagsInterface()).isEqualTo(LayeredFlags.class);
		assertThat(invocation.get().method().getName()).isEqualTo("flag");
		assertThat(invocation.get().flagKey()).isEqualTo("flag");
		assertThat(invocation.get().domain()).isEqualTo("checkout");
		assertThat(invocation.get().arguments()).containsExactly("alice");
	}

	@Test
	void inheritFalse_skipsInterfaceLevel() {
		FeatureFlagsFactory factory = FeatureFlagsFactory.builder()
			.api(this.api)
			.customizer(new Recording("application"))
			.build();

		factory.create(LayeredFlags.class).notInherited();

		assertThat(calls).containsExactly("application", "method:none");
	}

	@Test
	void excludeGlobal_skipsApplicationLevel() {
		FeatureFlagsFactory factory = FeatureFlagsFactory.builder()
			.api(this.api)
			.customizer(new Recording("application"))
			.build();

		factory.create(LayeredFlags.class).private_();
		factory.create(PrivateFlags.class).flag();

		assertThat(calls).containsExactly("base", "layered", "method:none", "base");
	}

	@Test
	void composedAnnotation_appliesItsCustomizers() {
		FeatureFlagsFactory factory = FeatureFlagsFactory.builder().api(this.api).build();

		factory.create(ComposedFlags.class).flag();

		assertThat(this.captured.get().getValue("tenant").asString()).isEqualTo("acme");
	}

	@Test
	void domainLimitedApplicationCustomizer_appliesOnlyToItsDomain() {
		FeatureFlagsFactory factory = FeatureFlagsFactory.builder()
			.api(this.api)
			.customizer(new CheckoutOnly())
			.customizer(EvaluationContextCustomizer.forDomain("pricing", (invocation, context) -> calls.add("pricing")))
			.build();

		factory.create(LayeredFlags.class).flag("alice");
		factory.create(PrivateFlags.class).flag();
		factory.create(DefaultFlags.class).flag();

		assertThat(calls).filteredOn((call) -> call.startsWith("checkout") || call.equals("pricing"))
			.containsExactly("checkout-only");
	}

	@Test
	void registeredInstance_isUsedForDeclaredClass() {
		FeatureFlagsFactory factory = FeatureFlagsFactory.builder()
			.api(this.api)
			.instance(new TenantCustomizer("globex"))
			.build();

		factory.create(ComposedFlags.class).flag();

		assertThat(this.captured.get().getValue("tenant").asString()).isEqualTo("globex");
	}

	@Test
	void customizerAtSeveralLevels_runsOnceAtNarrowest() {
		TenantCustomizer tenant = new TenantCustomizer("initech");
		FeatureFlagsFactory factory = FeatureFlagsFactory.builder()
			.api(this.api)
			.customizer(tenant)
			.customizer(new Recording("after-tenant"))
			.build();

		factory.create(ComposedFlags.class).flag();

		assertThat(calls).containsExactly("after-tenant", "tenant");
	}

	@Test
	void instanceResolver_replacesDefaultResolution() {
		List<String> requested = new ArrayList<>();
		FeatureFlagsFactory factory = FeatureFlagsFactory.builder().api(this.api).instanceResolver((type, name) -> {
			requested.add(type.getSimpleName() + ":" + name);
			return new TenantCustomizer("resolved");
		}).build();

		factory.create(NamedFlags.class).flag();

		assertThat(requested).containsExactly("TenantCustomizer:tenantBean");
		assertThat(this.captured.get().getValue("tenant").asString()).isEqualTo("resolved");
	}

	@Test
	void customizerException_propagates() {
		FeatureFlagsFactory factory = FeatureFlagsFactory.builder().api(this.api).customizer((invocation, context) -> {
			throw new IllegalStateException("boom");
		}).build();

		DefaultFlags flags = factory.create(DefaultFlags.class);

		assertThatIllegalStateException().isThrownBy(flags::flag).withMessage("boom");
	}

	@Test
	void unresolvableCustomizers_failProxyCreation() {
		FeatureFlagsFactory factory = FeatureFlagsFactory.builder().api(this.api).build();
		FeatureFlagsFactory ambiguous = FeatureFlagsFactory.builder()
			.api(this.api)
			.instance(new BaseCustomizer())
			.instance(new LayeredCustomizer())
			.build();

		assertThatIllegalArgumentException().isThrownBy(() -> factory.create(BeanNameWithTwoClasses.class))
			.withMessageContaining("needs exactly one customizer class");
		assertThatIllegalArgumentException().isThrownBy(() -> factory.create(NoConstructorFlags.class))
			.withMessageContaining("has no no-argument constructor");
		assertThatIllegalArgumentException().isThrownBy(() -> factory.create(AbstractCustomizerFlags.class))
			.withMessageContaining("Can't create an instance");
		assertThatIllegalArgumentException().isThrownBy(() -> factory.create(FailingConstructorFlags.class))
			.withMessageContaining("Creating");
		assertThatIllegalArgumentException().isThrownBy(() -> ambiguous.create(RecordingFlags.class))
			.withMessageContaining("More than one registered instance");
	}

	@Test
	void privateConstructor_isUsed() {
		FeatureFlagsFactory factory = FeatureFlagsFactory.builder().api(this.api).build();

		factory.create(PrivateConstructorFlags.class).flag();

		assertThat(calls).containsExactly("private");
	}

	static class Recording implements EvaluationContextCustomizer {

		private final String name;

		Recording(String name) {
			this.name = name;
		}

		@Override
		public void customize(FlagInvocation invocation, MutableContext context) {
			calls.add(this.name);
			context.add("level", this.name);
		}

	}

	static class BaseCustomizer extends Recording {

		BaseCustomizer() {
			super("base");
		}

	}

	static class LayeredCustomizer extends Recording {

		LayeredCustomizer() {
			super("layered");
		}

	}

	static class MethodCustomizer implements EvaluationContextCustomizer {

		@Override
		public void customize(FlagInvocation invocation, MutableContext context) {
			String targetingKey = context.getTargetingKey();
			calls.add("method:" + ((targetingKey != null) ? targetingKey : "none"));
			context.add("level", "method");
		}

	}

	static class TenantCustomizer implements EvaluationContextCustomizer {

		private final String tenant;

		TenantCustomizer() {
			this("acme");
		}

		TenantCustomizer(String tenant) {
			this.tenant = tenant;
		}

		@Override
		public void customize(FlagInvocation invocation, MutableContext context) {
			calls.add("tenant");
			context.add("tenant", this.tenant);
		}

	}

	@FlagDomain("checkout")
	static class CheckoutOnly implements EvaluationContextCustomizer {

		@Override
		public void customize(FlagInvocation invocation, MutableContext context) {
			calls.add("checkout-only");
		}

	}

	static class NoConstructorCustomizer implements EvaluationContextCustomizer {

		NoConstructorCustomizer(String required) {
		}

		@Override
		public void customize(FlagInvocation invocation, MutableContext context) {
		}

	}

	abstract static class AbstractCustomizer implements EvaluationContextCustomizer {

	}

	static class FailingConstructorCustomizer implements EvaluationContextCustomizer {

		FailingConstructorCustomizer() {
			throw new IllegalStateException("can't create");
		}

		@Override
		public void customize(FlagInvocation invocation, MutableContext context) {
		}

	}

	static final class PrivateConstructorCustomizer implements EvaluationContextCustomizer {

		private PrivateConstructorCustomizer() {
		}

		@Override
		public void customize(FlagInvocation invocation, MutableContext context) {
			calls.add("private");
		}

	}

	@Retention(RetentionPolicy.RUNTIME)
	@Target({ ElementType.TYPE, ElementType.METHOD })
	@CustomizeContext(TenantCustomizer.class)
	@interface TenantAware {

	}

	@CustomizeContext(BaseCustomizer.class)
	interface BaseFlags extends FeatureFlags {

	}

	@FlagDomain("checkout")
	@CustomizeContext(LayeredCustomizer.class)
	interface LayeredFlags extends BaseFlags {

		@CustomizeContext(MethodCustomizer.class)
		boolean flag(@TargetingKey String customerId);

		@FeatureFlag("flag")
		@CustomizeContext(value = MethodCustomizer.class, inherit = false)
		boolean notInherited();

		@FeatureFlag("flag")
		@CustomizeContext(value = MethodCustomizer.class, excludeGlobal = true)
		boolean private_();

	}

	@CustomizeContext(excludeGlobal = true)
	interface PrivateFlags extends BaseFlags {

		boolean flag();

	}

	@TenantAware
	interface ComposedFlags extends FeatureFlags {

		boolean flag();

	}

	interface DefaultFlags extends FeatureFlags {

		boolean flag();

	}

	interface NamedFlags extends FeatureFlags {

		@CustomizeContext(value = TenantCustomizer.class, beanName = "tenantBean")
		boolean flag();

	}

	interface BeanNameWithTwoClasses extends FeatureFlags {

		@CustomizeContext(value = { TenantCustomizer.class, BaseCustomizer.class }, beanName = "tenantBean")
		boolean flag();

	}

	@CustomizeContext(NoConstructorCustomizer.class)
	interface NoConstructorFlags extends FeatureFlags {

		boolean flag();

	}

	@CustomizeContext(AbstractCustomizer.class)
	interface AbstractCustomizerFlags extends FeatureFlags {

		boolean flag();

	}

	@CustomizeContext(FailingConstructorCustomizer.class)
	interface FailingConstructorFlags extends FeatureFlags {

		boolean flag();

	}

	@CustomizeContext(PrivateConstructorCustomizer.class)
	interface PrivateConstructorFlags extends FeatureFlags {

		boolean flag();

	}

	@CustomizeContext(Recording.class)
	interface RecordingFlags extends FeatureFlags {

		boolean flag();

	}

}
