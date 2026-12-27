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
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Stream;

import dev.openfeature.sdk.Client;
import dev.openfeature.sdk.OpenFeatureAPI;
import org.jspecify.annotations.Nullable;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.core.annotation.MergedAnnotation;
import org.springframework.util.Assert;

/**
 * Creates implementations of feature flag interfaces, as Spring AOP proxies, so that
 * advice (logging, metrics, caching) can be added to them through
 * {@link org.springframework.aop.framework.Advised} or by Spring's auto-proxying. Default
 * methods are called on the proxy, so the flag calls they make are advised too.
 *
 * <p>
 * The Spring modules use it to create the feature flag beans. Use it directly to test a
 * feature flag interface without an application context:
 *
 * <pre class="code">
 * OpenFeatureAPI api = OpenFeatureAPI.createIsolated();
 * api.setProviderAndWait(new InMemoryProvider(testFlags));
 *
 * CheckoutFlags flags = FeatureFlagsFactory.builder().api(api).build().create(CheckoutFlags.class);
 * </pre>
 *
 * <p>
 * Interfaces are validated when their proxy is created: {@link #create(Class)} fails with
 * {@link IllegalArgumentException} for an unsupported return type, a missing, conflicting
 * or invalid default, a parameter that can't be mapped to the evaluation context, a key a
 * naming strategy didn't supply, or a customizer that can't be resolved. Proxies are
 * thread-safe.
 *
 * @author Joe Chambers
 * @since 0.1.0
 */
public final class FeatureFlagsFactory {

	private final Function<@Nullable String, Client> clients;

	private final List<EvaluationContextCustomizer> customizers;

	private final FlagNamingStrategy naming;

	private final InstanceResolver instanceResolver;

	private final @Nullable DefaultExpressionResolver defaultExpressionResolver;

	private FeatureFlagsFactory(Builder builder) {
		this.clients = builder.clients;
		this.naming = builder.naming;
		this.customizers = builder.customizers.stream().map(FeatureFlagsFactory::limitToDomain).toList();
		List<Object> instances = new ArrayList<>(builder.customizers.stream().map(DomainCustomizer::unwrap).toList());
		instances.addAll(builder.instances);
		this.instanceResolver = (builder.instanceResolver != null) ? builder.instanceResolver
				: new DefaultInstanceResolver(instances);
		this.defaultExpressionResolver = builder.defaultExpressionResolver;
	}

	private static EvaluationContextCustomizer limitToDomain(EvaluationContextCustomizer customizer) {
		MergedAnnotation<FlagDomain> domain = MergedAnnotationLookup.get(DomainCustomizer.unwrap(customizer).getClass(),
				FlagDomain.class);
		return domain.isPresent() ? EvaluationContextCustomizer.forDomain(domain.getString("value"), customizer)
				: customizer;
	}

	/**
	 * Create a builder. Without further configuration, the factory evaluates flags with
	 * {@link OpenFeatureAPI#getInstance()}, derives keys in
	 * {@link FlagNamingStyle#KEBAB_CASE} and has no application-level customizers.
	 * @return a new builder
	 */
	public static Builder builder() {
		return new Builder();
	}

	/**
	 * Create an implementation of a feature flag interface. The interface usually extends
	 * {@link FeatureFlags}, the default marker interface for scanning, but doesn't have
	 * to: every abstract method of any interface is a flag.
	 * @param <T> the interface type
	 * @param type the interface
	 * @return the implementation
	 * @throws IllegalArgumentException if the interface is not a valid feature flag
	 * interface
	 */
	public <T> T create(Class<T> type) {
		InvocationHandler handler = invocationHandler(type);
		ProxyFactory proxyFactory = new ProxyFactory();
		proxyFactory.addInterface(type);
		proxyFactory.addAdvice(new FeatureFlagsMethodInterceptor(handler));
		return type.cast(proxyFactory.getProxy(type.getClassLoader()));
	}

	private InvocationHandler invocationHandler(Class<?> type) {
		Assert.notNull(type, "'type' must not be null");
		if (!type.isInterface() || type.isAnnotation()) {
			throw new IllegalArgumentException(type.getName() + " is not an interface");
		}
		if (type == FeatureFlags.class) {
			throw new IllegalArgumentException(type.getName() + " is a marker interface and has no flags");
		}
		String domain = domain(type);
		Client client = this.clients.apply(domain);
		NamingDeclaration typeNaming = MergedAnnotationLookup.findOnInterface(type, FlagNaming.class,
				NamingDeclaration::of);
		List<CustomizeDeclaration> typeCustomizations = MergedAnnotationLookup.hierarchy(type)
			.stream()
			.flatMap((element) -> MergedAnnotationLookup.getAll(element, CustomizeContext.class).stream())
			.map(CustomizeDeclaration::of)
			.toList();

		Map<Method, FlagMethodInvoker> flags = new HashMap<>();
		Map<Method, DefaultMethods.Invoker> defaultMethods = new HashMap<>();
		Map<String, String> flagTypes = new HashMap<>();
		for (Method method : type.getMethods()) {
			if (Modifier.isStatic(method.getModifiers()) || isObjectMethod(method)) {
				continue;
			}
			MergedAnnotation<FeatureFlag> featureFlag = MergedAnnotationLookup.get(method, FeatureFlag.class);
			if (method.isDefault() && !featureFlag.isPresent()) {
				defaultMethods.put(method, DefaultMethods.invoker(method));
				continue;
			}
			String key = flagKey(type, method, featureFlag, typeNaming);
			ResultType resultType = ResultType.of(method);
			String previous = flagTypes.putIfAbsent(key, resultType.flagType());
			if (previous != null && !previous.equals(resultType.flagType())) {
				throw new IllegalArgumentException("Flag method " + FlagMethodInvoker.describe(method)
						+ " evaluates flag '" + key + "' as a " + resultType.flagType()
						+ " flag, but another method evaluates it as a " + previous + " flag");
			}
			flags.put(method,
					new FlagMethodInvoker(type, method, key, domain, client, resultType,
							FlagDefaults.of(method, featureFlag, resultType, this.defaultExpressionResolver),
							ContextBuilder.forMethod(method), customizers(method, typeCustomizations)));
		}
		String description = "FeatureFlags proxy for " + type.getName()
				+ ((domain != null) ? " (domain " + domain + ")" : " (default domain)");
		return new FeatureFlagsInvocationHandler(description, Map.copyOf(flags), Map.copyOf(defaultMethods));
	}

	private static @Nullable String domain(Class<?> type) {
		String domain = MergedAnnotationLookup.findOnInterface(type, FlagDomain.class,
				(annotation) -> annotation.getString("value"));
		if (domain != null && domain.isBlank()) {
			throw new IllegalArgumentException("@FlagDomain on " + type.getName() + " must name a domain");
		}
		return domain;
	}

	private static boolean isObjectMethod(Method method) {
		return switch (method.getName()) {
			case "equals" -> method.getParameterCount() == 1 && method.getParameterTypes()[0] == Object.class;
			case "hashCode", "toString" -> method.getParameterCount() == 0;
			default -> false;
		};
	}

	private String flagKey(Class<?> type, Method method, MergedAnnotation<FeatureFlag> featureFlag,
			@Nullable NamingDeclaration typeNaming) {
		String explicitKey = featureFlag.isPresent() ? featureFlag.getString("value") : "";
		if (!explicitKey.isBlank()) {
			return explicitKey;
		}
		MergedAnnotation<FlagNaming> methodNaming = MergedAnnotationLookup.get(method, FlagNaming.class);
		NamingDeclaration naming = methodNaming.isPresent() ? NamingDeclaration.of(methodNaming) : typeNaming;
		FlagNamingStrategy strategy = (naming != null) ? strategy(naming) : this.naming;
		String key = strategy.flagKey(new FlagMethod(type, method));
		if (key == null || key.isBlank()) {
			throw new IllegalArgumentException("Flag method " + FlagMethodInvoker.describe(method)
					+ ": naming strategy " + strategy + " returned no key; it must return a key with text");
		}
		return key;
	}

	private FlagNamingStrategy strategy(NamingDeclaration naming) {
		FlagNamingStrategy strategy = naming.style();
		if (naming.hasStrategy()) {
			strategy = (FlagNamingStrategy) this.instanceResolver.resolve(naming.strategy(), null);
		}
		return strategy.withPrefix(naming.prefix());
	}

	private List<EvaluationContextCustomizer> customizers(Method method,
			List<CustomizeDeclaration> typeCustomizations) {
		List<CustomizeDeclaration> methodCustomizations = MergedAnnotationLookup.getAll(method, CustomizeContext.class)
			.stream()
			.map(CustomizeDeclaration::of)
			.toList();
		boolean inherit = methodCustomizations.stream().allMatch(CustomizeDeclaration::inherit);
		boolean excludeGlobal = Stream.concat(typeCustomizations.stream(), methodCustomizations.stream())
			.anyMatch(CustomizeDeclaration::excludeGlobal);
		List<EvaluationContextCustomizer> chain = new ArrayList<>();
		if (!excludeGlobal) {
			chain.addAll(this.customizers);
		}
		if (inherit) {
			typeCustomizations.forEach((customization) -> chain.addAll(resolve(method, customization)));
		}
		methodCustomizations.forEach((customization) -> chain.addAll(resolve(method, customization)));
		return distinctKeepingLast(chain);
	}

	private List<EvaluationContextCustomizer> resolve(Method method, CustomizeDeclaration customization) {
		List<Class<?>> types = customization.customizers();
		String beanName = customization.beanName().isBlank() ? null : customization.beanName();
		if (beanName != null && types.size() != 1) {
			throw new IllegalArgumentException("Flag method " + FlagMethodInvoker.describe(method)
					+ ": @CustomizeContext(beanName) needs exactly one customizer class");
		}
		List<EvaluationContextCustomizer> resolved = new ArrayList<>();
		for (Class<?> type : types) {
			resolved.add((EvaluationContextCustomizer) this.instanceResolver.resolve(type, beanName));
		}
		return resolved;
	}

	// A customizer declared at several levels runs once, at the narrowest one.
	private static List<EvaluationContextCustomizer> distinctKeepingLast(List<EvaluationContextCustomizer> chain) {
		Set<EvaluationContextCustomizer> seen = Collections.newSetFromMap(new IdentityHashMap<>());
		List<EvaluationContextCustomizer> distinct = new ArrayList<>();
		for (int i = chain.size() - 1; i >= 0; i--) {
			if (seen.add(DomainCustomizer.unwrap(chain.get(i)))) {
				distinct.add(0, chain.get(i));
			}
		}
		return List.copyOf(distinct);
	}

	/**
	 * Builder for a {@link FeatureFlagsFactory}.
	 */
	public static final class Builder {

		private Function<@Nullable String, Client> clients = Builder::globalClient;

		private final List<EvaluationContextCustomizer> customizers = new ArrayList<>();

		private final List<Object> instances = new ArrayList<>();

		private FlagNamingStrategy naming = FlagNamingStyle.KEBAB_CASE;

		private @Nullable InstanceResolver instanceResolver;

		private @Nullable DefaultExpressionResolver defaultExpressionResolver;

		private Builder() {
		}

		private static Client globalClient(@Nullable String domain) {
			OpenFeatureAPI api = OpenFeatureAPI.getInstance();
			return (domain != null) ? api.getClient(domain) : api.getClient();
		}

		/**
		 * Evaluate flags with clients of this API, one per {@link FlagDomain}.
		 * @param api the OpenFeature API
		 * @return this builder
		 */
		public Builder api(OpenFeatureAPI api) {
			Assert.notNull(api, "'api' must not be null");
			this.clients = (domain) -> (domain != null) ? api.getClient(domain) : api.getClient();
			return this;
		}

		/**
		 * Evaluate the flags of every interface with one client, whatever its
		 * {@link FlagDomain}. Useful in tests.
		 * @param client the client
		 * @return this builder
		 */
		public Builder client(Client client) {
			Assert.notNull(client, "'client' must not be null");
			this.clients = (domain) -> client;
			return this;
		}

		/**
		 * Evaluate flags with the client this function returns for an interface's domain
		 * ({@code null} for the default provider).
		 * @param clients the function returning the client for a domain
		 * @return this builder
		 */
		public Builder clients(Function<@Nullable String, Client> clients) {
			Assert.notNull(clients, "'clients' must not be null");
			this.clients = clients;
			return this;
		}

		/**
		 * Add an application-level customizer, which runs for every flag before the
		 * interface- and method-level ones. Customizers run in the order they are added;
		 * one whose class is annotated with {@link FlagDomain} runs only for flags of
		 * that domain. It is also used for {@link CustomizeContext} declarations of its
		 * class.
		 * @param customizer the customizer
		 * @return this builder
		 */
		public Builder customizer(EvaluationContextCustomizer customizer) {
			Assert.notNull(customizer, "'customizer' must not be null");
			this.customizers.add(customizer);
			return this;
		}

		/**
		 * Register an instance to use for {@link CustomizeContext} classes and
		 * {@link FlagNaming#strategy()} classes of its type, instead of creating one.
		 * Ignored if an {@link #instanceResolver(InstanceResolver)} is set.
		 * @param instance the instance
		 * @return this builder
		 */
		public Builder instance(Object instance) {
			Assert.notNull(instance, "'instance' must not be null");
			this.instances.add(instance);
			return this;
		}

		/**
		 * Resolve {@link CustomizeContext} and {@link FlagNaming#strategy()} classes with
		 * this resolver instead of registered instances and no-argument constructors.
		 * @param instanceResolver the resolver
		 * @return this builder
		 */
		public Builder instanceResolver(InstanceResolver instanceResolver) {
			Assert.notNull(instanceResolver, "'instanceResolver' must not be null");
			this.instanceResolver = instanceResolver;
			return this;
		}

		/**
		 * Resolve {@link FeatureFlag#defaultExpression()} values with this resolver.
		 * Without one, declaring a {@code defaultExpression} fails. The Spring modules
		 * set one that resolves property placeholders and SpEL expressions.
		 * @param defaultExpressionResolver the resolver
		 * @return this builder
		 */
		public Builder defaultExpressionResolver(DefaultExpressionResolver defaultExpressionResolver) {
			Assert.notNull(defaultExpressionResolver, "'defaultExpressionResolver' must not be null");
			this.defaultExpressionResolver = defaultExpressionResolver;
			return this;
		}

		/**
		 * Set the application-level naming strategy, used for methods and interfaces
		 * without {@link FlagNaming}. Defaults to {@link FlagNamingStyle#KEBAB_CASE}.
		 * @param naming the naming strategy, for example a {@link FlagNamingStyle}
		 * @return this builder
		 */
		public Builder naming(FlagNamingStrategy naming) {
			Assert.notNull(naming, "'naming' must not be null");
			this.naming = naming;
			return this;
		}

		/**
		 * Build the factory.
		 * @return the factory
		 */
		public FeatureFlagsFactory build() {
			return new FeatureFlagsFactory(this);
		}

	}

}
