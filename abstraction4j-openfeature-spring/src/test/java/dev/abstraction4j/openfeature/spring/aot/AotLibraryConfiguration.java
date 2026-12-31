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

package dev.abstraction4j.openfeature.spring.aot;

import java.util.Map;

import dev.openfeature.sdk.OpenFeatureAPI;
import dev.openfeature.sdk.providers.memory.Flag;
import dev.openfeature.sdk.providers.memory.InMemoryProvider;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.beans.factory.support.RootBeanDefinition;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.ImportBeanDefinitionRegistrar;
import org.springframework.core.type.AnnotationMetadata;

import dev.abstraction4j.openfeature.spring.EnableOpenFeature;
import dev.abstraction4j.openfeature.spring.ProviderDomain;

/**
 * A library's provider, registered in code and labeled with the {@link ProviderDomain}
 * attributes instead of the annotation.
 */
@Configuration(proxyBeanMethods = false)
@EnableOpenFeature
@Import(AotLibraryConfiguration.Registrar.class)
public class AotLibraryConfiguration {

	@Bean
	OpenFeatureAPI openFeatureAPI() {
		return OpenFeatureAPI.createIsolated();
	}

	static class Registrar implements ImportBeanDefinitionRegistrar {

		@Override
		public void registerBeanDefinitions(AnnotationMetadata metadata, BeanDefinitionRegistry registry) {
			RootBeanDefinition definition = new RootBeanDefinition(LibraryProvider.class);
			definition.getConstructorArgumentValues().addIndexedArgumentValue(0, "billing");
			definition.setAttribute(ProviderDomain.DOMAIN_ATTRIBUTE, "billing");
			definition.setAttribute(ProviderDomain.DEFAULT_ATTRIBUTE, true);
			registry.registerBeanDefinition("libraryProvider", definition);
		}

	}

	public static class LibraryProvider extends InMemoryProvider {

		public LibraryProvider(String banner) {
			super(Map.of("banner", Flag.builder().variant("only", banner).defaultVariant("only").build()));
		}

	}

}
