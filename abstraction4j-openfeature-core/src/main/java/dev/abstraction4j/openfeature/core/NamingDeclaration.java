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

package dev.abstraction4j.openfeature.core;

import org.springframework.core.annotation.MergedAnnotation;

/**
 * The attributes of a {@link FlagNaming} declaration, merged with those of any composed
 * annotation it is declared on.
 *
 * @param style the naming style
 * @param strategy the naming strategy class, or {@code FlagNamingStrategy.class} to use
 * the style
 * @param prefix the prefix for derived keys
 * @author Joe Chambers
 */
record NamingDeclaration(FlagNamingStyle style, Class<?> strategy, String prefix) {

	static NamingDeclaration of(MergedAnnotation<FlagNaming> naming) {
		return new NamingDeclaration(naming.getEnum("value", FlagNamingStyle.class), naming.getClass("strategy"),
				naming.getString("prefix"));
	}

	boolean hasStrategy() {
		return this.strategy != FlagNamingStrategy.class;
	}

}
