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

package dev.abstraction4j.openfeature.springboot.autoconfigure.library;

import java.util.ArrayList;
import java.util.List;

import dev.openfeature.sdk.providers.memory.InMemoryProvider;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.beans.factory.support.RootBeanDefinition;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.EnvironmentAware;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.ImportBeanDefinitionRegistrar;
import org.springframework.core.env.Environment;
import org.springframework.core.type.AnnotationMetadata;

import dev.abstraction4j.openfeature.spring.KnownDomains;
import dev.abstraction4j.openfeature.spring.ProviderDomain;
import dev.abstraction4j.openfeature.springboot.autoconfigure.OpenFeatureAutoConfiguration;

/**
 * A provider library's auto-configuration: registers a provider for each known domain
 * that has none, labeled with {@link ProviderDomain#DOMAIN_ATTRIBUTE}.
 */
@AutoConfiguration(after = OpenFeatureAutoConfiguration.class)
@Import(ProviderLibraryAutoConfiguration.Registrar.class)
public class ProviderLibraryAutoConfiguration {

	/**
	 * Registers the providers.
	 */
	public static class Registrar implements ImportBeanDefinitionRegistrar, EnvironmentAware {

		/**
		 * The domains the registrar saw, in the order it saw them.
		 */
		public static final List<String> seen = new ArrayList<>();

		private Environment environment;

		@Override
		public void setEnvironment(Environment environment) {
			this.environment = environment;
		}

		@Override
		public void registerBeanDefinitions(AnnotationMetadata metadata, BeanDefinitionRegistry registry) {
			seen.clear();
			for (String domain : KnownDomains.of(registry, this.environment).withoutProvider()) {
				seen.add(domain);
				RootBeanDefinition definition = new RootBeanDefinition(InMemoryProvider.class,
						() -> LibraryApp.banner(domain + " library"));
				definition.setAttribute(ProviderDomain.DOMAIN_ATTRIBUTE, domain);
				registry.registerBeanDefinition(domain + "LibraryProvider", definition);
			}
		}

	}

}
