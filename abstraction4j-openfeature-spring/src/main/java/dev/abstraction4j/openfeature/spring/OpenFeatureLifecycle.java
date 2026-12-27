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

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import dev.openfeature.sdk.FeatureProvider;
import dev.openfeature.sdk.Hook;
import dev.openfeature.sdk.NoOpProvider;
import dev.openfeature.sdk.NoOpTransactionContextPropagator;
import dev.openfeature.sdk.OpenFeatureAPI;
import dev.openfeature.sdk.TransactionContextPropagator;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.BeanFactory;
import org.springframework.beans.factory.BeanFactoryAware;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.core.env.Environment;

/**
 * Applies the application's providers, hooks and transaction context propagator to the
 * {@link OpenFeatureAPI} once every singleton exists, and takes them off it again when
 * the context closes. The API is a JVM-wide singleton, so it is never shut down: each
 * provider this registered is replaced with a {@link NoOpProvider}, and each hook it
 * added is removed.
 *
 * @author Joe Chambers
 */
class OpenFeatureLifecycle implements SmartInitializingSingleton, DisposableBean, BeanFactoryAware {

	static final String WAIT_FOR_PROVIDERS_PROPERTY = "abstraction4j.openfeature.wait-for-providers";

	private final String[] providerBeanNames;

	private final String[] providerDomains;

	private @Nullable ConfigurableListableBeanFactory beanFactory;

	private @Nullable OpenFeatureAPI api;

	private final List<Registration> registrations = new ArrayList<>();

	private final Set<Hook<?>> hooks = Collections.newSetFromMap(new IdentityHashMap<>());

	private @Nullable TransactionContextPropagator propagator;

	/**
	 * Create a new instance.
	 * @param providerBeanNames the provider beans to register
	 * @param providerDomains the domain of each provider bean; empty for the default
	 * provider
	 */
	OpenFeatureLifecycle(String[] providerBeanNames, String[] providerDomains) {
		this.providerBeanNames = providerBeanNames;
		this.providerDomains = providerDomains;
	}

	@Override
	public void setBeanFactory(BeanFactory beanFactory) throws BeansException {
		this.beanFactory = (ConfigurableListableBeanFactory) beanFactory;
	}

	@Override
	public void afterSingletonsInstantiated() {
		ConfigurableListableBeanFactory beanFactory = beanFactory();
		OpenFeatureAPI api = beanFactory.getBean(OpenFeatureAPI.class);
		this.api = api;
		applyTransactionContextPropagator(beanFactory, api);
		applyHooks(beanFactory, api);
		Environment environment = beanFactory.getBeanProvider(Environment.class).getIfAvailable();
		boolean waitForProviders = (environment == null)
				|| environment.getProperty(WAIT_FOR_PROVIDERS_PROPERTY, Boolean.class, true);
		for (int i = 0; i < this.providerBeanNames.length; i++) {
			FeatureProvider provider = beanFactory.getBean(this.providerBeanNames[i], FeatureProvider.class);
			String domain = this.providerDomains[i].isEmpty() ? null : this.providerDomains[i];
			registerProvider(api, domain, provider, waitForProviders);
		}
	}

	private void applyTransactionContextPropagator(ConfigurableListableBeanFactory beanFactory, OpenFeatureAPI api) {
		TransactionContextPropagator propagator = beanFactory.getBeanProvider(TransactionContextPropagator.class)
			.getIfUnique();
		if (propagator != null) {
			api.setTransactionContextPropagator(propagator);
			this.propagator = propagator;
		}
	}

	@SuppressWarnings("rawtypes")
	private void applyHooks(ConfigurableListableBeanFactory beanFactory, OpenFeatureAPI api) {
		Map<Hook, String> names = new IdentityHashMap<>();
		beanFactory.getBeansOfType(Hook.class).forEach((name, hook) -> names.put(hook, name));
		OpenFeatureClients clients = beanFactory.getBean(OpenFeatureClients.class);
		beanFactory.getBeanProvider(Hook.class).orderedStream().forEach((hook) -> {
			FeatureClient client = beanFactory.findAnnotationOnBean(names.get(hook), FeatureClient.class);
			if (client != null) {
				clients.get(client.value()).addHooks(hook);
			}
			else {
				api.addHooks(hook);
				this.hooks.add(hook);
			}
		});
	}

	private void registerProvider(OpenFeatureAPI api, @Nullable String domain, FeatureProvider provider,
			boolean waitForProviders) {
		// Leave the provider alone if something else, such as another library, already
		// registered it.
		if (current(api, domain) == provider) {
			return;
		}
		if (domain == null) {
			if (waitForProviders) {
				api.setProviderAndWait(provider);
			}
			else {
				api.setProvider(provider);
			}
		}
		else if (waitForProviders) {
			api.setProviderAndWait(domain, provider);
		}
		else {
			api.setProvider(domain, provider);
		}
		this.registrations.add(new Registration(domain, provider));
	}

	private static FeatureProvider current(OpenFeatureAPI api, @Nullable String domain) {
		return (domain != null) ? api.getProvider(domain) : api.getProvider();
	}

	@Override
	@SuppressWarnings("rawtypes")
	public void destroy() {
		OpenFeatureAPI api = this.api;
		if (api == null) {
			return;
		}
		for (Registration registration : this.registrations) {
			if (current(api, registration.domain()) == registration.provider()) {
				if (registration.domain() != null) {
					api.setProvider(registration.domain(), new NoOpProvider());
				}
				else {
					api.setProvider(new NoOpProvider());
				}
			}
		}
		if (!this.hooks.isEmpty()) {
			List<Hook> remaining = new ArrayList<>(api.getHooks());
			remaining.removeIf(this.hooks::contains);
			api.clearHooks();
			api.addHooks(remaining.toArray(Hook[]::new));
		}
		if (this.propagator != null && api.getTransactionContextPropagator() == this.propagator) {
			api.setTransactionContextPropagator(new NoOpTransactionContextPropagator());
		}
	}

	private ConfigurableListableBeanFactory beanFactory() {
		ConfigurableListableBeanFactory beanFactory = this.beanFactory;
		if (beanFactory == null) {
			throw new IllegalStateException("BeanFactory has not been set");
		}
		return beanFactory;
	}

	/**
	 * A provider this registered with the API.
	 *
	 * @param domain the domain, or {@code null} for the default provider
	 * @param provider the provider
	 */
	private record Registration(@Nullable String domain, FeatureProvider provider) {

	}

}
