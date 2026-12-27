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
import java.util.concurrent.ConcurrentHashMap;

import org.jspecify.annotations.Nullable;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.util.ClassUtils;

import dev.abstraction4j.openfeature.core.InstanceResolver;

/**
 * Resolves customizer and naming strategy classes from the bean factory: the named bean,
 * the bean of that type, or an instance the bean factory creates, with its dependencies
 * injected, if there is no such bean.
 *
 * @author Joe Chambers
 */
class BeanFactoryInstanceResolver implements InstanceResolver {

	private final ConfigurableListableBeanFactory beanFactory;

	private final Map<Class<?>, Object> created = new ConcurrentHashMap<>();

	BeanFactoryInstanceResolver(ConfigurableListableBeanFactory beanFactory) {
		this.beanFactory = beanFactory;
	}

	/**
	 * Load a class with the bean factory's class loader.
	 * @param className the class name
	 * @return the class
	 */
	Class<?> load(String className) {
		return ClassUtils.resolveClassName(className, this.beanFactory.getBeanClassLoader());
	}

	@Override
	public Object resolve(Class<?> type, @Nullable String name) {
		try {
			if (name != null) {
				return this.beanFactory.getBean(name, type);
			}
			String[] beanNames = this.beanFactory.getBeanNamesForType(type);
			if (beanNames.length == 0) {
				return this.created.computeIfAbsent(type, this.beanFactory::createBean);
			}
			Object bean = this.beanFactory.getBeanProvider(type).getIfUnique();
			if (bean == null) {
				throw new IllegalArgumentException("Several beans are a " + type.getName() + ": "
						+ String.join(", ", beanNames) + "; pick one with @CustomizeContext(beanName = ...)");
			}
			return bean;
		}
		catch (BeansException ex) {
			throw new IllegalArgumentException("Can't resolve " + type.getName()
					+ ((name != null) ? " bean '" + name + "'" : "") + ": " + ex.getMessage(), ex);
		}
	}

}
