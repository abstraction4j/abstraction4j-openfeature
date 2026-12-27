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

import java.lang.reflect.InvocationHandler;

import org.aopalliance.intercept.MethodInterceptor;
import org.aopalliance.intercept.MethodInvocation;
import org.jspecify.annotations.Nullable;
import org.springframework.aop.ProxyMethodInvocation;

/**
 * The last interceptor of a feature flag proxy: hands the call to the
 * {@link FeatureFlagsInvocationHandler}, which evaluates the flag. There is no target, so
 * it never proceeds. Advice added to the proxy runs before it.
 *
 * @author Joe Chambers
 */
class FeatureFlagsMethodInterceptor implements MethodInterceptor {

	private final InvocationHandler handler;

	FeatureFlagsMethodInterceptor(InvocationHandler handler) {
		this.handler = handler;
	}

	@Override
	public @Nullable Object invoke(MethodInvocation invocation) throws Throwable {
		// Default methods are called on the proxy, so that calls they make to other
		// methods go through the advice too.
		Object proxy = ((ProxyMethodInvocation) invocation).getProxy();
		return this.handler.invoke(proxy, invocation.getMethod(), invocation.getArguments());
	}

}
