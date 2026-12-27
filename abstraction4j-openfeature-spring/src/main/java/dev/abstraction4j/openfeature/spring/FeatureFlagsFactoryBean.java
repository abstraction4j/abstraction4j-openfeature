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

import java.lang.annotation.Annotation;
import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.BeanFactory;
import org.springframework.beans.factory.BeanFactoryAware;
import org.springframework.beans.factory.SmartFactoryBean;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.core.annotation.MergedAnnotations;
import org.springframework.util.Assert;

import dev.abstraction4j.openfeature.core.EvaluationContextCustomizer;
import dev.abstraction4j.openfeature.core.FeatureFlags;
import dev.abstraction4j.openfeature.core.FeatureFlagsFactory;
import dev.abstraction4j.openfeature.core.FlagDomain;
import dev.abstraction4j.openfeature.core.FlagNamingStrategy;

/**
 * Creates the bean for a {@link FeatureFlags} interface with {@link FeatureFlagsFactory}:
 * a Spring AOP proxy, so that advice (logging, metrics, caching) can be added to it like
 * to any other proxy. Registered by {@link EnableFeatureFlags} and
 * {@link FeatureFlagsScanner}; applications don't use it directly.
 *
 * <p>
 * The bean evaluates flags with the {@code Client} bean of its interface's domain. Its
 * application-level customizers are those of its {@link EnableFeatureFlags} declaration,
 * in the order listed, then every {@link EvaluationContextCustomizer} bean, in
 * {@code @Order} order; a customizer bean whose {@code @Bean} method is annotated with
 * {@link FlagDomain} applies only to that domain, and one annotated with
 * {@link DisableGlobalCustomizer} only where {@code @CustomizeContext} names it. Its
 * naming is that of its declaration, the {@link FlagNamingStrategy} bean if there is
 * exactly one, or the library default. The bean is created, and its interface validated,
 * at startup.
 *
 * @param <T> the feature flag interface
 * @author Joe Chambers
 * @since 0.1.0
 */
public final class FeatureFlagsFactoryBean<T> implements SmartFactoryBean<T>, BeanFactoryAware {

	private final Class<T> featureFlagsInterface;

	private final String defaultsBeanName;

	private @Nullable ConfigurableListableBeanFactory beanFactory;

	private volatile @Nullable T featureFlags;

	/**
	 * Create a new factory bean.
	 * @param featureFlagsInterface the feature flag interface
	 * @param defaultsBeanName the bean holding its declaration's defaults, or empty
	 */
	public FeatureFlagsFactoryBean(Class<T> featureFlagsInterface, String defaultsBeanName) {
		Assert.notNull(featureFlagsInterface, "'featureFlagsInterface' must not be null");
		Assert.notNull(defaultsBeanName, "'defaultsBeanName' must not be null");
		this.featureFlagsInterface = featureFlagsInterface;
		this.defaultsBeanName = defaultsBeanName;
	}

	@Override
	public void setBeanFactory(BeanFactory beanFactory) throws BeansException {
		this.beanFactory = (ConfigurableListableBeanFactory) beanFactory;
	}

	@Override
	public T getObject() {
		T featureFlags = this.featureFlags;
		if (featureFlags == null) {
			synchronized (this) {
				featureFlags = this.featureFlags;
				if (featureFlags == null) {
					featureFlags = create();
					this.featureFlags = featureFlags;
				}
			}
		}
		return featureFlags;
	}

	private T create() {
		ConfigurableListableBeanFactory beanFactory = this.beanFactory;
		if (beanFactory == null) {
			throw new IllegalStateException("BeanFactory has not been set");
		}
		BeanFactoryInstanceResolver resolver = new BeanFactoryInstanceResolver(beanFactory);
		OpenFeatureClients clients = beanFactory.getBean(OpenFeatureClients.class);
		FeatureFlagsFactory.Builder builder = FeatureFlagsFactory.builder()
			.clients(clients::get)
			.instanceResolver(resolver)
			.defaultExpressionResolver(new BeanFactoryDefaultExpressionResolver(beanFactory));
		FeatureFlagsDefaults defaults = this.defaultsBeanName.isEmpty() ? null
				: beanFactory.getBean(this.defaultsBeanName, FeatureFlagsDefaults.class);
		if (defaults != null) {
			defaults.customizers(resolver).forEach(builder::customizer);
		}
		Map<String, EvaluationContextCustomizer> customizerBeans = beanFactory
			.getBeansOfType(EvaluationContextCustomizer.class);
		beanFactory.getBeanProvider(EvaluationContextCustomizer.class).orderedStream().forEach((customizer) -> {
			String beanName = beanName(customizerBeans, customizer);
			if (!isAnnotated(beanFactory, beanName, customizer, DisableGlobalCustomizer.class)) {
				builder.customizer(limitToDomain(beanFactory, beanName, customizer));
			}
		});
		FlagNamingStrategy naming = (defaults != null) ? defaults.naming(resolver) : null;
		if (naming == null) {
			naming = beanFactory.getBeanProvider(FlagNamingStrategy.class).getIfUnique();
		}
		if (naming != null) {
			builder.naming(naming);
		}
		return builder.build().create(this.featureFlagsInterface);
	}

	private static @Nullable String beanName(Map<String, EvaluationContextCustomizer> beans,
			EvaluationContextCustomizer customizer) {
		for (Map.Entry<String, EvaluationContextCustomizer> bean : beans.entrySet()) {
			if (bean.getValue() == customizer) {
				return bean.getKey();
			}
		}
		return null;
	}

	private static boolean isAnnotated(ConfigurableListableBeanFactory beanFactory, @Nullable String beanName,
			EvaluationContextCustomizer customizer, Class<? extends Annotation> annotation) {
		return MergedAnnotations.from(customizer.getClass()).isPresent(annotation)
				|| (beanName != null && beanFactory.findAnnotationOnBean(beanName, annotation) != null);
	}

	// A @FlagDomain on the customizer's class is applied by the core factory; one on
	// its @Bean method is applied here.
	private static EvaluationContextCustomizer limitToDomain(ConfigurableListableBeanFactory beanFactory,
			@Nullable String beanName, EvaluationContextCustomizer customizer) {
		if (beanName == null || MergedAnnotations.from(customizer.getClass()).isPresent(FlagDomain.class)) {
			return customizer;
		}
		FlagDomain domain = beanFactory.findAnnotationOnBean(beanName, FlagDomain.class);
		return (domain != null) ? EvaluationContextCustomizer.forDomain(domain.value(), customizer) : customizer;
	}

	@Override
	public Class<T> getObjectType() {
		return this.featureFlagsInterface;
	}

	@Override
	public boolean isSingleton() {
		return true;
	}

	@Override
	public boolean isEagerInit() {
		return true;
	}

}
