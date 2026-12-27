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

package dev.abstraction4j.openfeature.spring;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

import dev.openfeature.sdk.OpenFeatureAPI;
import dev.openfeature.sdk.providers.memory.Flag;
import dev.openfeature.sdk.providers.memory.InMemoryProvider;
import org.aopalliance.intercept.MethodInterceptor;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.aop.framework.Advised;
import org.springframework.aop.support.AopUtils;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.EnableAspectJAutoProxy;

import dev.abstraction4j.openfeature.spring.advice.AdvisedFlags;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Feature flag beans are Spring AOP proxies, so advice can be added to them.
 */
class FeatureFlagsAdviceTests {

	private static final AtomicInteger evaluations = new AtomicInteger();

	private static final List<String> logged = new CopyOnWriteArrayList<>();

	private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
		.withUserConfiguration(FlagsConfiguration.class);

	@BeforeEach
	void setUp() {
		evaluations.set(0);
		logged.clear();
	}

	@Test
	void featureFlagBean_isSpringAopProxy() {
		this.contextRunner.run((context) -> {
			AdvisedFlags flags = context.getBean(AdvisedFlags.class);

			assertThat(AopUtils.isAopProxy(flags)).isTrue();
			assertThat(flags).isInstanceOf(Advised.class);
			assertThat(flags.maxItems("alice")).isEqualTo(50);
		});
	}

	@Test
	void adviceAddedInCode_runsAroundEvaluation() {
		this.contextRunner.run((context) -> {
			AdvisedFlags flags = context.getBean(AdvisedFlags.class);
			((Advised) flags).addAdvice(0, (MethodInterceptor) (invocation) -> {
				logged.add("before " + invocation.getMethod().getName());
				return invocation.proceed();
			});

			int maxItems = flags.maxItems("alice");

			assertThat(maxItems).isEqualTo(50);
			assertThat(logged).containsExactly("before maxItems");
		});
	}

	@Test
	void adviceAddedInCode_appliesToCallsFromDefaultMethods() {
		this.contextRunner.run((context) -> {
			AdvisedFlags flags = context.getBean(AdvisedFlags.class);
			((Advised) flags).addAdvice(0, (MethodInterceptor) (invocation) -> {
				logged.add(invocation.getMethod().getName());
				return invocation.proceed();
			});

			int twice = flags.twiceMaxItems("alice");

			assertThat(twice).isEqualTo(100);
			assertThat(logged).containsExactly("twiceMaxItems", "maxItems");
		});
	}

	@Test
	void aspect_runsAroundEvaluation() {
		this.contextRunner.withUserConfiguration(AspectConfiguration.class).run((context) -> {
			AdvisedFlags flags = context.getBean(AdvisedFlags.class);

			int maxItems = flags.maxItems("alice");

			assertThat(maxItems).isEqualTo(50);
			assertThat(logged).containsExactly("aspect maxItems");
			// Auto-proxying wraps the feature flag proxy in a proxy of its own.
			assertThat(proxyLayers(flags)).isEqualTo(2);
		});
	}

	@Test
	void cacheable_cachesEvaluations() {
		this.contextRunner.withUserConfiguration(CachingConfiguration.class).run((context) -> {
			AdvisedFlags flags = context.getBean(AdvisedFlags.class);

			flags.cachedMaxItems("alice");
			flags.cachedMaxItems("alice");
			int cached = flags.cachedMaxItems("alice");

			assertThat(cached).isEqualTo(50);
			assertThat(evaluations).hasValue(1);
			assertThat(proxyLayers(flags)).isEqualTo(2);
		});
	}

	// How many Spring AOP proxies wrap each other, the outermost first.
	private static int proxyLayers(Object bean) throws Exception {
		int layers = 0;
		Object current = bean;
		while (current instanceof Advised advised) {
			layers++;
			current = advised.getTargetSource().getTarget();
		}
		return layers;
	}

	@Configuration(proxyBeanMethods = false)
	@EnableFeatureFlags(basePackageClasses = AdvisedFlags.class)
	static class FlagsConfiguration {

		@Bean
		OpenFeatureAPI openFeatureAPI() {
			return OpenFeatureAPI.createIsolated();
		}

		@Bean
		InMemoryProvider provider() {
			Flag<Integer> maxItems = Flag.<Integer>builder()
				.variant("many", 50)
				.defaultVariant("many")
				.contextEvaluator((flag, context) -> (evaluations.incrementAndGet() > 0) ? 50 : 0)
				.build();
			return new InMemoryProvider(Map.of("max-items", maxItems));
		}

	}

	@Configuration(proxyBeanMethods = false)
	@EnableAspectJAutoProxy
	static class AspectConfiguration {

		@Bean
		LoggingAspect loggingAspect() {
			return new LoggingAspect();
		}

	}

	@Aspect
	static class LoggingAspect {

		@Around("execution(* dev.abstraction4j.openfeature.spring.advice.AdvisedFlags.maxItems(..))")
		Object log(ProceedingJoinPoint joinPoint) throws Throwable {
			logged.add("aspect " + joinPoint.getSignature().getName());
			return joinPoint.proceed();
		}

	}

	@Configuration(proxyBeanMethods = false)
	@EnableCaching
	static class CachingConfiguration {

		@Bean
		CacheManager cacheManager() {
			return new ConcurrentMapCacheManager("maxItems");
		}

	}

}
