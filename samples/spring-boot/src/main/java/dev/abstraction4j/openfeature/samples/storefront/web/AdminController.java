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

package dev.abstraction4j.openfeature.samples.storefront.web;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;

import dev.openfeature.sdk.Client;
import dev.openfeature.sdk.providers.memory.Flag;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import dev.abstraction4j.openfeature.samples.storefront.flags.FlagStore;
import dev.abstraction4j.openfeature.spring.FeatureClient;

/**
 * Lists and changes the flags of every domain at runtime. Uses the {@code Client} beans
 * directly, as code that doesn't use feature flag interfaces would: the default client,
 * and the {@code checkout} and {@code pricing} clients injected with
 * {@link FeatureClient}.
 *
 * @author Joe Chambers
 */
@RestController
class AdminController {

	private final FlagStore flagStore;

	private final Map<String, Client> clients;

	AdminController(FlagStore flagStore, Client client, @FeatureClient("checkout") Client checkout,
			@FeatureClient("pricing") Client pricing) {
		this.flagStore = flagStore;
		this.clients = Map.of(FlagStore.DEFAULT_DOMAIN, client, "checkout", checkout, "pricing", pricing);
	}

	@GetMapping("/api/admin/flags")
	Map<String, DomainView> flags() {
		Map<String, DomainView> domains = new TreeMap<>();
		for (String domain : this.flagStore.domains()) {
			Client client = this.clients.get(domain);
			Map<String, FlagView> flags = new TreeMap<>();
			this.flagStore.flags(domain).forEach((key, flag) -> flags.put(key, FlagView.of(flag)));
			domains.put(domain,
					new DomainView(client.getMetadata().getDomain(), client.getProviderState().name(), flags));
		}
		return domains;
	}

	@PutMapping("/api/admin/flags/{domain}/{key}")
	ResponseEntity<Void> pin(@PathVariable String domain, @PathVariable String key,
			@RequestBody VariantRequest request) {
		if (!this.flagStore.pin(domain, key, request.variant())) {
			throw notFound(domain, key, request.variant());
		}
		return ResponseEntity.noContent().build();
	}

	@DeleteMapping("/api/admin/flags/{domain}/{key}")
	ResponseEntity<Void> disable(@PathVariable String domain, @PathVariable String key) {
		if (!this.flagStore.disable(domain, key)) {
			throw notFound(domain, key, null);
		}
		return ResponseEntity.noContent().build();
	}

	@PostMapping("/api/admin/flags/reset")
	ResponseEntity<Void> reset() {
		this.flagStore.reset();
		return ResponseEntity.noContent().build();
	}

	private static ResponseStatusException notFound(String domain, String key, @Nullable String variant) {
		String what = "No flag '" + key + "' in domain '" + domain + "'"
				+ ((variant != null) ? " with variant '" + variant + "'" : "");
		return new ResponseStatusException(HttpStatus.NOT_FOUND, what);
	}

	/**
	 * The variant to serve to everyone.
	 *
	 * @param variant the variant name
	 */
	record VariantRequest(String variant) {

	}

	/**
	 * One domain's client and flags.
	 *
	 * @param clientDomain the domain of the client, {@code null} for the default one
	 * @param providerState the provider's state
	 * @param flags the flags, by key
	 */
	record DomainView(@Nullable String clientDomain, String providerState, Map<String, FlagView> flags) {

	}

	/**
	 * One flag.
	 *
	 * @param variants the variants
	 * @param defaultVariant the default variant
	 * @param targeted whether a targeting rule chooses the variant
	 * @param disabled whether the flag is disabled
	 */
	record FlagView(Map<String, Object> variants, String defaultVariant, boolean targeted, boolean disabled) {

		static FlagView of(Flag<?> flag) {
			Map<String, Object> variants = new LinkedHashMap<>();
			flag.getVariants().forEach((name, value) -> variants.put(name, String.valueOf(value)));
			return new FlagView(variants, flag.getDefaultVariant(), flag.getContextEvaluator() != null,
					flag.isDisabled());
		}

	}

}
