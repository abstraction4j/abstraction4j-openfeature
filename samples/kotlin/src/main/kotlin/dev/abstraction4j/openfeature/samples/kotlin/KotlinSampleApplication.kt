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

import org.springframework.boot.ApplicationRunner
import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication
import org.springframework.context.annotation.Bean

/**
 * A Kotlin Spring Boot application. The starter registers the provider in
 * [FlagDefinitions] and a bean for [ShopFlags], which [Shop] gets injected.
 */
@SpringBootApplication
class KotlinSampleApplication {

    /** Prints the shop's flags for two customers on startup. */
    @Bean
    fun printFlags(shop: Shop) = ApplicationRunner {
        listOf(Customer("alice", "GOLD", "US"), Customer("bob", "STANDARD", "DE"))
            .map(shop::describe)
            .forEach(::println)
    }

}

fun main(args: Array<String>) {
    runApplication<KotlinSampleApplication>(*args)
}
