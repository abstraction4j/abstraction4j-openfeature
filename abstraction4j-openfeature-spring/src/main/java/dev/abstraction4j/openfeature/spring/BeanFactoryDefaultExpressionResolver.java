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

import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.config.BeanExpressionContext;
import org.springframework.beans.factory.config.BeanExpressionResolver;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;

import dev.abstraction4j.openfeature.core.DefaultExpressionResolver;

/**
 * Resolves {@code @FeatureFlag(defaultExpression)} values as {@code @Value} does:
 * property placeholders first, then SpEL expressions, then conversion with the bean
 * factory's type converter.
 *
 * @author Joe Chambers
 */
class BeanFactoryDefaultExpressionResolver implements DefaultExpressionResolver {

	private final ConfigurableListableBeanFactory beanFactory;

	BeanFactoryDefaultExpressionResolver(ConfigurableListableBeanFactory beanFactory) {
		this.beanFactory = beanFactory;
	}

	@Override
	public @Nullable Object resolve(String expression, Class<?> type) {
		String resolved = this.beanFactory.resolveEmbeddedValue(expression);
		BeanExpressionResolver expressionResolver = this.beanFactory.getBeanExpressionResolver();
		Object value = (resolved != null && expressionResolver != null)
				? expressionResolver.evaluate(resolved, new BeanExpressionContext(this.beanFactory, null)) : resolved;
		return this.beanFactory.getTypeConverter().convertIfNecessary(value, type);
	}

}
