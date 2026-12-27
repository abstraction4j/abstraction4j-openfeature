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

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.IntFunction;

/**
 * Runs calls from several threads at once, for concurrency tests.
 */
final class Concurrently {

	static final int THREADS = 8;

	private Concurrently() {
	}

	/**
	 * Run {@code calls} calls on a pool of {@link #THREADS} threads, all released at
	 * once. The pool is smaller than the number of calls, so threads are reused, as in a
	 * server, and thread-bound state left behind by one call would show up in the next.
	 * @param <T> the result type
	 * @param calls the number of calls
	 * @param call the call, given its index
	 * @return the results, in call order
	 * @throws Exception if a call fails or the calls take too long
	 */
	static <T> List<T> run(int calls, IntFunction<T> call) throws Exception {
		ExecutorService executor = Executors.newFixedThreadPool(THREADS);
		try {
			CountDownLatch start = new CountDownLatch(1);
			List<Future<T>> futures = new ArrayList<>(calls);
			for (int i = 0; i < calls; i++) {
				int index = i;
				futures.add(executor.submit(() -> {
					start.await();
					return call.apply(index);
				}));
			}
			start.countDown();
			List<T> results = new ArrayList<>(calls);
			for (Future<T> future : futures) {
				results.add(future.get(30, TimeUnit.SECONDS));
			}
			return results;
		}
		finally {
			executor.shutdownNow();
		}
	}

}
