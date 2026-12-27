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

package dev.abstraction4j.openfeature.samples.kotlin

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest

@SpringBootTest
class KotlinSampleApplicationTests(@Autowired private val shop: Shop) {

    @Test
    fun `describe alice, a gold customer in the US`() {
        assertThat(shop.describe(Customer("alice", "GOLD", "US")))
            .isEqualTo("alice: banner=Welcome, newCheckoutFlow=true, maxItems=50")
    }

    @Test
    fun `describe bob, whose German banner comes from the default method`() {
        assertThat(shop.describe(Customer("bob", "STANDARD", "DE")))
            .isEqualTo("bob: banner=Willkommen, newCheckoutFlow=true, maxItems=10")
    }

}
