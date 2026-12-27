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

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import dev.openfeature.sdk.EvaluationContext;
import dev.openfeature.sdk.ImmutableContext;
import dev.openfeature.sdk.MutableStructure;
import dev.openfeature.sdk.Value;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class ContextBuilderTests {

	private final AtomicReference<EvaluationContext> captured = new AtomicReference<>();

	private final FeatureFlagsFactory factory = FeatureFlagsFactory.builder()
		.api(TestFlags.api(Map.of("flag", TestFlags.capturing(this.captured))))
		.build();

	@Test
	void targetingKeyAndAttributes_comeFromParameters() {
		this.factory.create(ParameterFlags.class).flag("alice", Tier.GOLD, 120.5, 3);

		EvaluationContext context = this.captured.get();
		assertThat(context.getTargetingKey()).isEqualTo("alice");
		assertThat(context.getValue("tier").asString()).isEqualTo("GOLD");
		assertThat(context.getValue("cartTotal").asDouble()).isEqualTo(120.5);
		assertThat(context.getValue("items").asInteger()).isEqualTo(3);
	}

	@Test
	void nullArguments_addNothing() {
		this.factory.create(ParameterFlags.class).flag(null, null, null, null);

		EvaluationContext context = this.captured.get();
		assertThat(context.getTargetingKey()).isNull();
		assertThat(context.keySet()).doesNotContain("tier", "cartTotal", "items");
	}

	@Test
	void attributeValues_areConverted() {
		Instant now = Instant.now();
		this.factory.create(ValueFlags.class)
			.flag(true, "text", 7L, (short) 2, (byte) 1, 1.5f, now, Map.of("a", 1), List.of("x", "y"),
					new Address("US", "NY"), new StringBuilder("sb"), new Value(9),
					new MutableStructure().add("k", "v"));

		EvaluationContext context = this.captured.get();
		assertThat(context.getValue("bool").asBoolean()).isTrue();
		assertThat(context.getValue("text").asString()).isEqualTo("text");
		assertThat(context.getValue("longValue").asInteger()).isEqualTo(7);
		assertThat(context.getValue("shortValue").asInteger()).isEqualTo(2);
		assertThat(context.getValue("byteValue").asInteger()).isEqualTo(1);
		assertThat(context.getValue("floatValue").asDouble()).isEqualTo(1.5);
		assertThat(context.getValue("instant").asInstant()).isEqualTo(now);
		assertThat(context.getValue("map").asStructure().getValue("a").asInteger()).isEqualTo(1);
		assertThat(context.getValue("list").asList()).extracting(Value::asString).containsExactly("x", "y");
		assertThat(context.getValue("address").asStructure().getValue("country").asString()).isEqualTo("US");
		assertThat(context.getValue("other").asString()).isEqualTo("sb");
		assertThat(context.getValue("value").asInteger()).isEqualTo(9);
		assertThat(context.getValue("structure").asStructure().getValue("k").asString()).isEqualTo("v");
	}

	@Test
	void longThatDoesNotFit_fails() {
		ValueFlags flags = this.factory.create(ValueFlags.class);

		assertThatIllegalArgumentException()
			.isThrownBy(() -> flags.flag(null, null, Long.MAX_VALUE, null, null, null, null, null, null, null, null,
					null, null))
			.withMessageContaining("doesn't fit in an integer");
	}

	@Test
	void contextObject_addsRecordComponents() {
		this.factory.create(ObjectFlags.class)
			.flag(new Customer("carol", Tier.PLATINUM, new Address("US", null), null));

		EvaluationContext context = this.captured.get();
		assertThat(context.getTargetingKey()).isEqualTo("carol");
		assertThat(context.getValue("tier").asString()).isEqualTo("PLATINUM");
		assertThat(context.getValue("address").asStructure().getValue("country").asString()).isEqualTo("US");
		assertThat(context.getValue("address").asStructure().keySet()).containsExactly("country");
		assertThat(context.keySet()).doesNotContain("segment", "id");
	}

	@Test
	void contextObject_addsBeanPropertiesWithPrefix() {
		Account account = new Account();
		this.factory.create(AccountFlags.class).flag(account);

		EvaluationContext context = this.captured.get();
		assertThat(context.getTargetingKey()).isEqualTo("acct-1");
		assertThat(context.getValue("account.plan").asString()).isEqualTo("pro");
		assertThat(context.getValue("account.active").asBoolean()).isTrue();
		assertThat(context.getValue("account.URL").asString()).isEqualTo("https://example.com");
		assertThat(context.getValue("account.seats").asInteger()).isEqualTo(5);
		assertThat(context.keySet()).doesNotContain("account.class", "account.id");
	}

	@Test
	void contextObject_nullArgumentAddsNothing() {
		this.factory.create(ObjectFlags.class).flag(null);

		assertThat(this.captured.get().getTargetingKey()).isNull();
	}

	@Test
	void evaluationContextParameter_isMergedAndAnnotatedParametersWin() {
		this.factory.create(MergeFlags.class)
			.flag(new ImmutableContext("from-context", Map.of("tier", new Value("STANDARD"), "extra", new Value(1))),
					"bob", Tier.GOLD);

		EvaluationContext context = this.captured.get();
		assertThat(context.getTargetingKey()).isEqualTo("bob");
		assertThat(context.getValue("tier").asString()).isEqualTo("GOLD");
		assertThat(context.getValue("extra").asInteger()).isEqualTo(1);
	}

	@Test
	void evaluationContextParameter_suppliesTargetingKey() {
		this.factory.create(MergeFlags.class).flag(new ImmutableContext("from-context"), null, null);

		assertThat(this.captured.get().getTargetingKey()).isEqualTo("from-context");
	}

	@Test
	void invalidParameters_failProxyCreation() {
		assertThatIllegalArgumentException().isThrownBy(() -> this.factory.create(TwoTargetingKeys.class))
			.withMessageContaining("more than one @TargetingKey");
		assertThatIllegalArgumentException().isThrownBy(() -> this.factory.create(DuplicateNames.class))
			.withMessageContaining("more than one context attribute is named 'tier'");
		assertThatIllegalArgumentException().isThrownBy(() -> this.factory.create(TwoAnnotations.class))
			.withMessageContaining("has more than one of");
		assertThatIllegalArgumentException().isThrownBy(() -> this.factory.create(NoProperties.class))
			.withMessageContaining("has no record components or JavaBean properties");
	}

	public enum Tier {

		STANDARD, GOLD, PLATINUM

	}

	public record Address(String country, String city) {

	}

	public record Customer(@TargetingKey String id, Tier tier, Address address, String segment) {

	}

	public static class Account {

		@TargetingKey
		public String getId() {
			return "acct-1";
		}

		public String getPlan() {
			return "pro";
		}

		public boolean isActive() {
			return true;
		}

		public String getURL() {
			return "https://example.com";
		}

		@ContextAttribute("seats")
		public int getSeatCount() {
			return 5;
		}

		public String getNothing() {
			return null;
		}

		public static String getStatic() {
			return "static";
		}

		public String getWithArgument(String argument) {
			return argument;
		}

		public String isNotBoolean() {
			return "no";
		}

		public void getVoid() {
		}

	}

	public interface ParameterFlags extends FeatureFlags {

		boolean flag(@TargetingKey String customerId, @ContextAttribute Tier tier,
				@ContextAttribute("cartTotal") Double total, Integer items);

	}

	public interface ValueFlags extends FeatureFlags {

		boolean flag(Boolean bool, String text, Long longValue, Short shortValue, Byte byteValue, Float floatValue,
				Instant instant, Map<String, Object> map, List<String> list, Address address, StringBuilder other,
				Value value, MutableStructure structure);

	}

	public interface ObjectFlags extends FeatureFlags {

		boolean flag(@ContextObject Customer customer);

	}

	public interface AccountFlags extends FeatureFlags {

		boolean flag(@ContextObject(prefix = "account.") Account account);

	}

	public interface MergeFlags extends FeatureFlags {

		boolean flag(EvaluationContext context, @TargetingKey String customerId, Tier tier);

	}

	public interface TwoTargetingKeys extends FeatureFlags {

		boolean flag(@TargetingKey String customerId, @ContextObject Customer customer);

	}

	public interface DuplicateNames extends FeatureFlags {

		boolean flag(@ContextAttribute("tier") String first, Tier tier);

	}

	public interface TwoAnnotations extends FeatureFlags {

		boolean flag(@TargetingKey @ContextAttribute String customerId);

	}

	public interface NoProperties extends FeatureFlags {

		boolean flag(@ContextObject Object nothing);

	}

}
