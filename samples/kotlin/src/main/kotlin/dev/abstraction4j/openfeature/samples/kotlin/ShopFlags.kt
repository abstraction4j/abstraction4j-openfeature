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

import dev.abstraction4j.openfeature.core.ContextAttribute
import dev.abstraction4j.openfeature.core.ContextObject
import dev.abstraction4j.openfeature.core.FeatureFlag
import dev.abstraction4j.openfeature.core.FeatureFlags
import dev.abstraction4j.openfeature.core.FlagNaming
import dev.abstraction4j.openfeature.core.FlagNamingStyle
import dev.abstraction4j.openfeature.core.TargetingKey

/** A customer; a data class is read as a JavaBean by `@ContextObject`. */
data class Customer(val id: String, val tier: String, val country: String)

/** The shop's flags, with snake-case keys. */
@FlagNaming(FlagNamingStyle.SNAKE_CASE)
interface ShopFlags : FeatureFlags {

    /** Flag `new_checkout_flow`. */
    fun newCheckoutFlow(@TargetingKey customerId: String, @ContextAttribute("cartTotal") cartTotal: Double): Boolean

    /** Flag `max_items`. */
    @FeatureFlag(defaultInt = 25)
    fun maxItems(@ContextObject customer: Customer): Int

    /** Flag `banner_text`; the body is the default. */
    @FeatureFlag
    fun bannerText(@ContextAttribute("country") country: String): String =
        if (country == "DE") "Willkommen" else "Welcome"

}
