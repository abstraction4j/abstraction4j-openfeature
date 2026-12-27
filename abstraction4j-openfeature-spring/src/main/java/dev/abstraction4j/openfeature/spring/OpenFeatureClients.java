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

import dev.openfeature.sdk.Client;
import dev.openfeature.sdk.OpenFeatureAPI;
import org.jspecify.annotations.Nullable;
import org.springframework.util.Assert;

/**
 * The OpenFeature clients of an application, one per domain, including domains that have
 * no {@code Client} bean. The {@code Client} beans and feature flag beans use the same
 * instances, so hooks added to one apply to all.
 *
 * @author Joe Chambers
 * @since 0.1.0
 */
public class OpenFeatureClients {

	private final OpenFeatureAPI api;

	private final Map<String, Client> clients = new ConcurrentHashMap<>();

	private volatile @Nullable Client defaultClient;

	/**
	 * Create a new instance.
	 * @param api the OpenFeature API
	 */
	public OpenFeatureClients(OpenFeatureAPI api) {
		Assert.notNull(api, "'api' must not be null");
		this.api = api;
	}

	/**
	 * Return the client for the default provider.
	 * @return the client
	 */
	public Client getDefault() {
		Client client = this.defaultClient;
		if (client == null) {
			synchronized (this) {
				client = this.defaultClient;
				if (client == null) {
					client = this.api.getClient();
					this.defaultClient = client;
				}
			}
		}
		return client;
	}

	/**
	 * Return the client for a domain. A domain without a provider of its own uses the
	 * default provider.
	 * @param domain the domain, or {@code null} for the default provider
	 * @return the client
	 */
	public Client get(@Nullable String domain) {
		return (domain != null) ? this.clients.computeIfAbsent(domain, this.api::getClient) : getDefault();
	}

}
