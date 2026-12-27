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

import java.util.LinkedHashSet;
import java.util.Set;

import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.FactoryBean;
import org.springframework.beans.factory.annotation.AnnotatedBeanDefinition;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.beans.factory.support.RootBeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.ResolvableType;
import org.springframework.core.env.Environment;
import org.springframework.core.io.ResourceLoader;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.core.type.filter.AssignableTypeFilter;
import org.springframework.util.Assert;
import org.springframework.util.ClassUtils;
import org.springframework.util.StringUtils;

import dev.abstraction4j.openfeature.core.FeatureFlags;
import dev.abstraction4j.openfeature.core.NoFeatureFlagsBean;

/**
 * Scans packages for interfaces that extend a marker interface, {@link FeatureFlags} by
 * default, and registers a {@link FeatureFlagsFactoryBean} for each. Used by
 * {@link EnableFeatureFlags} and by the Spring Boot auto-configuration; applications use
 * those instead.
 *
 * @author Joe Chambers
 * @since 0.1.0
 */
public final class FeatureFlagsScanner {

	/**
	 * Bean definition attribute holding the interface a feature flag bean implements.
	 */
	static final String FEATURE_FLAGS_INTERFACE_ATTRIBUTE = FeatureFlagsScanner.class.getName()
			+ ".featureFlagsInterface";

	private final BeanDefinitionRegistry registry;

	private final Environment environment;

	private final ResourceLoader resourceLoader;

	private final @Nullable ClassLoader classLoader;

	private String defaultsBeanName = "";

	private Class<?> markerInterface = FeatureFlags.class;

	/**
	 * Create a new scanner.
	 * @param registry the registry to register beans in
	 * @param environment the environment, for resolving the packages
	 * @param resourceLoader the resource loader to scan with
	 */
	public FeatureFlagsScanner(BeanDefinitionRegistry registry, Environment environment,
			ResourceLoader resourceLoader) {
		Assert.notNull(registry, "'registry' must not be null");
		Assert.notNull(environment, "'environment' must not be null");
		Assert.notNull(resourceLoader, "'resourceLoader' must not be null");
		this.registry = registry;
		this.environment = environment;
		this.resourceLoader = resourceLoader;
		this.classLoader = resourceLoader.getClassLoader();
	}

	/**
	 * Use the {@link FeatureFlagsDefaults} bean of an {@link EnableFeatureFlags}
	 * declaration for the interfaces this registers.
	 * @param defaultsBeanName the bean name, or empty for none
	 * @return this scanner
	 */
	FeatureFlagsScanner defaults(String defaultsBeanName) {
		this.defaultsBeanName = defaultsBeanName;
		return this;
	}

	/**
	 * Scan for interfaces that extend this marker interface instead of
	 * {@link FeatureFlags}. The marker itself is never registered.
	 * @param markerInterface the marker interface
	 * @return this scanner
	 * @throws IllegalArgumentException if it isn't an interface
	 */
	FeatureFlagsScanner markerInterface(Class<?> markerInterface) {
		Assert.notNull(markerInterface, "'markerInterface' must not be null");
		Assert.isTrue(isInterface(markerInterface),
				() -> "markerInterface " + markerInterface.getName() + " is not an interface");
		this.markerInterface = markerInterface;
		return this;
	}

	/**
	 * Scan packages and register a bean for every feature flag interface found: every
	 * interface that extends the marker interface, except the marker itself and
	 * interfaces annotated with {@link NoFeatureFlagsBean}. An interface that already has
	 * a bean is skipped.
	 * @param basePackages the packages to scan
	 * @return the names of the beans registered
	 * @throws IllegalStateException if a bean name is taken by another bean
	 */
	public Set<String> scan(String... basePackages) {
		ClassPathScanningCandidateComponentProvider scanner = candidateProvider();
		Set<String> beanNames = new LinkedHashSet<>();
		for (String basePackage : basePackages) {
			for (BeanDefinition candidate : scanner.findCandidateComponents(basePackage)) {
				String className = candidate.getBeanClassName();
				Assert.state(className != null, "Scanned bean definition has no class name");
				Class<?> type = ClassUtils.resolveClassName(className, this.classLoader);
				String beanName = register(type);
				if (beanName != null) {
					beanNames.add(beanName);
				}
			}
		}
		return beanNames;
	}

	/**
	 * Register a bean for each of these interfaces, without scanning. They don't need to
	 * extend the marker interface. An interface that already has a bean is skipped.
	 * @param interfaces the feature flag interfaces
	 * @return the names of the beans registered
	 * @throws IllegalArgumentException if one isn't an interface, is {@link FeatureFlags}
	 * itself, or is annotated with {@link NoFeatureFlagsBean}
	 * @throws IllegalStateException if a bean name is taken by another bean
	 */
	Set<String> registerInterfaces(Class<?>... interfaces) {
		Set<String> beanNames = new LinkedHashSet<>();
		for (Class<?> type : interfaces) {
			Assert.isTrue(isInterface(type), () -> type.getName() + " is not an interface");
			Assert.isTrue(type != FeatureFlags.class, () -> type.getName() + " is a marker interface and has no flags");
			Assert.isTrue(!type.isAnnotationPresent(NoFeatureFlagsBean.class),
					() -> type.getName() + " is annotated with @NoFeatureFlagsBean");
			String beanName = register(type);
			if (beanName != null) {
				beanNames.add(beanName);
			}
		}
		return beanNames;
	}

	private ClassPathScanningCandidateComponentProvider candidateProvider() {
		String markerName = this.markerInterface.getName();
		ClassPathScanningCandidateComponentProvider provider = new ClassPathScanningCandidateComponentProvider(false,
				this.environment) {

			@Override
			protected boolean isCandidateComponent(AnnotatedBeanDefinition beanDefinition) {
				return beanDefinition.getMetadata().isInterface() && !beanDefinition.getMetadata().isAnnotation()
						&& beanDefinition.getMetadata().isIndependent()
						&& !markerName.equals(beanDefinition.getMetadata().getClassName());
			}

		};
		provider.setResourceLoader(this.resourceLoader);
		provider.addIncludeFilter(new AssignableTypeFilter(this.markerInterface));
		provider.addExcludeFilter(new AnnotationTypeFilter(NoFeatureFlagsBean.class, false, false));
		return provider;
	}

	private static boolean isInterface(Class<?> type) {
		return type.isInterface() && !type.isAnnotation();
	}

	private @Nullable String register(Class<?> type) {
		String beanName = StringUtils.uncapitalizeAsProperty(ClassUtils.getShortName(type));
		if (this.registry.containsBeanDefinition(beanName)) {
			Object existing = this.registry.getBeanDefinition(beanName).getAttribute(FEATURE_FLAGS_INTERFACE_ATTRIBUTE);
			if (existing == type) {
				return null;
			}
			throw new IllegalStateException("Can't register feature flag bean '" + beanName + "' for " + type.getName()
					+ ": the bean name is already in use");
		}
		RootBeanDefinition definition = new RootBeanDefinition(FeatureFlagsFactoryBean.class);
		definition.getConstructorArgumentValues().addIndexedArgumentValue(0, type);
		definition.getConstructorArgumentValues().addIndexedArgumentValue(1, this.defaultsBeanName);
		definition.setTargetType(ResolvableType.forClassWithGenerics(FeatureFlagsFactoryBean.class, type));
		definition.setAttribute(FactoryBean.OBJECT_TYPE_ATTRIBUTE, type);
		definition.setAttribute(FEATURE_FLAGS_INTERFACE_ATTRIBUTE, type);
		this.registry.registerBeanDefinition(beanName, definition);
		return beanName;
	}

}
