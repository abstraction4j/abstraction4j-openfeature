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

import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import dev.openfeature.sdk.EvaluationContext;
import dev.openfeature.sdk.MutableContext;
import dev.openfeature.sdk.OpenFeatureAPI;
import dev.openfeature.sdk.providers.memory.Flag;
import dev.openfeature.sdk.providers.memory.InMemoryProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.mock.env.MockEnvironment;

import dev.abstraction4j.openfeature.core.EvaluationContextCustomizer;
import dev.abstraction4j.openfeature.core.FlagDomain;
import dev.abstraction4j.openfeature.core.FlagInvocation;
import dev.abstraction4j.openfeature.core.FlagMethod;
import dev.abstraction4j.openfeature.core.FlagNaming;
import dev.abstraction4j.openfeature.core.FlagNamingStrategy;
import dev.abstraction4j.openfeature.core.FlagNamingStyle;
import dev.abstraction4j.openfeature.spring.expression.ExpressionFlags;
import dev.abstraction4j.openfeature.spring.expression.Limits;
import dev.abstraction4j.openfeature.spring.named.NamedFlags;
import dev.abstraction4j.openfeature.spring.plain.PlainFlags;
import dev.abstraction4j.openfeature.spring.scanned.CheckoutFlagsAccess;
import dev.abstraction4j.openfeature.spring.scanned.RecordingCustomizer;
import dev.abstraction4j.openfeature.spring.scanned.ScannedConfiguration;
import dev.abstraction4j.openfeature.spring.scanned.StoreFlags;
import dev.abstraction4j.openfeature.spring.scanned.nested.ReportFlags;

import static org.assertj.core.api.Assertions.assertThat;

class FeatureFlagsSpringTests {

	private static final AtomicReference<EvaluationContext> captured = new AtomicReference<>();

	private final ApplicationContextRunner contextRunner = new ApplicationContextRunner();

	@BeforeEach
	void setUp() {
		RecordingCustomizer.calls.clear();
		captured.set(null);
	}

	@Test
	void enableFeatureFlags_registersScannedInterfaces() {
		this.contextRunner.withUserConfiguration(ScannedConfiguration.class).run((context) -> {
			assertThat(context).hasNotFailed();
			assertThat(context).hasBean("storeFlags").hasBean("checkoutFlags").hasBean("reportFlags");
			assertThat(context).doesNotHaveBean("baseFlags");
			StoreFlags store = context.getBean(StoreFlags.class);
			assertThat(store.newLayout()).isTrue();
			assertThat(store.bannerText("alice")).isEqualTo("Hello");
			assertThat(store.toString()).contains("StoreFlags");
		});
	}

	@Test
	void interfaceCustomizer_isCreatedWithDependencies() {
		this.contextRunner.withUserConfiguration(ScannedConfiguration.class).run((context) -> {
			assertThat(CheckoutFlagsAccess.maxItems(context, "alice")).isEqualTo(50);
			assertThat(CheckoutFlagsAccess.maxItems(context, "bob")).isEqualTo(5);
		});
	}

	@Test
	void featureFlagsDomains_getClients() {
		this.contextRunner.withUserConfiguration(ScannedConfiguration.class).run((context) -> {
			assertThat(context).hasBean("checkoutOpenFeatureClient").hasBean("reportsOpenFeatureClient");
			assertThat(context.getBean(ReportFlags.class).monthlyReport()).isFalse();
		});
	}

	@Test
	void declaredCustomizers_runBeforeCustomizerBeans() {
		this.contextRunner.withUserConfiguration(ScannedConfiguration.class, CustomizerBeans.class).run((context) -> {
			context.getBean(StoreFlags.class).newLayout();

			assertThat(RecordingCustomizer.calls).containsExactly("declared:new_layout", "first:new_layout",
					"second:new_layout");
		});
	}

	@Test
	void customizerBeanWithFlagDomain_appliesOnlyToItsDomain() {
		this.contextRunner.withUserConfiguration(ScannedConfiguration.class, DomainCustomizerBean.class)
			.run((context) -> {
				context.getBean(StoreFlags.class).newLayout();
				CheckoutFlagsAccess.maxItems(context, "bob");

				assertThat(RecordingCustomizer.calls).contains("checkout:max_items")
					.doesNotContain("checkout:new_layout");
			});
	}

	@Test
	void customizerBeanWithDisableGlobalCustomizer_runsOnlyWhereDeclared() {
		this.contextRunner.withUserConfiguration(ScannedConfiguration.class, DeclaredOnlyCustomizerBean.class)
			.run((context) -> {
				context.getBean(StoreFlags.class).newLayout();

				assertThat(RecordingCustomizer.calls).containsExactly("bean:new_layout");
			});
	}

	@Test
	void namingStrategyBean_appliesWithoutDeclaredNaming() {
		this.contextRunner.withUserConfiguration(PlainConfiguration.class, NamingBean.class).run((context) -> {
			assertThat(context).hasNotFailed();
			assertThat(context.getBean(PlainFlags.class).darkMode()).isTrue();
		});
	}

	@Test
	void declaredNaming_winsOverNamingStrategyBean() {
		this.contextRunner.withUserConfiguration(ScannedConfiguration.class, NamingBean.class)
			.run((context) -> assertThat(context.getBean(StoreFlags.class).newLayout()).isTrue());
	}

	@Test
	void declaredNamingStrategyClass_isResolvedFromBeans() {
		this.contextRunner.withUserConfiguration(StrategyConfiguration.class).run((context) -> {
			assertThat(context).hasNotFailed();
			assertThat(context.getBean(PlainFlags.class).darkMode()).isTrue();
		});
	}

	@Test
	void customizerBeans_areUsedForDeclaredClassesAndPickedByName() {
		this.contextRunner.withUserConfiguration(NamedConfiguration.class, NamedCustomizers.class).run((context) -> {
			assertThat(context).hasNotFailed();
			context.getBean(NamedFlags.class).named();

			assertThat(RecordingCustomizer.calls).containsExactly("primary:named", "secondary:named");
		});
	}

	@Test
	void ambiguousCustomizerBean_failsStartup() {
		this.contextRunner.withUserConfiguration(AmbiguousConfiguration.class)
			.run((context) -> assertThat(context).getFailure().hasStackTraceContaining("Several beans are a"));
	}

	@Test
	void missingNamedCustomizerBean_failsStartup() {
		this.contextRunner.withUserConfiguration(MissingNamedConfiguration.class)
			.run((context) -> assertThat(context).getFailure().hasStackTraceContaining("bean 'secondary'"));
	}

	@Test
	void invalidInterface_failsStartup() {
		this.contextRunner.withUserConfiguration(InvalidConfiguration.class)
			.run((context) -> assertThat(context).getFailure().hasStackTraceContaining("needs a default value"));
	}

	@Test
	void defaultExpressions_resolvePlaceholdersAndSpel() {
		this.contextRunner.withUserConfiguration(ExpressionConfiguration.class)
			.withPropertyValues("flags.max-items=40")
			.run((context) -> {
				assertThat(context).hasNotFailed();
				ExpressionFlags flags = context.getBean(ExpressionFlags.class);
				assertThat(flags.maxItems()).isEqualTo(40);
				assertThat(flags.banner()).isEqualTo("Hello");
				assertThat(flags.layout()).isEqualTo(ExpressionFlags.Layout.GRID);
				assertThat(flags.budget()).isEqualTo(40_000_000_000L);
			});
	}

	@Test
	void unresolvableDefaultExpression_failsStartup() {
		this.contextRunner.withUserConfiguration(ExpressionConfiguration.class)
			.run((context) -> assertThat(context).getFailure()
				.hasStackTraceContaining("can't resolve defaultExpression")
				.hasStackTraceContaining("${flags.max-items}"));
	}

	@Test
	void parametersMapToContext() {
		this.contextRunner.withUserConfiguration(PlainConfiguration.class).run((context) -> {
			context.getBean(PlainFlags.class).withContext("alice", "GOLD");

			assertThat(captured.get().getTargetingKey()).isNull();
			assertThat(captured.get().getValue("tier").asString()).isEqualTo("GOLD");
		});
	}

	@Test
	void twoDeclarationsOfOnePackage_registerEachInterfaceOnce() {
		this.contextRunner.withUserConfiguration(ScannedConfiguration.class, RepeatedScan.class)
			.run((context) -> assertThat(context).hasNotFailed().hasSingleBean(StoreFlags.class));
	}

	@Test
	void beanNameTakenByAnotherBean_fails() {
		this.contextRunner.withUserConfiguration(NameClash.class, ScannedConfiguration.class)
			.run((context) -> assertThat(context).getFailure().hasStackTraceContaining("already in use"));
	}

	@Test
	void moreThanOneNaming_fails() {
		this.contextRunner.withUserConfiguration(TwoNamings.class)
			.run((context) -> assertThat(context).getFailure().hasStackTraceContaining("more than one naming"));
	}

	@Test
	void scanner_registersInterfacesOfPackages() {
		DefaultListableBeanFactory registry = new DefaultListableBeanFactory();

		var names = new FeatureFlagsScanner(registry, new MockEnvironment(), new DefaultResourceLoader())
			.scan(ReportFlags.class.getPackageName());

		assertThat(names).containsExactly("reportFlags");
		assertThat(registry.getType("reportFlags")).isEqualTo(ReportFlags.class);
	}

	static Flag<Boolean> capturing() {
		return Flag.<Boolean>builder()
			.variant("on", true)
			.variant("off", false)
			.defaultVariant("off")
			.contextEvaluator((flag, context) -> {
				captured.set(context);
				return true;
			})
			.build();
	}

	@Configuration(proxyBeanMethods = false)
	@EnableFeatureFlags(basePackageClasses = PlainFlags.class)
	static class PlainConfiguration {

		@Bean
		OpenFeatureAPI openFeatureAPI() {
			return OpenFeatureAPI.createIsolated();
		}

		@Bean
		InMemoryProvider provider() {
			return new InMemoryProvider(Map.of("DARK_MODE", TestProviders.constant(true), "dark-mode", capturing(),
					"named", TestProviders.constant(true), "darkMode", TestProviders.constant(true)));
		}

	}

	@Configuration(proxyBeanMethods = false)
	@EnableFeatureFlags(basePackageClasses = ExpressionFlags.class)
	static class ExpressionConfiguration {

		@Bean
		OpenFeatureAPI openFeatureAPI() {
			return OpenFeatureAPI.createIsolated();
		}

		@Bean
		InMemoryProvider provider() {
			return new InMemoryProvider(Map.of());
		}

		@Bean
		Limits limits() {
			return new Limits();
		}

	}

	@Configuration(proxyBeanMethods = false)
	@EnableFeatureFlags(basePackageClasses = NamedFlags.class)
	static class NamedConfiguration {

		@Bean
		OpenFeatureAPI openFeatureAPI() {
			return OpenFeatureAPI.createIsolated();
		}

	}

	@Configuration(proxyBeanMethods = false)
	static class CustomizerBeans {

		@Bean
		@Order(2)
		Recorder second() {
			return new Recorder("second");
		}

		@Bean
		@Order(1)
		Recorder first() {
			return new Recorder("first");
		}

	}

	@Configuration(proxyBeanMethods = false)
	static class DomainCustomizerBean {

		@Bean
		@FlagDomain("checkout")
		EvaluationContextCustomizer checkoutOnly() {
			return new Recorder("checkout");
		}

	}

	@Configuration(proxyBeanMethods = false)
	static class DeclaredOnlyCustomizerBean {

		// The declared RecordingCustomizer resolves to this bean, which doesn't also run
		// as
		// a customizer bean.
		@Bean
		@DisableGlobalCustomizer
		RecordingCustomizer declaredOnly() {
			return new RecordingCustomizer("bean");
		}

	}

	@Configuration(proxyBeanMethods = false)
	static class NamingBean {

		@Bean
		FlagNamingStrategy flagNamingStrategy() {
			return FlagNamingStyle.SCREAMING_SNAKE_CASE;
		}

	}

	static class Recorder implements EvaluationContextCustomizer {

		private final String name;

		Recorder(String name) {
			this.name = name;
		}

		@Override
		public void customize(FlagInvocation invocation, MutableContext context) {
			RecordingCustomizer.calls.add(this.name + ":" + invocation.flagKey());
		}

	}

	static class CamelNaming implements FlagNamingStrategy {

		@Override
		public String flagKey(FlagMethod method) {
			return method.name();
		}

	}

	@Configuration(proxyBeanMethods = false)
	@EnableFeatureFlags(basePackageClasses = PlainFlags.class, naming = @FlagNaming(strategy = CamelNaming.class))
	static class StrategyConfiguration {

		@Bean
		OpenFeatureAPI openFeatureAPI() {
			return OpenFeatureAPI.createIsolated();
		}

		@Bean
		CamelNaming camelNaming() {
			return new CamelNaming();
		}

		@Bean
		InMemoryProvider provider() {
			return new InMemoryProvider(Map.of("darkMode", TestProviders.constant(true)));
		}

	}

	@Configuration(proxyBeanMethods = false)
	static class NamedCustomizers {

		@Bean
		@Primary
		RecordingCustomizer primary() {
			return new RecordingCustomizer("primary");
		}

		@Bean
		RecordingCustomizer secondary() {
			return new RecordingCustomizer("secondary");
		}

	}

	@Configuration(proxyBeanMethods = false)
	@EnableFeatureFlags(basePackageClasses = PlainFlags.class, customizers = RecordingCustomizer.class)
	static class AmbiguousConfiguration {

		@Bean
		OpenFeatureAPI openFeatureAPI() {
			return OpenFeatureAPI.createIsolated();
		}

		@Bean
		RecordingCustomizer one() {
			return new RecordingCustomizer("one");
		}

		@Bean
		RecordingCustomizer two() {
			return new RecordingCustomizer("two");
		}

	}

	@Configuration(proxyBeanMethods = false)
	@EnableFeatureFlags(basePackageClasses = NamedFlags.class)
	static class MissingNamedConfiguration {

		@Bean
		OpenFeatureAPI openFeatureAPI() {
			return OpenFeatureAPI.createIsolated();
		}

		@Bean
		RecordingCustomizer primary() {
			return new RecordingCustomizer("primary");
		}

	}

	@Configuration(proxyBeanMethods = false)
	@EnableFeatureFlags("dev.abstraction4j.openfeature.spring.invalid")
	static class InvalidConfiguration {

		@Bean
		OpenFeatureAPI openFeatureAPI() {
			return OpenFeatureAPI.createIsolated();
		}

	}

	@Configuration(proxyBeanMethods = false)
	@EnableFeatureFlags(basePackageClasses = ScannedConfiguration.class)
	static class RepeatedScan {

	}

	@Configuration(proxyBeanMethods = false)
	static class NameClash {

		@Bean
		String storeFlags() {
			return "taken";
		}

	}

	@Configuration(proxyBeanMethods = false)
	@EnableFeatureFlags(basePackageClasses = PlainFlags.class,
			naming = { @FlagNaming(FlagNamingStyle.DOT_CASE), @FlagNaming(FlagNamingStyle.SNAKE_CASE) })
	static class TwoNamings {

	}

}
