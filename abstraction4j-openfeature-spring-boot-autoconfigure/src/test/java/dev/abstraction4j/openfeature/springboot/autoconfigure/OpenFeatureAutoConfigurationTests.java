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

package dev.abstraction4j.openfeature.springboot.autoconfigure;

import dev.openfeature.sdk.Client;
import dev.openfeature.sdk.OpenFeatureAPI;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.abstraction4j.openfeature.core.FlagNamingStrategy;
import dev.abstraction4j.openfeature.core.FlagNamingStyle;
import dev.abstraction4j.openfeature.spring.EnableFeatureFlags;
import dev.abstraction4j.openfeature.spring.OpenFeatureClients;
import dev.abstraction4j.openfeature.springboot.autoconfigure.app.AppConfiguration;
import dev.abstraction4j.openfeature.springboot.autoconfigure.app.AppFlags;
import dev.abstraction4j.openfeature.springboot.autoconfigure.other.OtherFlags;

import static org.assertj.core.api.Assertions.assertThat;

class OpenFeatureAutoConfigurationTests {

	private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
		.withConfiguration(AutoConfigurations.of(OpenFeatureAutoConfiguration.class))
		.withUserConfiguration(AppConfiguration.class);

	@Test
	void autoConfiguration_registersOpenFeatureAndScannedFlags() {
		this.contextRunner.run((context) -> {
			assertThat(context).hasNotFailed()
				.hasSingleBean(OpenFeatureClients.class)
				.hasBean("openFeatureClient")
				.hasSingleBean(AppFlags.class)
				.doesNotHaveBean(OtherFlags.class);
			assertThat(context.getBean(OpenFeatureAPI.class).getProvider()).isSameAs(context.getBean("provider"));
			assertThat(context.getBean(Client.class).getBooleanValue("dark-mode", false)).isTrue();
			assertThat(context.getBean(AppFlags.class).darkMode()).isTrue();
		});
	}

	@Test
	void namingProperties_setApplicationNaming() {
		this.contextRunner.withPropertyValues("abstraction4j.openfeature.feature-flags.naming=screaming-snake-case")
			.run((context) -> assertThat(context.getBean(AppFlags.class).darkMode()).isFalse());
		this.contextRunner.withPropertyValues("abstraction4j.openfeature.feature-flags.naming-prefix=ui.")
			.run((context) -> assertThat(context.getBean(AppFlags.class).darkMode()).isTrue());
	}

	@Test
	void namingStrategyBean_replacesProperties() {
		this.contextRunner.withUserConfiguration(NamingConfiguration.class)
			.withPropertyValues("abstraction4j.openfeature.feature-flags.naming=dot-case")
			.run((context) -> {
				assertThat(context).getBean(FlagNamingStrategy.class).isSameAs(FlagNamingStyle.SCREAMING_SNAKE_CASE);
				assertThat(context.getBean(AppFlags.class).darkMode()).isFalse();
			});
	}

	@Test
	void scanFalse_registersNoFlagBeans() {
		this.contextRunner.withPropertyValues("abstraction4j.openfeature.feature-flags.scan=false")
			.run((context) -> assertThat(context).hasNotFailed()
				.doesNotHaveBean(AppFlags.class)
				.hasBean("openFeatureClient"));
	}

	@Test
	void enabledFalse_turnsEverythingOff() {
		this.contextRunner.withPropertyValues("abstraction4j.openfeature.enabled=false")
			.run((context) -> assertThat(context).hasNotFailed()
				.doesNotHaveBean(AppFlags.class)
				.doesNotHaveBean(OpenFeatureClients.class)
				.doesNotHaveBean(FlagNamingStrategy.class));
	}

	@Test
	void enableFeatureFlags_replacesAutoConfiguredScanning() {
		this.contextRunner.withUserConfiguration(ExplicitScanConfiguration.class).run((context) -> {
			assertThat(context).hasNotFailed().hasSingleBean(OtherFlags.class).doesNotHaveBean(AppFlags.class);
			assertThat(context.getBean(OtherFlags.class).monthlyReport()).isTrue();
		});
	}

	@Test
	void withoutAutoConfigurationPackages_scansNothing() {
		new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(OpenFeatureAutoConfiguration.class))
			.run((context) -> assertThat(context).hasNotFailed().doesNotHaveBean(AppFlags.class));
	}

	@Configuration(proxyBeanMethods = false)
	static class NamingConfiguration {

		@Bean
		FlagNamingStrategy flagNamingStrategy() {
			return FlagNamingStyle.SCREAMING_SNAKE_CASE;
		}

	}

	@Configuration(proxyBeanMethods = false)
	@EnableFeatureFlags(basePackageClasses = OtherFlags.class)
	static class ExplicitScanConfiguration {

	}

}
