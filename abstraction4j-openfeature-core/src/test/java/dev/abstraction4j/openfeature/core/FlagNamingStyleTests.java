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

import java.util.List;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class FlagNamingStyleTests {

	@ParameterizedTest
	@CsvSource(delimiter = '|', textBlock = """
			bannerText    | banner,Text
			newUIFlowV2   | new,UI,Flow,V2
			oauth2Login   | oauth2,Login
			HTTPServer    | HTTP,Server
			getURL        | get,URL
			a             | a
			Banner        | Banner
			UI2Flow       | UI2,Flow
			flow_v2$beta  | flow,v2,beta
			""")
	void split_splitsWords(String name, String words) {
		List<String> split = FlagNamingStyle.split(name);

		assertThat(split).containsExactly(words.split(","));
	}

	@ParameterizedTest
	@CsvSource(delimiter = '|', textBlock = """
			METHOD_NAME          | bannerText  | newUIFlowV2
			KEBAB_CASE           | banner-text | new-ui-flow-v2
			SCREAMING_KEBAB_CASE | BANNER-TEXT | NEW-UI-FLOW-V2
			SNAKE_CASE           | banner_text | new_ui_flow_v2
			SCREAMING_SNAKE_CASE | BANNER_TEXT | NEW_UI_FLOW_V2
			DOT_CASE             | banner.text | new.ui.flow.v2
			SCREAMING_DOT_CASE   | BANNER.TEXT | NEW.UI.FLOW.V2
			PASCAL_CASE          | BannerText  | NewUiFlowV2
			""")
	void apply_convertsName(FlagNamingStyle style, String bannerText, String newUIFlowV2) {
		assertThat(style.apply("bannerText")).isEqualTo(bannerText);
		assertThat(style.apply("newUIFlowV2")).isEqualTo(newUIFlowV2);
	}

	@ParameterizedTest
	@CsvSource({ "KEBAB_CASE", "PASCAL_CASE" })
	void apply_nameWithoutWords_returnsName(FlagNamingStyle style) {
		assertThat(style.apply("__")).isEqualTo("__");
	}

}
