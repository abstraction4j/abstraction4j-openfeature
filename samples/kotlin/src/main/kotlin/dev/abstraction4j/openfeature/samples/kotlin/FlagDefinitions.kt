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

import dev.openfeature.sdk.providers.memory.Flag
import dev.openfeature.sdk.providers.memory.InMemoryProvider
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

/**
 * The shop's provider, an [InMemoryProvider] with targeting rules written in Kotlin. The
 * library registers it with the OpenFeature API as the default provider.
 */
@Configuration(proxyBeanMethods = false)
class FlagDefinitions {

    // banner_text is deliberately missing: ShopFlags supplies it from a default method.
    @Bean
    fun shopProvider(): InMemoryProvider {
        val maxItems = Flag.builder<Int>()
            .variant("many", 50)
            .variant("few", 10)
            .defaultVariant("few")
            .contextEvaluator { _, context -> if (context.getValue("tier")?.asString() == "GOLD") 50 else 10 }
            .build()
        val newCheckoutFlow = Flag.builder<Boolean>()
            .variant("on", true)
            .variant("off", false)
            .defaultVariant("off")
            .contextEvaluator { _, context -> context.getValue("cartTotal").asDouble() >= 50 }
            .build()
        return InMemoryProvider(mapOf("max_items" to maxItems, "new_checkout_flow" to newCheckoutFlow))
    }

}
