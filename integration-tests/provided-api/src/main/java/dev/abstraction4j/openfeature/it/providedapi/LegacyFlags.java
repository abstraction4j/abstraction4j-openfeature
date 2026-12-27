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

package dev.abstraction4j.openfeature.it.providedapi;

import dev.abstraction4j.openfeature.core.FeatureFlags;
import dev.abstraction4j.openfeature.core.FlagDomain;

/**
 * Flags of a domain whose provider another library registered.
 *
 * @author Joe Chambers
 */
@FlagDomain("legacy")
public interface LegacyFlags extends FeatureFlags {

	/**
	 * Flag {@code monthly-report}.
	 * @return whether the monthly report is on
	 */
	boolean monthlyReport();

}
