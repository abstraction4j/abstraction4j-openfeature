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

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;

import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.beans.factory.support.RootBeanDefinition;
import org.springframework.context.EnvironmentAware;
import org.springframework.context.ResourceLoaderAware;
import org.springframework.context.annotation.ImportBeanDefinitionRegistrar;
import org.springframework.core.annotation.AnnotationAttributes;
import org.springframework.core.env.Environment;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.core.io.ResourceLoader;
import org.springframework.core.type.AnnotationMetadata;
import org.springframework.util.Assert;
import org.springframework.util.ClassUtils;

import dev.abstraction4j.openfeature.core.FeatureFlags;
import dev.abstraction4j.openfeature.core.FlagNamingStrategy;
import dev.abstraction4j.openfeature.core.FlagNamingStyle;

/**
 * Registers the feature flag beans of an {@link EnableFeatureFlags} declaration, and a
 * {@link FeatureFlagsDefaults} bean for its naming and customizers.
 *
 * @author Joe Chambers
 */
class FeatureFlagsImportRegistrar implements ImportBeanDefinitionRegistrar, EnvironmentAware, ResourceLoaderAware {

	private Environment environment = new StandardEnvironment();

	private ResourceLoader resourceLoader = new DefaultResourceLoader();

	@Override
	public void setEnvironment(Environment environment) {
		this.environment = environment;
	}

	@Override
	public void setResourceLoader(ResourceLoader resourceLoader) {
		this.resourceLoader = resourceLoader;
	}

	@Override
	public void registerBeanDefinitions(AnnotationMetadata metadata, BeanDefinitionRegistry registry) {
		AnnotationAttributes attributes = AnnotationAttributes
			.fromMap(metadata.getAnnotationAttributes(EnableFeatureFlags.class.getName()));
		if (attributes == null) {
			return;
		}
		Set<String> packages = new LinkedHashSet<>(Arrays.asList(attributes.getStringArray("basePackages")));
		for (Class<?> type : attributes.getClassArray("basePackageClasses")) {
			packages.add(ClassUtils.getPackageName(type));
		}
		Class<?>[] interfaces = attributes.getClassArray("interfaces");
		Class<?> markerInterface = attributes.getClass("markerInterface");
		if (interfaces.length > 0) {
			Assert.isTrue(packages.isEmpty(), () -> "@EnableFeatureFlags on " + metadata.getClassName()
					+ " declares both interfaces and packages to scan; declare one or the other");
			Assert.isTrue(markerInterface == FeatureFlags.class,
					() -> "@EnableFeatureFlags on " + metadata.getClassName()
							+ " declares both interfaces and a markerInterface, which only applies" + " to scanning");
		}
		String defaultsBeanName = registerDefaults(metadata, attributes, registry);
		FeatureFlagsScanner scanner = new FeatureFlagsScanner(registry, this.environment, this.resourceLoader)
			.defaults(defaultsBeanName);
		if (interfaces.length > 0) {
			scanner.registerInterfaces(interfaces);
			return;
		}
		if (packages.isEmpty()) {
			packages.add(ClassUtils.getPackageName(metadata.getClassName()));
		}
		scanner.markerInterface(markerInterface).scan(packages.toArray(String[]::new));
	}

	private static String registerDefaults(AnnotationMetadata metadata, AnnotationAttributes attributes,
			BeanDefinitionRegistry registry) {
		AnnotationAttributes[] naming = attributes.getAnnotationArray("naming");
		Class<?>[] customizers = attributes.getClassArray("customizers");
		if (naming.length > 1) {
			throw new IllegalArgumentException(
					"@EnableFeatureFlags on " + metadata.getClassName() + " declares more than one naming");
		}
		if (naming.length == 0 && customizers.length == 0) {
			return "";
		}
		FlagNamingStyle style = null;
		String strategy = "";
		String prefix = "";
		if (naming.length == 1) {
			style = naming[0].getEnum("value");
			Class<?> declaredStrategy = naming[0].getClass("strategy");
			strategy = (declaredStrategy != FlagNamingStrategy.class) ? declaredStrategy.getName() : "";
			prefix = naming[0].getString("prefix");
		}
		RootBeanDefinition definition = new RootBeanDefinition(FeatureFlagsDefaults.class);
		definition.getConstructorArgumentValues().addIndexedArgumentValue(0, style, FlagNamingStyle.class.getName());
		definition.getConstructorArgumentValues().addIndexedArgumentValue(1, strategy);
		definition.getConstructorArgumentValues().addIndexedArgumentValue(2, prefix);
		definition.getConstructorArgumentValues()
			.addIndexedArgumentValue(3, Arrays.stream(customizers).map(Class::getName).toArray(String[]::new));
		definition.setRole(BeanDefinition.ROLE_INFRASTRUCTURE);
		String beanName = FeatureFlagsDefaults.class.getName() + "#" + metadata.getClassName();
		registry.registerBeanDefinition(beanName, definition);
		return beanName;
	}

}
