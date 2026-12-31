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

import dev.openfeature.sdk.Client;
import dev.openfeature.sdk.OpenFeatureAPI;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.aop.framework.AopProxyUtils;
import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.TypeReference;
import org.springframework.aot.hint.predicate.RuntimeHintsPredicates;
import org.springframework.aot.test.generate.TestGenerationContext;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.aot.ApplicationContextAotGenerator;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.core.test.tools.CompileWithForkedClassLoader;
import org.springframework.core.test.tools.TestCompiler;
import org.springframework.javapoet.ClassName;

import dev.abstraction4j.openfeature.spring.aot.AotConfiguration;
import dev.abstraction4j.openfeature.spring.aot.AotDeclaredCustomizer;
import dev.abstraction4j.openfeature.spring.aot.AotLibraryConfiguration;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Spring AOT tests: the context is processed ahead of time, the generated code is
 * compiled, and the feature flag beans, clients and providers must work in the resulting
 * context.
 */
@CompileWithForkedClassLoader
class FeatureFlagsAotTests {

	private @Nullable ClassName initializerClassName;

	@Test
	void aotProcessing_registersHintsForFeatureFlagBeans() {
		RuntimeHints hints = processAheadOfTime().getRuntimeHints();
		Class<?> flags = AotConfiguration.flagsType();

		assertThat(RuntimeHintsPredicates.proxies().forInterfaces(AopProxyUtils.completeJdkProxyInterfaces(flags)))
			.accepts(hints);
		assertThat(RuntimeHintsPredicates.reflection().onType(flags)).accepts(hints);
		assertThat(RuntimeHintsPredicates.reflection().onType(TypeReference.of(flags.getName() + "$Layout")))
			.accepts(hints);
		assertThat(RuntimeHintsPredicates.reflection().onType(TypeReference.of(flags.getName() + "$Shopper")))
			.accepts(hints);
		assertThat(RuntimeHintsPredicates.reflection().onType(TypeReference.of(flags.getName() + "$Tier")))
			.accepts(hints);
		assertThat(
				RuntimeHintsPredicates.reflection().onType(TypeReference.of(flags.getPackageName() + ".AotCustomizer")))
			.accepts(hints);
		assertThat(RuntimeHintsPredicates.reflection().onType(TypeReference.of(flags.getPackageName() + ".AotNaming")))
			.accepts(hints);
		assertThat(RuntimeHintsPredicates.reflection().onType(AotDeclaredCustomizer.class)).accepts(hints);
		assertThat(RuntimeHintsPredicates.reflection()
			.onType(AotDeclaredCustomizer.class)
			.withMemberCategory(FeatureFlagsHints.ACCESS_DECLARED_FIELDS)).accepts(hints);
	}

	@Test
	@SuppressWarnings("unchecked")
	void aotGeneratedContext_evaluatesFlags() {
		TestGenerationContext generationContext = processAheadOfTime();

		TestCompiler.forSystem().with(generationContext).compile((compiled) -> {
			GenericApplicationContext context = new GenericApplicationContext();
			ApplicationContextInitializer<GenericApplicationContext> initializer = compiled
				.getInstance(ApplicationContextInitializer.class, String.valueOf(this.initializerClassName));
			initializer.initialize(context);
			context.refresh();

			assertThat(context.getBeanNamesForType(OpenFeatureRegistrarPostProcessor.class)).isEmpty();
			assertThat(context.containsBean("aotFlags")).isTrue();
			assertThat(context.getBean("checkoutOpenFeatureClient", Client.class).getMetadata().getDomain())
				.isEqualTo("checkout");
			assertThat(AotConfiguration.layout(context)).isEqualTo("GRID");
			context.close();
		});
	}

	@Test
	@SuppressWarnings("unchecked")
	void aotGeneratedContext_keepsProviderDomainAttributes() {
		TestGenerationContext generationContext = processAheadOfTime(AotLibraryConfiguration.class);

		TestCompiler.forSystem().with(generationContext).compile((compiled) -> {
			GenericApplicationContext context = new GenericApplicationContext();
			ApplicationContextInitializer<GenericApplicationContext> initializer = compiled
				.getInstance(ApplicationContextInitializer.class, String.valueOf(this.initializerClassName));
			initializer.initialize(context);
			context.refresh();

			OpenFeatureAPI api = context.getBean(OpenFeatureAPI.class);
			Object provider = context.getBean("libraryProvider");
			assertThat(api.getProvider("billing")).isSameAs(provider);
			assertThat(api.getProvider()).isSameAs(provider);
			assertThat(context.getBean("billingOpenFeatureClient", Client.class).getStringValue("banner", "none"))
				.isEqualTo("billing");
			context.close();
		});
	}

	private TestGenerationContext processAheadOfTime() {
		return processAheadOfTime(AotConfiguration.class);
	}

	private TestGenerationContext processAheadOfTime(Class<?> configuration) {
		AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
		context.register(configuration);
		TestGenerationContext generationContext = new TestGenerationContext();
		this.initializerClassName = new ApplicationContextAotGenerator().processAheadOfTime(context, generationContext);
		generationContext.writeGeneratedContent();
		return generationContext;
	}

}
