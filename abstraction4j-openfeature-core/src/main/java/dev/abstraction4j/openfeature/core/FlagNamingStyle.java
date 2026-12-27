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

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;

/**
 * Built-in {@link FlagNamingStrategy naming strategies}, which split the method name into
 * words and join them again.
 *
 * <p>
 * Words are split at a change from a lower-case letter or digit to a capital, and before
 * the last capital of a run of capitals that is followed by a lower-case letter. Digits
 * stay with the word before them, and underscores and dollar signs separate words. So
 * {@code newUIFlowV2} is {@code new}, {@code UI}, {@code Flow} and {@code V2}, and
 * {@code oauth2Login} is {@code oauth2} and {@code Login}.
 *
 * <p>
 * Each style that separates words also has a {@code SCREAMING_} form, in upper case.
 * Styles without a separator have none, because upper-casing them would lose the word
 * boundaries.
 *
 * @author Joe Chambers
 * @since 0.1.0
 */
public enum FlagNamingStyle implements FlagNamingStrategy {

	/**
	 * The method name, unchanged: {@code newUIFlowV2}.
	 */
	METHOD_NAME(null),

	/**
	 * Lower-case words joined with hyphens: {@code new-ui-flow-v2}.
	 */
	KEBAB_CASE((words) -> join(words, "-", FlagNamingStyle::lower)),

	/**
	 * Upper-case words joined with hyphens: {@code NEW-UI-FLOW-V2}.
	 */
	SCREAMING_KEBAB_CASE((words) -> join(words, "-", FlagNamingStyle::upper)),

	/**
	 * Lower-case words joined with underscores: {@code new_ui_flow_v2}.
	 */
	SNAKE_CASE((words) -> join(words, "_", FlagNamingStyle::lower)),

	/**
	 * Upper-case words joined with underscores: {@code NEW_UI_FLOW_V2}.
	 */
	SCREAMING_SNAKE_CASE((words) -> join(words, "_", FlagNamingStyle::upper)),

	/**
	 * Lower-case words joined with dots: {@code new.ui.flow.v2}.
	 */
	DOT_CASE((words) -> join(words, ".", FlagNamingStyle::lower)),

	/**
	 * Upper-case words joined with dots: {@code NEW.UI.FLOW.V2}.
	 */
	SCREAMING_DOT_CASE((words) -> join(words, ".", FlagNamingStyle::upper)),

	/**
	 * Capitalized words joined together: {@code NewUiFlowV2}.
	 */
	PASCAL_CASE((words) -> join(words, "", FlagNamingStyle::capitalize));

	private final @Nullable Function<List<String>, String> joiner;

	FlagNamingStyle(@Nullable Function<List<String>, String> joiner) {
		this.joiner = joiner;
	}

	@Override
	public String flagKey(FlagMethod method) {
		return apply(method.method().getName());
	}

	/**
	 * Apply this style to a name.
	 * @param name a method name
	 * @return the name in this style
	 */
	public String apply(String name) {
		if (this.joiner == null) {
			return name;
		}
		List<String> words = split(name);
		return words.isEmpty() ? name : this.joiner.apply(words);
	}

	/**
	 * Split a method name into words.
	 * @param name the name
	 * @return the words, in order
	 */
	static List<String> split(String name) {
		List<String> words = new ArrayList<>();
		StringBuilder word = new StringBuilder();
		for (int i = 0; i < name.length(); i++) {
			char c = name.charAt(i);
			if (c == '_' || c == '$') {
				flush(word, words);
				continue;
			}
			if (!word.isEmpty() && Character.isUpperCase(c) && startsWord(name, i)) {
				flush(word, words);
			}
			word.append(c);
		}
		flush(word, words);
		return words;
	}

	private static boolean startsWord(String name, int index) {
		char previous = name.charAt(index - 1);
		if (Character.isLowerCase(previous) || Character.isDigit(previous)) {
			return true;
		}
		// The last capital of a run starts the next word: "UIFlow" is "UI" and "Flow".
		return Character.isUpperCase(previous) && index + 1 < name.length()
				&& Character.isLowerCase(name.charAt(index + 1));
	}

	private static void flush(StringBuilder word, List<String> words) {
		if (!word.isEmpty()) {
			words.add(word.toString());
			word.setLength(0);
		}
	}

	private static String join(List<String> words, String separator, Function<String, String> mapper) {
		return words.stream().map(mapper).collect(Collectors.joining(separator));
	}

	private static String lower(String word) {
		return word.toLowerCase(Locale.ROOT);
	}

	private static String upper(String word) {
		return word.toUpperCase(Locale.ROOT);
	}

	private static String capitalize(String word) {
		return word.substring(0, 1).toUpperCase(Locale.ROOT) + word.substring(1).toLowerCase(Locale.ROOT);
	}

}
