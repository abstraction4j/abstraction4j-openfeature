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

import dev.openfeature.sdk.OpenFeatureAPI;
import dev.openfeature.sdk.providers.memory.InMemoryProvider;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.abstraction4j.openfeature.core.FeatureFlags;
import dev.abstraction4j.openfeature.spring.marker.MarkedBase;
import dev.abstraction4j.openfeature.spring.marker.MarkedFlags;
import dev.abstraction4j.openfeature.spring.marker.ShopMarker;
import dev.abstraction4j.openfeature.spring.marker.UnmarkedFlags;

import static org.assertj.core.api.Assertions.assertThat;

class FeatureFlagsSelectionTests {

	private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
		.withUserConfiguration(Providers.class);

	@Test
	void markerInterface_registersOnlyInterfacesThatExtendIt() {
		this.contextRunner.withUserConfiguration(MarkerConfiguration.class).run((context) -> {
			assertThat(context).hasNotFailed();
			assertThat(context).hasSingleBean(MarkedFlags.class)
				.doesNotHaveBean(UnmarkedFlags.class)
				.doesNotHaveBean(MarkedBase.class);
			assertThat(context.getBeansOfType(ShopMarker.class)).containsOnlyKeys("markedFlags");
			assertThat(context.getBean(MarkedFlags.class).darkMode()).isTrue();
		});
	}

	@Test
	void defaultMarkerInterface_isFeatureFlags() {
		this.contextRunner.withUserConfiguration(DefaultMarkerConfiguration.class).run((context) -> {
			assertThat(context).hasNotFailed();
			assertThat(context).hasSingleBean(UnmarkedFlags.class).doesNotHaveBean(MarkedFlags.class);
		});
	}

	@Test
	void interfaces_registersOnlyThoseWithoutScanning() {
		this.contextRunner.withUserConfiguration(InterfacesConfiguration.class).run((context) -> {
			assertThat(context).hasNotFailed();
			assertThat(context).hasSingleBean(MarkedFlags.class).doesNotHaveBean(UnmarkedFlags.class);
			assertThat(context.getBean(MarkedFlags.class).darkMode()).isTrue();
		});
	}

	@Test
	void interfacesWithPackages_failsStartup() {
		this.contextRunner.withUserConfiguration(InterfacesAndPackages.class)
			.run((context) -> assertThat(context).getFailure()
				.hasStackTraceContaining("declares both interfaces and packages to scan"));
	}

	@Test
	void interfacesWithMarkerInterface_failsStartup() {
		this.contextRunner.withUserConfiguration(InterfacesAndMarker.class)
			.run((context) -> assertThat(context).getFailure()
				.hasStackTraceContaining("declares both interfaces and a markerInterface"));
	}

	@Test
	void markerInterfaceThatIsNotAnInterface_failsStartup() {
		this.contextRunner.withUserConfiguration(ClassMarker.class)
			.run((context) -> assertThat(context).getFailure()
				.hasStackTraceContaining("markerInterface java.lang.Object is not an interface"));
	}

	@Test
	void invalidInterfaces_failStartup() {
		this.contextRunner.withUserConfiguration(ClassListed.class)
			.run((context) -> assertThat(context).getFailure()
				.hasStackTraceContaining("java.lang.Object is not an interface"));
		this.contextRunner.withUserConfiguration(FeatureFlagsListed.class)
			.run((context) -> assertThat(context).getFailure()
				.hasStackTraceContaining("FeatureFlags is a marker interface and has no flags"));
		this.contextRunner.withUserConfiguration(NoBeanListed.class)
			.run((context) -> assertThat(context).getFailure()
				.hasStackTraceContaining("MarkedBase is annotated with @NoFeatureFlagsBean"));
	}

	@Configuration(proxyBeanMethods = false)
	static class Providers {

		@Bean
		OpenFeatureAPI openFeatureAPI() {
			return OpenFeatureAPI.createIsolated();
		}

		@Bean
		InMemoryProvider provider() {
			return new InMemoryProvider(Map.of("dark-mode", TestProviders.constant(true)));
		}

	}

	@Configuration(proxyBeanMethods = false)
	@EnableFeatureFlags(basePackageClasses = ShopMarker.class, markerInterface = ShopMarker.class)
	static class MarkerConfiguration {

	}

	@Configuration(proxyBeanMethods = false)
	@EnableFeatureFlags(basePackageClasses = ShopMarker.class)
	static class DefaultMarkerConfiguration {

	}

	@Configuration(proxyBeanMethods = false)
	@EnableFeatureFlags(interfaces = MarkedFlags.class)
	static class InterfacesConfiguration {

	}

	@Configuration(proxyBeanMethods = false)
	@EnableFeatureFlags(basePackageClasses = ShopMarker.class, interfaces = MarkedFlags.class)
	static class InterfacesAndPackages {

	}

	@Configuration(proxyBeanMethods = false)
	@EnableFeatureFlags(interfaces = MarkedFlags.class, markerInterface = ShopMarker.class)
	static class InterfacesAndMarker {

	}

	@Configuration(proxyBeanMethods = false)
	@EnableFeatureFlags(basePackageClasses = ShopMarker.class, markerInterface = Object.class)
	static class ClassMarker {

	}

	@Configuration(proxyBeanMethods = false)
	@EnableFeatureFlags(interfaces = Object.class)
	static class ClassListed {

	}

	@Configuration(proxyBeanMethods = false)
	@EnableFeatureFlags(interfaces = FeatureFlags.class)
	static class FeatureFlagsListed {

	}

	@Configuration(proxyBeanMethods = false)
	@EnableFeatureFlags(interfaces = MarkedBase.class)
	static class NoBeanListed {

	}

}
