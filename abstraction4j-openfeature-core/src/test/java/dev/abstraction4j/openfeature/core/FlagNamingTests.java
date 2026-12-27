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
import java.util.Map;

import dev.openfeature.sdk.providers.memory.Flag;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class FlagNamingTests {

	@Test
	void derivedKey_usesKebabCaseByDefault() {
		DefaultNamingFlags flags = factory(Map.of("new-ui-flow", TestFlags.constant(true))).build()
			.create(DefaultNamingFlags.class);

		assertThat(flags.newUIFlow()).isTrue();
	}

	@Test
	void blankFeatureFlagKeys_deriveKeyFromMethodName() {
		BlankKeyFlags flags = factory(Map.of("empty-key", TestFlags.constant(true), "blank-key",
				TestFlags.constant(true), "no-key", TestFlags.constant(true)))
			.build()
			.create(BlankKeyFlags.class);

		assertThat(flags.emptyKey()).isTrue();
		assertThat(flags.blankKey()).isTrue();
		assertThat(flags.noKey()).isTrue();
	}

	@Test
	void explicitKey_winsAndGetsNoPrefix() {
		InterfaceNamingFlags flags = factory(Map.of("Explicit.Key", TestFlags.constant(true))).build()
			.create(InterfaceNamingFlags.class);

		assertThat(flags.explicit()).isTrue();
	}

	@Test
	void namingPrecedence_methodThenInterfaceThenApplication() {
		InterfaceNamingFlags flags = factory(
				Map.of("pricing_discount_rate", TestFlags.constant(true), "methodLevel", TestFlags.constant(true)))
			.naming(FlagNamingStyle.DOT_CASE)
			.build()
			.create(InterfaceNamingFlags.class);

		assertThat(flags.discountRate()).isTrue();
		assertThat(flags.methodLevel()).isTrue();
	}

	@Test
	void applicationNaming_appliesWithoutAnnotations() {
		DefaultNamingFlags flags = factory(Map.of("NEW_UI_FLOW", TestFlags.constant(true)))
			.naming(FlagNamingStyle.SCREAMING_SNAKE_CASE)
			.build()
			.create(DefaultNamingFlags.class);

		assertThat(flags.newUIFlow()).isTrue();
	}

	@Test
	void applicationNaming_withPrefix() {
		DefaultNamingFlags flags = factory(Map.of("shop.new-ui-flow", TestFlags.constant(true)))
			.naming(FlagNamingStyle.KEBAB_CASE.withPrefix("shop."))
			.build()
			.create(DefaultNamingFlags.class);

		assertThat(flags.newUIFlow()).isTrue();
		assertThat(FlagNamingStyle.KEBAB_CASE.withPrefix("")).isSameAs(FlagNamingStyle.KEBAB_CASE);
	}

	@Test
	void interfaceNaming_isInheritedAndWorksAsMetaAnnotation() {
		TeamFlags flags = factory(Map.of("team_banner_text", TestFlags.constant(true), "pricing_inherited_flag",
				TestFlags.constant(true)))
			.build()
			.create(TeamFlags.class);
		InheritedNamingFlags inherited = factory(Map.of("pricing_inherited_flag", TestFlags.constant(true))).build()
			.create(InheritedNamingFlags.class);

		assertThat(flags.bannerText()).isTrue();
		assertThat(inherited.inheritedFlag()).isTrue();
	}

	@Test
	void customStrategy_isCreatedOrResolvedFromInstances() {
		StrategyFlags created = factory(Map.of("custom:bannerText", TestFlags.constant(true))).build()
			.create(StrategyFlags.class);
		StrategyFlags registered = factory(Map.of("registered:bannerText", TestFlags.constant(true)))
			.instance(new CustomNaming("registered:"))
			.build()
			.create(StrategyFlags.class);

		assertThat(created.bannerText()).isTrue();
		assertThat(registered.bannerText()).isTrue();
	}

	@Test
	void customStrategy_seesMethodAndInterface() {
		FlagNamingStrategy strategy = (method) -> method.featureFlagsInterface().getSimpleName() + "/"
				+ method.declaringInterface().getSimpleName() + "/" + method.name();
		ChildNamingFlags flags = factory(
				Map.of("ChildNamingFlags/DefaultNamingFlags/newUIFlow", TestFlags.constant(true)))
			.naming(strategy)
			.build()
			.create(ChildNamingFlags.class);

		assertThat(flags.newUIFlow()).isTrue();
	}

	@Test
	void strategyReturningNoKey_failsProxyCreation() {
		FeatureFlagsFactory nullNaming = factory(Map.of()).naming((method) -> null).build();
		FeatureFlagsFactory blankNaming = factory(Map.of()).naming((method) -> " ").build();

		assertThatIllegalArgumentException().isThrownBy(() -> nullNaming.create(DefaultNamingFlags.class))
			.withMessageContaining("returned no key");
		assertThatIllegalArgumentException().isThrownBy(() -> blankNaming.create(DefaultNamingFlags.class))
			.withMessageContaining("returned no key");
		FlagNamingStrategy nothing = (method) -> null;
		assertThat(nothing.withPrefix("p.")
			.flagKey(new FlagMethod(DefaultNamingFlags.class, DefaultNamingFlags.class.getMethods()[0]))).isNull();
	}

	@Test
	void sharedKey_withDifferentFlagTypes_fails() {
		FeatureFlagsFactory factory = factory(Map.of()).build();

		assertThatIllegalArgumentException().isThrownBy(() -> factory.create(ConflictingKeys.class))
			.withMessageContaining("evaluates flag 'shared'");
	}

	@Test
	void conflictingInheritedNaming_fails() {
		FeatureFlagsFactory factory = factory(Map.of()).build();

		assertThatIllegalArgumentException().isThrownBy(() -> factory.create(ConflictingNaming.class))
			.withMessageContaining("inherits conflicting @FlagNaming declarations");
	}

	private static FeatureFlagsFactory.Builder factory(Map<String, Flag<?>> flags) {
		return FeatureFlagsFactory.builder().api(TestFlags.api(flags));
	}

	interface DefaultNamingFlags extends FeatureFlags {

		boolean newUIFlow();

	}

	interface ChildNamingFlags extends DefaultNamingFlags {

	}

	interface BlankKeyFlags extends FeatureFlags {

		@FeatureFlag("")
		boolean emptyKey();

		@FeatureFlag(" ")
		boolean blankKey();

		@FeatureFlag
		boolean noKey();

	}

	@FlagNaming(value = FlagNamingStyle.SNAKE_CASE, prefix = "pricing_")
	interface InterfaceNamingFlags extends FeatureFlags {

		boolean discountRate();

		@FlagNaming(FlagNamingStyle.METHOD_NAME)
		boolean methodLevel();

		@FeatureFlag("Explicit.Key")
		boolean explicit();

	}

	interface InheritedNamingFlags extends InterfaceNamingFlags {

		boolean inheritedFlag();

		@FlagNaming(FlagNamingStyle.METHOD_NAME)
		boolean plain();

	}

	@Retention(RetentionPolicy.RUNTIME)
	@Target(ElementType.TYPE)
	@FlagNaming(value = FlagNamingStyle.SNAKE_CASE, prefix = "team_")
	@interface TeamNaming {

	}

	@TeamNaming
	interface TeamFlags extends FeatureFlags {

		boolean bannerText();

	}

	@FlagNaming(strategy = CustomNaming.class)
	interface StrategyFlags extends FeatureFlags {

		boolean bannerText();

	}

	static class CustomNaming implements FlagNamingStrategy {

		private final String prefix;

		CustomNaming() {
			this("custom:");
		}

		CustomNaming(String prefix) {
			this.prefix = prefix;
		}

		@Override
		public String flagKey(FlagMethod method) {
			return this.prefix + method.name();
		}

	}

	interface ConflictingKeys extends FeatureFlags {

		@FeatureFlag("shared")
		boolean asBoolean();

		@FeatureFlag(value = "shared", defaultString = "x")
		String asString();

	}

	@FlagNaming(FlagNamingStyle.DOT_CASE)
	interface DotNaming extends FeatureFlags {

	}

	interface ConflictingNaming extends DotNaming, InterfaceNamingFlags {

	}

}
