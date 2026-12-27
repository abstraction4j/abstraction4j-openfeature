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

package dev.abstraction4j.openfeature.samples.storefront.flags;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import dev.openfeature.sdk.providers.memory.Flag;
import dev.openfeature.sdk.providers.memory.InMemoryProvider;
import org.jspecify.annotations.Nullable;
import org.springframework.util.Assert;

/**
 * The flags of each domain's {@link InMemoryProvider}, which the admin endpoints change
 * at runtime. A real application would change them in its flag service instead.
 *
 * @author Joe Chambers
 */
public class FlagStore {

	/**
	 * The name the admin endpoints use for the default provider.
	 */
	public static final String DEFAULT_DOMAIN = "default";

	private final Map<String, Map<String, Flag<?>>> definitions;

	private final Map<String, Map<String, Flag<?>>> flags = new LinkedHashMap<>();

	private final Map<String, InMemoryProvider> providers = new LinkedHashMap<>();

	/**
	 * Create a store.
	 * @param definitions the initial flags of each domain
	 */
	public FlagStore(Map<String, Map<String, Flag<?>>> definitions) {
		this.definitions = definitions;
		definitions.forEach((domain, domainFlags) -> {
			this.flags.put(domain, new LinkedHashMap<>(domainFlags));
			this.providers.put(domain, new InMemoryProvider(domainFlags));
		});
	}

	/**
	 * Return the provider of a domain.
	 * @param domain the domain
	 * @return the provider
	 */
	public InMemoryProvider provider(String domain) {
		InMemoryProvider provider = this.providers.get(domain);
		Assert.notNull(provider, () -> "No domain '" + domain + "'");
		return provider;
	}

	/**
	 * Return the domains.
	 * @return the domains, {@value #DEFAULT_DOMAIN} first
	 */
	public Set<String> domains() {
		return this.flags.keySet();
	}

	/**
	 * Return the current flags of a domain.
	 * @param domain the domain
	 * @return the flags by key, or {@code null} for an unknown domain
	 */
	public synchronized @Nullable Map<String, Flag<?>> flags(String domain) {
		Map<String, Flag<?>> domainFlags = this.flags.get(domain);
		return (domainFlags != null) ? Map.copyOf(domainFlags) : null;
	}

	/**
	 * Serve one variant of a flag to everyone, dropping its targeting rule.
	 * @param domain the domain
	 * @param key the flag key
	 * @param variant the variant
	 * @return whether the domain, flag and variant exist
	 */
	public synchronized boolean pin(String domain, String key, String variant) {
		Flag<?> flag = flag(domain, key);
		if (flag == null || !flag.getVariants().containsKey(variant)) {
			return false;
		}
		update(domain, key, Flag.builder().variants(flag.getVariants()).defaultVariant(variant).build());
		return true;
	}

	/**
	 * Disable a flag, so that every evaluation returns the caller's default value.
	 * @param domain the domain
	 * @param key the flag key
	 * @return whether the domain and flag exist
	 */
	public synchronized boolean disable(String domain, String key) {
		Flag<?> flag = flag(domain, key);
		if (flag == null) {
			return false;
		}
		update(domain, key,
				Flag.builder()
					.variants(flag.getVariants())
					.defaultVariant(flag.getDefaultVariant())
					.disabled(true)
					.build());
		return true;
	}

	/**
	 * Restore every domain's initial flags.
	 */
	public synchronized void reset() {
		this.definitions.forEach((domain, domainFlags) -> {
			this.flags.put(domain, new LinkedHashMap<>(domainFlags));
			this.providers.get(domain).updateFlags(domainFlags);
		});
	}

	private @Nullable Flag<?> flag(String domain, String key) {
		Map<String, Flag<?>> domainFlags = this.flags.get(domain);
		return (domainFlags != null) ? domainFlags.get(key) : null;
	}

	private void update(String domain, String key, Flag<?> flag) {
		this.flags.get(domain).put(key, flag);
		this.providers.get(domain).updateFlag(key, flag);
	}

}
