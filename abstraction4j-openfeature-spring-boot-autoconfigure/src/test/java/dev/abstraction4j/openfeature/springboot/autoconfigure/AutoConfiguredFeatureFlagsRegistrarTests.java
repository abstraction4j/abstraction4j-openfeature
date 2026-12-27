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

package dev.abstraction4j.openfeature.springboot.autoconfigure;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.core.type.AnnotationMetadata;

import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

class AutoConfiguredFeatureFlagsRegistrarTests {

	@Test
	void registerBeanDefinitions_withoutBeanFactory_fails() {
		AutoConfiguredFeatureFlagsRegistrar registrar = new AutoConfiguredFeatureFlagsRegistrar();

		assertThatIllegalStateException()
			.isThrownBy(() -> registrar.registerBeanDefinitions(AnnotationMetadata.introspect(Object.class),
					new DefaultListableBeanFactory()))
			.withMessage("BeanFactory has not been set");
	}

}
