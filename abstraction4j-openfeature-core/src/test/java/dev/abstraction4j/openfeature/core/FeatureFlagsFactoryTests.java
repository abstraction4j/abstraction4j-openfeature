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

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import dev.openfeature.sdk.ErrorCode;
import dev.openfeature.sdk.FlagEvaluationDetails;
import dev.openfeature.sdk.MutableStructure;
import dev.openfeature.sdk.OpenFeatureAPI;
import dev.openfeature.sdk.Reason;
import dev.openfeature.sdk.Structure;
import dev.openfeature.sdk.Value;
import dev.openfeature.sdk.providers.memory.Flag;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.aop.framework.Advised;
import org.springframework.aop.support.AopUtils;

import dev.abstraction4j.openfeature.core.fixture.HiddenFlagsAccess;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FeatureFlagsFactoryTests {

	private static final Structure PROMOTION = new MutableStructure().add("code", "SAVE10").add("percent", 10);

	@Test
	void flagMethods_evaluateEachReturnType() {
		TypedFlags flags = factory(Map.of("enabled", TestFlags.constant(true), "banner", TestFlags.constant("Hi"),
				"max-items", TestFlags.constant(50), "big-number", TestFlags.constant(5_000_000_000L), "ratio",
				TestFlags.constant(0.5), "layout", TestFlags.constant("GRID"), "promotion",
				TestFlags.constant(new Value(PROMOTION)), "regions",
				TestFlags.constant(new Value(List.of(new Value("east"), new Value("west"))))))
			.create(TypedFlags.class);

		assertThat(flags.enabled()).isTrue();
		assertThat(flags.banner()).isEqualTo("Hi");
		assertThat(flags.maxItems()).isEqualTo(50);
		assertThat(flags.bigNumber()).isEqualTo(5_000_000_000L);
		assertThat(flags.ratio()).isEqualTo(0.5);
		assertThat(flags.layout()).isEqualTo(Layout.GRID);
		assertThat(flags.promotion().asStructure().getValue("code").asString()).isEqualTo("SAVE10");
		assertThat(flags.promotionStructure().getValue("percent").asInteger()).isEqualTo(10);
		assertThat(flags.promotionMap()).containsEntry("code", "SAVE10").containsEntry("percent", 10);
		assertThat(flags.regions()).containsExactly("east", "west");
	}

	@Test
	void missingFlags_returnDefaults() {
		TypedFlags flags = factory(Map.of()).create(TypedFlags.class);

		assertThat(flags.enabled()).isFalse();
		assertThat(flags.banner()).isEqualTo("Welcome");
		assertThat(flags.maxItems()).isEqualTo(25);
		assertThat(flags.bigNumber()).isEqualTo(7L);
		assertThat(flags.ratio()).isEqualTo(1.5);
		assertThat(flags.layout()).isEqualTo(Layout.CLASSIC);
		assertThat(flags.promotion().isNull()).isTrue();
		assertThat(flags.promotionStructure().isEmpty()).isTrue();
		assertThat(flags.promotionMap()).containsEntry("code", "NONE");
		assertThat(flags.regions()).containsExactly("everywhere");
	}

	@Test
	void unknownEnumConstant_returnsDefaultWithError() {
		TypedFlags flags = factory(Map.of("layout", TestFlags.constant("CAROUSEL"))).create(TypedFlags.class);

		FlagEvaluationDetails<Layout> details = flags.layoutDetails();

		assertThat(flags.layout()).isEqualTo(Layout.CLASSIC);
		assertThat(details.getValue()).isEqualTo(Layout.CLASSIC);
		assertThat(details.getErrorCode()).isEqualTo(ErrorCode.TYPE_MISMATCH);
		assertThat(details.getReason()).isEqualTo(Reason.ERROR.name());
	}

	@Test
	void objectFlagOfWrongShape_returnsDefault() {
		TypedFlags flags = factory(
				Map.of("promotion", TestFlags.constant(new Value("text")), "regions", TestFlags.constant(new Value(3))))
			.create(TypedFlags.class);

		assertThat(flags.promotionStructure().isEmpty()).isTrue();
		assertThat(flags.regions()).containsExactly("everywhere");
	}

	@Test
	void details_carryVariantAndReason() {
		DetailsFlags flags = factory(Map.of("express", TestFlags.constant(true), "layout", TestFlags.constant("GRID")))
			.create(DetailsFlags.class);

		FlagEvaluationDetails<Boolean> express = flags.express();
		FlagEvaluationDetails<Layout> layout = flags.layout();
		FlagEvaluationDetails<String> missing = flags.missing();

		assertThat(express.getValue()).isTrue();
		assertThat(express.getVariant()).isEqualTo("only");
		assertThat(express.getFlagKey()).isEqualTo("express");
		assertThat(layout.getValue()).isEqualTo(Layout.GRID);
		assertThat(missing.getValue()).isEqualTo("fallback");
		assertThat(missing.getErrorCode()).isEqualTo(ErrorCode.FLAG_NOT_FOUND);
	}

	@Test
	void typeMismatch_returnsDefault() {
		TypedFlags flags = factory(Map.of("max-items", TestFlags.constant("lots"))).create(TypedFlags.class);

		assertThat(flags.maxItems()).isEqualTo(25);
	}

	@Test
	void defaultMethodBody_isTheDefaultAndSeesArguments() {
		BodyFlags flags = factory(Map.of()).create(BodyFlags.class);

		assertThat(flags.greeting("de")).isEqualTo("Willkommen");
		assertThat(flags.greeting("en")).isEqualTo("Welcome");
		assertThat(flags.greetingDetails("de").getValue()).isEqualTo("Willkommen");
	}

	@Test
	void defaultMethodBody_isIgnoredWhenFlagExists() {
		BodyFlags flags = factory(Map.of("greeting", TestFlags.constant("Hey"))).create(BodyFlags.class);

		assertThat(flags.greeting("de")).isEqualTo("Hey");
	}

	@Test
	void defaultMethodWithoutFeatureFlag_isInvokedDirectly() {
		BodyFlags flags = factory(Map.of("greeting", TestFlags.constant("Hey"))).create(BodyFlags.class);

		assertThat(flags.shout("en")).isEqualTo("HEY!");
	}

	@Test
	void exceptionFromDefaultMethodBody_propagates() {
		BodyFlags flags = factory(Map.of()).create(BodyFlags.class);

		assertThatThrownBy(flags::failing).isInstanceOf(IllegalStateException.class).hasMessage("no default");
	}

	@Test
	void nullFromDefaultMethodBody_fails() {
		BodyFlags flags = factory(Map.of("nothing", TestFlags.constant("Hey"))).create(BodyFlags.class);

		assertThatThrownBy(flags::nothing).isInstanceOf(IllegalStateException.class)
			.hasMessage("Default method BodyFlags.nothing() returned null; it must return a default value");
	}

	@Test
	void nonPublicInterfaceInAnotherPackage_works() {
		String shout = HiddenFlagsAccess.shout(factory(Map.of()));

		assertThat(shout).isEqualTo("HELLO");
	}

	@Test
	void objectMethods_doNotEvaluateFlags() {
		AtomicInteger evaluations = new AtomicInteger();
		Flag<Boolean> counting = Flag.<Boolean>builder()
			.variant("on", true)
			.defaultVariant("on")
			.contextEvaluator((flag, context) -> evaluations.incrementAndGet() > 0)
			.build();
		ObjectMethodFlags flags = factory(Map.of("enabled", counting)).create(ObjectMethodFlags.class);
		ObjectMethodFlags other = factory(Map.of()).create(ObjectMethodFlags.class);

		assertThat(flags).isEqualTo(flags).isNotEqualTo(other);
		assertThat(flags.hashCode()).isEqualTo(flags.hashCode());
		assertThat(flags.toString())
			.isEqualTo("FeatureFlags proxy for " + ObjectMethodFlags.class.getName() + " (domain checkout)");
		assertThat(other.toString()).endsWith("(domain checkout)");
		assertThat(evaluations).hasValue(0);
		assertThat(flags.enabled()).isTrue();
		assertThat(evaluations).hasValue(1);
	}

	@Test
	void redeclaredEqualsAndHashCode_useIdentity() {
		RedeclaredObjectMethods flags = factory(Map.of()).create(RedeclaredObjectMethods.class);
		RedeclaredObjectMethods other = factory(Map.of()).create(RedeclaredObjectMethods.class);

		assertThat(flags.equals(flags)).isTrue();
		assertThat(flags.equals(other)).isFalse();
		assertThat(flags.hashCode()).isEqualTo(System.identityHashCode(flags));
	}

	@Test
	void implementations_areSpringAopProxies() {
		ObjectMethodFlags flags = factory(Map.of()).create(ObjectMethodFlags.class);

		assertThat(flags).isInstanceOf(Advised.class);
		assertThat(AopUtils.isJdkDynamicProxy(flags)).isTrue();
	}

	@Test
	void domain_selectsClient() {
		OpenFeatureAPI api = TestFlags.api(Map.of("enabled", TestFlags.constant(false)));
		api.setProviderAndWait("checkout",
				new dev.openfeature.sdk.providers.memory.InMemoryProvider(Map.of("enabled", TestFlags.constant(true))));
		FeatureFlagsFactory factory = FeatureFlagsFactory.builder().api(api).build();

		assertThat(factory.create(ObjectMethodFlags.class).enabled()).isTrue();
		assertThat(factory.create(DefaultDomainFlags.class).enabled()).isFalse();
		assertThat(factory.create(InheritedDomainFlags.class).enabled()).isTrue();
	}

	@Test
	void clients_receivesDomain() {
		OpenFeatureAPI api = TestFlags.api(Map.of("enabled", TestFlags.constant(true)));
		java.util.List<String> domains = new java.util.ArrayList<>();
		FeatureFlagsFactory factory = FeatureFlagsFactory.builder().clients((domain) -> {
			domains.add(String.valueOf(domain));
			return api.getClient();
		}).build();

		factory.create(ObjectMethodFlags.class);
		factory.create(DefaultDomainFlags.class);

		assertThat(domains).containsExactly("checkout", "null");
	}

	@Test
	void defaultBuilder_usesGlobalApi() {
		FeatureFlagsFactory factory = FeatureFlagsFactory.builder().build();

		assertThat(factory.create(DefaultDomainFlags.class).enabled()).isFalse();
		assertThat(factory.create(ObjectMethodFlags.class).enabled()).isFalse();
	}

	@Test
	void create_rejectsTypesThatAreNotFeatureFlagsInterfaces() {
		FeatureFlagsFactory factory = factory(Map.of());

		assertThatIllegalArgumentException().isThrownBy(() -> factory.create(FeatureFlags.class))
			.withMessageContaining("is a marker interface and has no flags");
		assertThatIllegalArgumentException().isThrownBy(() -> factory.create(NotAnInterface.class))
			.withMessageContaining("is not an interface");
		assertThatIllegalArgumentException().isThrownBy(() -> factory.create(Deprecated.class))
			.withMessageContaining("is not an interface");
	}

	@Test
	void create_implementsInterfacesThatDoNotExtendFeatureFlags() {
		OwnMarkerFlags flags = factory(Map.of("enabled", TestFlags.constant(true))).create(OwnMarkerFlags.class);

		assertThat(flags.enabled()).isTrue();
		assertThat(flags).isInstanceOf(OwnMarker.class).isNotInstanceOf(FeatureFlags.class);
	}

	@Test
	void undeclaredDefaults_areZeroValues() {
		ZeroFlags flags = factory(Map.of()).create(ZeroFlags.class);

		assertThat(flags.enabled()).isFalse();
		assertThat(flags.enabledByDefault()).isTrue();
		assertThat(flags.banner()).isEmpty();
		assertThat(flags.maxItems()).isZero();
		assertThat(flags.bigNumber()).isZero();
		assertThat(flags.ratio()).isZero();
		assertThat(flags.promotion().isNull()).isTrue();
		assertThat(flags.promotionStructure().isEmpty()).isTrue();
		assertThat(flags.promotionMap()).isEmpty();
		assertThat(flags.regions()).isEmpty();
		assertThat(flags.maxItemsDetails().getValue()).isZero();
	}

	@Test
	void defaultExpressions_areResolvedOnceWhenCreated() {
		AtomicInteger resolutions = new AtomicInteger();
		Map<String, Object> values = Map.of("max", 40, "layout", Layout.GRID);
		ExpressionFlags flags = FeatureFlagsFactory.builder()
			.api(TestFlags.api(Map.of()))
			.defaultExpressionResolver((expression, type) -> {
				resolutions.incrementAndGet();
				return values.get(expression);
			})
			.build()
			.create(ExpressionFlags.class);

		assertThat(flags.maxItems()).isEqualTo(40);
		assertThat(flags.maxItems()).isEqualTo(40);
		assertThat(flags.layout()).isEqualTo(Layout.GRID);
		assertThat(resolutions).hasValue(2);
	}

	@Test
	void defaultExpressions_passTheWrappedValueType() {
		Map<String, Class<?>> types = new HashMap<>();
		FeatureFlagsFactory.builder().api(TestFlags.api(Map.of())).defaultExpressionResolver((expression, type) -> {
			types.put(expression, type);
			return expression.equals("max") ? (Object) 1 : Layout.GRID;
		}).build().create(ExpressionFlags.class);

		assertThat(types).containsEntry("max", Integer.class).containsEntry("layout", Layout.class);
	}

	@Test
	void create_rejectsInvalidDefaultExpressions() {
		FeatureFlagsFactory withoutResolver = factory(Map.of());

		assertThatIllegalArgumentException().isThrownBy(() -> withoutResolver.create(MaxItemsExpression.class))
			.withMessageContaining("defaultExpression 'max' needs a DefaultExpressionResolver");
		assertThatIllegalArgumentException().isThrownBy(() -> expressions(null).create(MaxItemsExpression.class))
			.withMessageContaining("defaultExpression 'max' resolved to null");
		assertThatIllegalArgumentException().isThrownBy(() -> expressions("forty").create(MaxItemsExpression.class))
			.withMessageContaining("resolved to a java.lang.String, not a java.lang.Integer");
		assertThatIllegalArgumentException()
			.isThrownBy(() -> FeatureFlagsFactory.builder().defaultExpressionResolver((expression, type) -> {
				throw new IllegalStateException("no such property");
			}).build().create(MaxItemsExpression.class))
			.withMessageContaining("can't resolve defaultExpression 'max': no such property");
		assertThatIllegalArgumentException().isThrownBy(() -> expressions(1).create(ObjectExpressionDefault.class))
			.withMessageContaining("object flags can't declare defaultExpression");
	}

	@Test
	void create_rejectsMissingOrConflictingDefaults() {
		FeatureFlagsFactory factory = factory(Map.of());

		assertThatIllegalArgumentException().isThrownBy(() -> factory.create(MissingEnumDefault.class))
			.withMessageContaining("needs a default value, because an enum has no zero value");
		assertThatIllegalArgumentException().isThrownBy(() -> factory.create(UnknownEnumDefault.class))
			.withMessageContaining("invalid defaultString 'CAROUSEL'");
		assertThatIllegalArgumentException().isThrownBy(() -> factory.create(MismatchedDefault.class))
			.withMessageContaining("defaultLong doesn't match the return type int; use defaultInt");
		assertThatIllegalArgumentException().isThrownBy(() -> factory.create(TwoDefaults.class))
			.withMessageContaining("declares more than one default: defaultInt, defaultString");
		assertThatIllegalArgumentException().isThrownBy(() -> factory.create(ExpressionAndTypedDefault.class))
			.withMessageContaining("declares more than one default: defaultExpression, defaultInt");
		assertThatIllegalArgumentException().isThrownBy(() -> factory.create(ObjectDefault.class))
			.withMessageContaining("object flags can't declare defaultString");
		assertThatIllegalArgumentException().isThrownBy(() -> factory.create(BodyAndDefault.class))
			.withMessageContaining("its body supplies the default; remove defaultString");
	}

	@Test
	void create_rejectsNull() {
		assertThatIllegalArgumentException().isThrownBy(() -> factory(Map.of()).create(null))
			.withMessage("'type' must not be null");
	}

	@Test
	void builder_rejectsNullArguments() {
		FeatureFlagsFactory.Builder builder = FeatureFlagsFactory.builder();

		assertThatIllegalArgumentException().isThrownBy(() -> builder.api(null)).withMessage("'api' must not be null");
		assertThatIllegalArgumentException().isThrownBy(() -> builder.client(null))
			.withMessage("'client' must not be null");
		assertThatIllegalArgumentException().isThrownBy(() -> builder.clients(null))
			.withMessage("'clients' must not be null");
		assertThatIllegalArgumentException().isThrownBy(() -> builder.customizer(null))
			.withMessage("'customizer' must not be null");
		assertThatIllegalArgumentException().isThrownBy(() -> builder.instance(null))
			.withMessage("'instance' must not be null");
		assertThatIllegalArgumentException().isThrownBy(() -> builder.instanceResolver(null))
			.withMessage("'instanceResolver' must not be null");
		assertThatIllegalArgumentException().isThrownBy(() -> builder.naming(null))
			.withMessage("'naming' must not be null");
		assertThatIllegalArgumentException().isThrownBy(() -> builder.defaultExpressionResolver(null))
			.withMessage("'defaultExpressionResolver' must not be null");
	}

	@Test
	void forDomain_rejectsEmptyDomainAndNullCustomizer() {
		EvaluationContextCustomizer customizer = (invocation, context) -> {
		};

		assertThatIllegalArgumentException().isThrownBy(() -> EvaluationContextCustomizer.forDomain(" ", customizer))
			.withMessage("'domain' must not be empty");
		assertThatIllegalArgumentException().isThrownBy(() -> EvaluationContextCustomizer.forDomain("checkout", null))
			.withMessage("'customizer' must not be null");
	}

	@Test
	void create_rejectsInvalidMethods() {
		FeatureFlagsFactory factory = factory(Map.of());

		assertThatIllegalArgumentException().isThrownBy(() -> factory.create(UnsupportedReturnType.class))
			.withMessageContaining("UnsupportedReturnType.when()")
			.withMessageContaining("unsupported return type java.time.Instant");
		assertThatIllegalArgumentException().isThrownBy(() -> factory.create(RawDetails.class))
			.withMessageContaining("unsupported return type");
		assertThatIllegalArgumentException().isThrownBy(() -> factory.create(BlankDomain.class))
			.withMessageContaining("must name a domain");
		assertThatIllegalArgumentException().isThrownBy(() -> factory.create(ConflictingDomains.class))
			.withMessageContaining("inherits conflicting @FlagDomain declarations");
	}

	private static FeatureFlagsFactory factory(Map<String, Flag<?>> flags) {
		return FeatureFlagsFactory.builder().api(TestFlags.api(flags)).build();
	}

	private static FeatureFlagsFactory expressions(@Nullable Object value) {
		return FeatureFlagsFactory.builder()
			.api(TestFlags.api(Map.of()))
			.defaultExpressionResolver((expression, type) -> value)
			.build();
	}

	public enum Layout {

		GRID, CLASSIC

	}

	public interface TypedFlags extends FeatureFlags {

		boolean enabled();

		@FeatureFlag(defaultString = "Welcome")
		String banner();

		@FeatureFlag(defaultInt = 25)
		int maxItems();

		@FeatureFlag(defaultLong = 7)
		long bigNumber();

		@FeatureFlag(defaultDouble = 1.5)
		double ratio();

		@FeatureFlag(defaultString = "CLASSIC")
		Layout layout();

		@FeatureFlag("layout")
		default FlagEvaluationDetails<Layout> layoutDetails() {
			return FlagEvaluationDetails.<Layout>builder().value(Layout.CLASSIC).build();
		}

		@FeatureFlag
		default Value promotion() {
			return new Value();
		}

		@FeatureFlag("promotion")
		default Structure promotionStructure() {
			return new MutableStructure();
		}

		@FeatureFlag("promotion")
		default Map<String, Object> promotionMap() {
			return Map.of("code", "NONE");
		}

		@FeatureFlag
		default List<String> regions() {
			return List.of("everywhere");
		}

	}

	interface DetailsFlags extends FeatureFlags {

		FlagEvaluationDetails<Boolean> express();

		@FeatureFlag(defaultString = "CLASSIC")
		FlagEvaluationDetails<Layout> layout();

		@FeatureFlag(defaultString = "fallback")
		FlagEvaluationDetails<String> missing();

	}

	public interface BodyFlags extends FeatureFlags {

		@FeatureFlag
		default String greeting(String language) {
			return language.equals("de") ? "Willkommen" : "Welcome";
		}

		@FeatureFlag("greeting")
		default FlagEvaluationDetails<String> greetingDetails(String language) {
			return FlagEvaluationDetails.<String>builder().value(greeting(language)).build();
		}

		default String shout(String language) {
			return greeting(language).toUpperCase() + "!";
		}

		@FeatureFlag
		default String failing() {
			throw new IllegalStateException("no default");
		}

		@FeatureFlag
		default @Nullable String nothing() {
			return null;
		}

	}

	@FlagDomain("checkout")
	interface ObjectMethodFlags extends FeatureFlags {

		boolean enabled();

		@Override
		String toString();

	}

	@SuppressWarnings("EqualsHashCode")
	interface RedeclaredObjectMethods extends FeatureFlags {

		@Override
		boolean equals(Object other);

		@Override
		int hashCode();

	}

	interface DefaultDomainFlags extends FeatureFlags {

		boolean enabled();

	}

	interface InheritedDomainFlags extends ObjectMethodFlags {

	}

	@FlagDomain("pricing")
	interface PricingFlags extends FeatureFlags {

	}

	interface ConflictingDomains extends ObjectMethodFlags, PricingFlags {

	}

	@FlagDomain(" ")
	interface BlankDomain extends FeatureFlags {

	}

	interface OwnMarker {

	}

	interface OwnMarkerFlags extends OwnMarker {

		boolean enabled();

	}

	static class NotAnInterface implements FeatureFlags {

	}

	interface UnsupportedReturnType extends FeatureFlags {

		java.time.Instant when();

	}

	@SuppressWarnings("rawtypes")
	interface RawDetails extends FeatureFlags {

		FlagEvaluationDetails raw();

	}

	interface MissingEnumDefault extends FeatureFlags {

		Layout layout();

	}

	interface UnknownEnumDefault extends FeatureFlags {

		@FeatureFlag(defaultString = "CAROUSEL")
		Layout layout();

	}

	interface MismatchedDefault extends FeatureFlags {

		@FeatureFlag(defaultLong = 5)
		int maxItems();

	}

	interface TwoDefaults extends FeatureFlags {

		@FeatureFlag(defaultInt = 5, defaultString = "five")
		int maxItems();

	}

	interface ExpressionAndTypedDefault extends FeatureFlags {

		@FeatureFlag(defaultInt = 5, defaultExpression = "five")
		int maxItems();

	}

	interface ObjectDefault extends FeatureFlags {

		@FeatureFlag(defaultString = "{}")
		Value promotion();

	}

	interface ObjectExpressionDefault extends FeatureFlags {

		@FeatureFlag(defaultExpression = "{}")
		Value promotion();

	}

	interface BodyAndDefault extends FeatureFlags {

		@FeatureFlag(defaultString = "Hi")
		default String banner() {
			return "Hello";
		}

	}

	interface ZeroFlags extends FeatureFlags {

		boolean enabled();

		@FeatureFlag(defaultBoolean = true)
		boolean enabledByDefault();

		String banner();

		int maxItems();

		long bigNumber();

		double ratio();

		Value promotion();

		Structure promotionStructure();

		Map<String, Object> promotionMap();

		List<String> regions();

		FlagEvaluationDetails<Integer> maxItemsDetails();

	}

	interface MaxItemsExpression extends FeatureFlags {

		@FeatureFlag(defaultExpression = "max")
		int maxItems();

	}

	interface ExpressionFlags extends FeatureFlags {

		@FeatureFlag(defaultExpression = "max")
		int maxItems();

		@FeatureFlag(defaultExpression = "layout")
		Layout layout();

	}

}
