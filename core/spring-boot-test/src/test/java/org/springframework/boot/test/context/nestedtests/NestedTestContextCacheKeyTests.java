/*
 * Copyright 2012-present the original author or authors.
 */

package org.springframework.boot.test.context.nestedtests;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Configuration;
import org.springframework.test.context.BootstrapUtils;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.ContextHierarchy;
import org.springframework.test.context.MergedContextConfiguration;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests which verify that configuration classes declared via
 * {@link SpringBootTest @SpringBootTest} are contributed exactly once, independent of the
 * depth of the test class hierarchy or enclosing class hierarchy.
 * <p>
 * This applies to subclasses and {@code @Nested} test classes which do not declare
 * {@code @ContextConfiguration}, for which Spring Framework 7.1 resolves default
 * configuration for every level of the hierarchy (see gh-52905), as well as to
 * hierarchies which declare {@code @ContextConfiguration} on multiple levels, which is
 * independent of Spring Framework 7.1.
 *
 * @author Sam Brannen
 */
class NestedTestContextCacheKeyTests {

	@Test
	void nestedClassSharesCacheKeyWithEnclosingClassForExplicitClasses() {
		assertSameCacheKey(ExplicitClasses.class, ExplicitClasses.NestedTests.class,
				ExplicitClasses.NestedTests.DoubleNestedTests.class);
	}

	@Test
	void nestedClassSharesCacheKeyWithEnclosingClassForExplicitNestedConfigurationClass() {
		// The class declared via @SpringBootTest(classes = ...) is itself the static
		// nested @Configuration class of the enclosing test class, so it is also a
		// candidate for default configuration detection within the enclosing class
		// hierarchy.
		assertSameCacheKey(ExplicitNestedConfigurationClass.class, ExplicitNestedConfigurationClass.NestedTests.class);
	}

	@Test
	void nestedClassSharesCacheKeyWithEnclosingClassForDetectedConfiguration() {
		// No classes are declared explicitly, so the configuration class must be detected
		// within the enclosing class hierarchy.
		assertSameCacheKey(DetectedConfiguration.class, DetectedConfiguration.NestedTests.class);
	}

	@Test
	void subclassSharesCacheKeyWithSuperclassForExplicitClasses() {
		assertSameCacheKey(ExplicitClassesOnSuperclass.class, SubExplicitClassesOnSuperclass.class);
	}

	@Test
	void classesDeclaredViaSpringBootTestAreNotDuplicatedAcrossContextConfigurationLevels() {
		MergedContextConfiguration enclosingConfig = buildMergedContextConfiguration(WithContextConfiguration.class);
		MergedContextConfiguration nestedConfig = buildMergedContextConfiguration(
				WithContextConfiguration.NestedTests.class);

		assertThat(enclosingConfig.getClasses()).containsExactly(AppConfiguration.class, EnclosingConfig.class);
		// Previously: [AppConfiguration, EnclosingConfig, AppConfiguration, NestedConfig]
		assertThat(nestedConfig.getClasses()).doesNotHaveDuplicates()
			.containsExactly(AppConfiguration.class, EnclosingConfig.class, NestedConfig.class);
	}

	/**
	 * {@code @SpringBootTest} is declared on a superclass which does not declare
	 * {@code @ContextConfiguration}, so that superclass contributes no level to the list
	 * of context configuration attributes and is never seen per-level. The declared
	 * classes must nonetheless be contributed, exactly once.
	 */
	@Test
	void classesDeclaredViaSpringBootTestOnSuperclassAreContributedExactlyOnce() {
		MergedContextConfiguration mergedConfig = buildMergedContextConfiguration(ContextConfigurationOnSubclass.class);

		assertThat(mergedConfig.getClasses()).doesNotHaveDuplicates()
			.contains(AppConfiguration.class)
			.contains(EnclosingConfig.class);
	}

	/**
	 * {@code @SpringBootTest} is declared on a superclass which declares neither
	 * {@code @ContextConfiguration} nor {@code @ContextHierarchy}, so it contributes no
	 * level of its own and is covered by the level which declares the hierarchy. The
	 * declared classes must be contributed to each level in the context hierarchy,
	 * exactly once per level.
	 */
	@Test
	void classesDeclaredViaSpringBootTestOnSuperclassAreContributedToEachContextHierarchyLevel() {
		MergedContextConfiguration childConfig = buildMergedContextConfiguration(ContextHierarchyOnSubclass.class);
		MergedContextConfiguration parentConfig = childConfig.getParent();

		assertThat(parentConfig).isNotNull();
		assertThat(parentConfig.getClasses()).doesNotHaveDuplicates()
			.containsExactly(AppConfiguration.class, EnclosingConfig.class);
		assertThat(childConfig.getClasses()).doesNotHaveDuplicates()
			.containsExactly(AppConfiguration.class, NestedConfig.class);
	}

	private void assertSameCacheKey(Class<?> enclosingClass, Class<?>... nestedClasses) {
		MergedContextConfiguration enclosingConfig = buildMergedContextConfiguration(enclosingClass);
		assertThat(enclosingConfig.getClasses()).as("configuration classes for %s", enclosingClass.getSimpleName())
			.doesNotHaveDuplicates();
		for (Class<?> nestedClass : nestedClasses) {
			MergedContextConfiguration nestedConfig = buildMergedContextConfiguration(nestedClass);
			assertThat(nestedConfig.getClasses()).as("configuration classes for %s", nestedClass.getSimpleName())
				.doesNotHaveDuplicates()
				.containsExactly(enclosingConfig.getClasses());
			// MergedContextConfiguration is the application context cache key.
			assertThat(nestedConfig).as("cache key for %s", nestedClass.getSimpleName()).isEqualTo(enclosingConfig);
		}
	}

	private MergedContextConfiguration buildMergedContextConfiguration(Class<?> testClass) {
		return BootstrapUtils.resolveTestContextBootstrapper(testClass).buildMergedContextConfiguration();
	}

	@SpringBootTest(classes = AppConfiguration.class)
	static class ExplicitClasses {

		@Nested
		class NestedTests {

			@Nested
			class DoubleNestedTests {

			}

		}

	}

	@SpringBootTest(classes = ExplicitNestedConfigurationClass.Config.class)
	static class ExplicitNestedConfigurationClass {

		@Nested
		class NestedTests {

		}

		@SpringBootConfiguration
		static class Config {

		}

	}

	@SpringBootTest
	static class DetectedConfiguration {

		@Nested
		class NestedTests {

		}

		@SpringBootConfiguration
		static class Config {

		}

	}

	@SpringBootTest(classes = AppConfiguration.class)
	static class ExplicitClassesOnSuperclass {

	}

	static class SubExplicitClassesOnSuperclass extends ExplicitClassesOnSuperclass {

	}

	@SpringBootTest(classes = AppConfiguration.class)
	@ContextConfiguration(classes = EnclosingConfig.class)
	static class WithContextConfiguration {

		@Nested
		@ContextConfiguration(classes = NestedConfig.class)
		class NestedTests {

		}

	}

	@SpringBootTest(classes = AppConfiguration.class)
	static class SpringBootTestOnSuperclass {

	}

	@ContextConfiguration(classes = EnclosingConfig.class)
	static class ContextConfigurationOnSubclass extends SpringBootTestOnSuperclass {

	}

	@ContextHierarchy({ @ContextConfiguration(name = "parent", classes = EnclosingConfig.class),
			@ContextConfiguration(name = "child", classes = NestedConfig.class) })
	static class ContextHierarchyOnSubclass extends SpringBootTestOnSuperclass {

	}

	@SpringBootConfiguration
	static class AppConfiguration {

	}

	@Configuration(proxyBeanMethods = false)
	static class EnclosingConfig {

	}

	@Configuration(proxyBeanMethods = false)
	static class NestedConfig {

	}

}
