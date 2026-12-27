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

package dev.abstraction4j.openfeature.samples.storefront;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import dev.abstraction4j.openfeature.samples.storefront.flags.FlagStore;
import dev.abstraction4j.openfeature.samples.storefront.flags.PricingFlags;
import dev.abstraction4j.openfeature.samples.storefront.flags.StorefrontFlags;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@AutoConfigureMockMvc
class StorefrontApplicationTests {

	@Autowired
	private MockMvcTester mvc;

	@Autowired
	private FlagStore flagStore;

	@BeforeEach
	void resetFlags() {
		// OpenFeatureAPI is shared across the test JVM: start every test from the
		// initial flags.
		this.flagStore.reset();
	}

	@Test
	void storefront_alice_goldCustomerGetsGrid() {
		assertThat(storefront("alice")).hasStatusOk().bodyJson().isLenientlyEqualTo("""
				{ "darkMode": true, "banner": "Welcome", "layout": "GRID", "recommendations": false }""");
	}

	@Test
	void storefront_bob_germanBannerFromDefaultMethodAndClassicLayout() {
		assertThat(storefront("bob")).hasStatusOk().bodyJson().isLenientlyEqualTo("""
				{ "darkMode": false, "banner": "Willkommen", "layout": "CLASSIC", "recommendations": false }""");
	}

	@Test
	void storefront_betaCohort_recommendationsFromMethodLevelCustomizer() {
		assertThat(this.mvc.get().uri("/api/storefront?customerId=carol").header("X-Cohort", "beta").exchange())
			.hasStatusOk()
			.bodyJson()
			.isLenientlyEqualTo("""
					{ "banner": "Welcome", "layout": "GRID", "recommendations": true }""");
	}

	@Test
	void storefront_noCohort_noRecommendations() {
		assertThat(storefront("carol")).hasStatusOk().bodyJson().isLenientlyEqualTo("""
				{ "recommendations": false }""");
	}

	@Test
	void storefront_unknownCustomer_isProblemDetail() {
		assertThat(storefront("dave")).hasStatus(HttpStatus.NOT_FOUND)
			.hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
			.bodyJson()
			.extractingPath("$.detail")
			.isEqualTo("No customer 'dave'");
	}

	@Test
	void checkout_alice_newFlowDiscountAndLoyaltyLimit() {
		assertThat(checkout("alice", 3, 60.0, null)).hasStatusOk().bodyJson().isLenientlyEqualTo("""
				{ "customerId": "alice", "items": 3, "maxItems": 50, "newCheckoutFlow": true,
				  "discountPercent": 5.0, "totalAfterDiscount": 57.0,
				  "expressShipping": { "offered": false } }""");
	}

	@Test
	void checkout_smallCart_noNewFlow() {
		assertThat(checkout("alice", 1, 40.0, null)).hasStatusOk()
			.bodyJson()
			.extractingPath("$.newCheckoutFlow")
			.isEqualTo(false);
	}

	@Test
	void checkout_bob_defaultsForGermanStandardCustomer() {
		assertThat(checkout("bob", 2, 80.0, null)).hasStatusOk().bodyJson().isLenientlyEqualTo("""
				{ "maxItems": 10, "newCheckoutFlow": false, "discountPercent": 0.0 }""");
	}

	@Test
	void checkout_carol_platinumDiscount() {
		assertThat(checkout("carol", 2, 100.0, null)).hasStatusOk().bodyJson().isLenientlyEqualTo("""
				{ "maxItems": 50, "discountPercent": 10.0, "totalAfterDiscount": 90.0 }""");
	}

	@Test
	void checkout_cartOverMaxItems_isRejected() {
		assertThat(checkout("bob", 11, 20.0, null)).hasStatus(HttpStatus.BAD_REQUEST)
			.bodyJson()
			.extractingPath("$.detail")
			.isEqualTo("The cart has 11 items, but at most 10 are allowed");
	}

	@Test
	void checkout_eastRegionHeader_offersExpressShippingWithDetails() {
		// InMemoryProvider reports the reason of a targeted evaluation, but always names
		// the flag's default variant, so the variant isn't asserted.
		assertThat(checkout("bob", 1, 20.0, "east")).hasStatusOk().bodyJson().isLenientlyEqualTo("""
				{ "expressShipping": { "offered": true, "reason": "TARGETING_MATCH" } }""");
	}

	@Test
	void promotions_onlyCarolHasOne() {
		assertThat(this.mvc.get().uri("/api/promotions?customerId=carol")).hasStatusOk()
			.bodyJson()
			.extractingPath("$.promotion.code")
			.isEqualTo("PLATINUM20");
		assertThat(this.mvc.get().uri("/api/promotions?customerId=alice")).hasStatusOk()
			.bodyJson()
			.extractingPath("$.promotion")
			.isNull();
	}

	@Test
	void admin_listsFlagsOfEveryDomain() {
		assertThat(this.mvc.get().uri("/api/admin/flags")).hasStatusOk().bodyJson().isLenientlyEqualTo("""
				{ "default": { "providerState": "READY",
				    "flags": { "home-layout": { "defaultVariant": "classic", "targeted": true } } },
				  "checkout": { "clientDomain": "checkout", "flags": { "max-items": { "disabled": false } } },
				  "pricing": { "clientDomain": "pricing", "flags": { "pricing_promotion": {} } } }""");
	}

	@Test
	void admin_pinnedFlag_changesOnlyItsDomain() {
		assertThat(this.mvc.put()
			.uri("/api/admin/flags/checkout/max-items")
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"variant\": \"many\"}")).hasStatus(HttpStatus.NO_CONTENT);

		assertThat(checkout("bob", 20, 20.0, null)).hasStatusOk().bodyJson().extractingPath("$.maxItems").isEqualTo(50);
		assertThat(storefront("bob")).bodyJson().extractingPath("$.layout").isEqualTo("CLASSIC");
	}

	@Test
	void admin_disabledFlag_fallsBackToDeclaredDefault() {
		assertThat(this.mvc.delete().uri("/api/admin/flags/checkout/max-items")).hasStatus(HttpStatus.NO_CONTENT);

		assertThat(checkout("alice", 1, 20.0, null)).hasStatusOk()
			.bodyJson()
			.extractingPath("$.maxItems")
			.isEqualTo(25);
	}

	@Test
	void admin_unknownFlagOrVariant_isNotFound() {
		assertThat(this.mvc.delete().uri("/api/admin/flags/checkout/nope")).hasStatus(HttpStatus.NOT_FOUND);
		assertThat(this.mvc.put()
			.uri("/api/admin/flags/pricing/pricing_promotion")
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"variant\": \"gold\"}")).hasStatus(HttpStatus.NOT_FOUND);
		assertThat(this.mvc.post().uri("/api/admin/flags/reset")).hasStatus(HttpStatus.NO_CONTENT);
	}

	@Test
	void derivedKeys_areTheOnesEvaluated(@Autowired StorefrontFlags storefront, @Autowired PricingFlags pricing) {
		assertThat(storefront.toString()).contains("default domain");
		assertThat(pricing.toString()).contains("domain pricing");
		assertThat(this.flagStore.flags("default")).containsKey("home-layout").doesNotContainKey("banner-text");
		assertThat(this.flagStore.flags("pricing")).containsKeys("pricing_discount_percent", "pricing_promotion");
	}

	private MvcTestResult storefront(String customerId) {
		return this.mvc.get().uri("/api/storefront?customerId={id}", customerId).exchange();
	}

	private MvcTestResult checkout(String customerId, int items, double total, String region) {
		String body = "{\"customerId\": \"%s\", \"items\": %s, \"total\": %s}".formatted(customerId,
				java.util.Collections.nCopies(items, "\"sku\""), total);
		var request = this.mvc.post().uri("/api/checkout").contentType(MediaType.APPLICATION_JSON).content(body);
		if (region != null) {
			request = request.header("X-Region", region);
		}
		return request.exchange();
	}

}
