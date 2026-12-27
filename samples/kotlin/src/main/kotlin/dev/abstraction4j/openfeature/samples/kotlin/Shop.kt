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

import org.springframework.stereotype.Service

/** Uses the [ShopFlags] bean, injected through the constructor. */
@Service
class Shop(private val flags: ShopFlags) {

    /** Describes what a customer with a 60.00 cart sees. */
    fun describe(customer: Customer): String =
        "${customer.id}: banner=${flags.bannerText(customer.country)}, " +
            "newCheckoutFlow=${flags.newCheckoutFlow(customer.id, 60.0)}, maxItems=${flags.maxItems(customer)}"

}
