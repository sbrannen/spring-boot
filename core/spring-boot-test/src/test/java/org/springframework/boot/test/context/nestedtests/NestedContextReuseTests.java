/*
 * Copyright 2012-present the original author or authors.
 */

package org.springframework.boot.test.context.nestedtests;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end reproduction of spring-boot#52905: a {@code @Nested} test class within a
 * {@code @SpringBootTest(classes = ...)} test class reuses the enclosing context.
 *
 * @author Sam Brannen
 */
@SpringBootTest(classes = NestedContextReuseTests.App.class)
class NestedContextReuseTests {

	static @Nullable ApplicationContext enclosingContext;

	@Autowired
	ApplicationContext context;

	@Test
	void recordEnclosingContext() {
		enclosingContext = this.context;
	}

	@Nested
	class Inner {

		@Autowired
		ApplicationContext innerContext;

		@Test
		void reusesTheEnclosingContext() {
			assertThat(this.innerContext).isSameAs(enclosingContext);
		}

	}

	@SpringBootConfiguration
	static class App {

	}

}
