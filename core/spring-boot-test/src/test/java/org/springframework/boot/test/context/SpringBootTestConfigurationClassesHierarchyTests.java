/*
 * Copyright 2012-present the original author or authors.
 */

package org.springframework.boot.test.context;

import java.util.Arrays;
import java.util.LinkedHashSet;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import org.springframework.boot.SpringBootConfiguration;
import org.springframework.context.annotation.Configuration;
import org.springframework.test.context.BootstrapUtils;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.ContextHierarchy;
import org.springframework.test.context.MergedContextConfiguration;
import org.springframework.test.context.NestedTestConfiguration;
import org.springframework.test.context.NestedTestConfiguration.EnclosingConfiguration;
import org.springframework.test.context.support.AnnotationConfigContextLoader;
import org.springframework.test.context.support.DefaultTestContextBootstrapper;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for the configuration classes resolved by
 * {@link SpringBootTestContextBootstrapper} for test class hierarchies and enclosing
 * class hierarchies which declare {@code @SpringBootTest} or
 * {@code @ContextConfiguration} on multiple levels, including scenarios in which
 * configuration is overridden instead of inherited.
 * <p>
 * Each test verifies the <em>effective</em> configuration classes (i.e., the classes that
 * {@link org.springframework.boot.SpringApplication} loads, in order, after removing
 * duplicates) as well as the absence of duplicates in the
 * {@link MergedContextConfiguration} which serves as the context cache key.
 *
 * @author Sam Brannen
 */
class SpringBootTestConfigurationClassesHierarchyTests {

	@Test
	void nestedClassWithContextConfigurationOnEachLevel() {
		assertClasses(Enclosing.Inner.class, App.class, EnclosingConfig.class, InnerConfig.class);
	}

	@Test
	void subclassWithContextConfigurationOnEachLevel() {
		assertClasses(Sub.class, App.class, BaseConfig.class, SubConfig.class);
	}

	@Test
	void subclassSharesCacheKeyWithEquivalentFlatTestClass() {
		assertThat(buildMergedConfig(Sub.class)).isEqualTo(buildMergedConfig(Flat.class));
	}

	@Test
	void springBootTestDeclaredOnIntermediateClass() {
		assertClasses(Leaf.class, App.class, BaseConfig.class, LeafConfig.class);
	}

	@Test
	void springBootTestOverriddenInSubclass() {
		assertClasses(OverridingSub.class, OtherApp.class, BaseConfig.class, SubConfig.class);
	}

	@Test
	void defaultConfigurationIsNotDetectedForBareContextConfigurationOnSubclass() {
		assertClasses(BareSub.class, App.class, BaseConfig.class);
	}

	@Test
	void contextConfigurationWithInheritLocationsDisabled() {
		assertClasses(NonInheritingSub.class, App.class, SubConfig.class);
	}

	@Test
	void classRedeclaredInSubclassSharesCacheKeyWithEquivalentFlatTestClass() {
		assertClasses(RedeclaringSub.class, App.class, BaseConfig.class, SubConfig.class);
		assertThat(buildMergedConfig(RedeclaringSub.class)).isEqualTo(buildMergedConfig(Flat.class));
	}

	@Test
	void classesAreAddedForEachLevelWithCustomContextLoader() {
		MergedContextConfiguration mergedConfig = buildMergedConfig(CustomLoaderBareSub.class);
		assertThat(mergedConfig.getContextLoader()).isExactlyInstanceOf(AnnotationConfigContextLoader.class);
		assertThat(mergedConfig.getClasses()).containsExactly(App.class, BaseConfig.class, App.class);
	}

	@Test
	void contextHierarchyWithSpringBootTestOnSuperclass() {
		MergedContextConfiguration child = buildMergedConfig(HierarchySub.class);
		MergedContextConfiguration parent = child.getParent();
		assertThat(parent).isNotNull();
		assertClasses(parent, App.class, EnclosingConfig.class);
		assertClasses(child, App.class, InnerConfig.class);
	}

	@Test
	void contextHierarchyLevelMergedWithSuperclass() {
		MergedContextConfiguration child = buildMergedConfig(MergingHierarchySub.class);
		MergedContextConfiguration parent = child.getParent();
		assertThat(parent).isNotNull();
		assertClasses(parent, App.class, EnclosingConfig.class);
		assertClasses(child, App.class, BaseConfig.class, SubConfig.class);
	}

	@Test
	void contextHierarchyLevelWithInheritLocationsDisabled() {
		MergedContextConfiguration child = buildMergedConfig(NonInheritingHierarchySub.class);
		MergedContextConfiguration parent = child.getParent();
		assertThat(parent).isNotNull();
		assertClasses(parent, App.class, EnclosingConfig.class);
		assertClasses(child, App.class, SubConfig.class);
	}

	@Test
	void bareContextConfigurationWithInheritLocationsDisabled() {
		assertClasses(BareNonInheritingSub.class, App.class);
	}

	@Test
	void contextConfigurationWithInheritLocationsDisabledOnIntermediateClass() {
		assertClasses(NonInheritingLeaf.class, App.class, SubConfig.class, LeafConfig.class);
	}

	@Test
	void contextConfigurationWithInheritLocationsDisabledOnNestedClass() {
		assertClasses(Enclosing.NonInheritingInner.class, App.class, InnerConfig.class);
	}

	@Test
	void locationsAreNotInheritedWithInheritLocationsDisabled() {
		MergedContextConfiguration mergedConfig = buildMergedConfig(NonInheritingLocationsSub.class);
		assertClasses(mergedConfig, App.class, SubConfig.class);
		assertThat(mergedConfig.getLocations()).isEmpty();
	}

	@Test
	void springBootTestRedeclaredInNestedClass() {
		assertClasses(EnclosingWithoutContextConfiguration.RedeclaringInner.class, OtherApp.class);
	}

	@Test
	void springBootTestAndContextConfigurationRedeclaredInNestedClass() {
		assertClasses(Enclosing.RedeclaringInner.class, OtherApp.class, EnclosingConfig.class, InnerConfig.class);
	}

	@Test
	void defaultConfigurationIsNotDetectedForEnclosingClass() {
		assertClasses(EnclosingWithDefaultConfiguration.Inner.class, App.class);
	}

	@Test
	void nestedClassOverridesEnclosingConfigurationWithoutSpringBootTest() {
		assertThat(BootstrapUtils.resolveTestContextBootstrapper(Enclosing.BareOverridingInner.class))
			.isExactlyInstanceOf(DefaultTestContextBootstrapper.class);
	}

	@Test
	void nestedClassOverridesEnclosingConfigurationWithSpringBootTest() {
		assertClasses(Enclosing.OverridingInner.class, OtherApp.class);
	}

	@Test
	void nestedClassOverridesEnclosingConfigurationWithSpringBootTestAndContextConfiguration() {
		assertClasses(Enclosing.OverridingInnerWithContextConfiguration.class, OtherApp.class, InnerConfig.class);
	}

	@Test
	void nestedClassOverridesEnclosingDefaultConfiguration() {
		assertClasses(EnclosingWithDefaultConfiguration.OverridingInner.class, OtherApp.class);
	}

	@Test
	void nestedClassInheritsFromEnclosingClassWhichOverridesConfiguration() {
		assertClasses(Enclosing.OverridingInnerWithContextConfiguration.InheritingLeaf.class, OtherApp.class,
				InnerConfig.class, LeafConfig.class);
	}

	private static void assertClasses(Class<?> testClass, Class<?>... expected) {
		assertClasses(buildMergedConfig(testClass), expected);
	}

	private static void assertClasses(MergedContextConfiguration mergedConfig, Class<?>... expected) {
		Class<?>[] classes = mergedConfig.getClasses();
		assertThat(new LinkedHashSet<>(Arrays.asList(classes))).as("effective classes").containsExactly(expected);
		assertThat(classes).as("cache key classes").doesNotHaveDuplicates();
	}

	private static MergedContextConfiguration buildMergedConfig(Class<?> testClass) {
		return BootstrapUtils.resolveTestContextBootstrapper(testClass).buildMergedContextConfiguration();
	}

	@SpringBootTest(classes = App.class)
	@ContextConfiguration(classes = EnclosingConfig.class)
	static class Enclosing {

		@Nested
		@ContextConfiguration(classes = InnerConfig.class)
		class Inner {

		}

		@Nested
		@ContextConfiguration(classes = InnerConfig.class, inheritLocations = false)
		class NonInheritingInner {

		}

		@Nested
		@SpringBootTest(classes = OtherApp.class)
		@ContextConfiguration(classes = InnerConfig.class)
		class RedeclaringInner {

		}

		@Nested
		@NestedTestConfiguration(EnclosingConfiguration.OVERRIDE)
		class BareOverridingInner {

		}

		@Nested
		@NestedTestConfiguration(EnclosingConfiguration.OVERRIDE)
		@SpringBootTest(classes = OtherApp.class)
		class OverridingInner {

		}

		@Nested
		@NestedTestConfiguration(EnclosingConfiguration.OVERRIDE)
		@SpringBootTest(classes = OtherApp.class)
		@ContextConfiguration(classes = InnerConfig.class)
		class OverridingInnerWithContextConfiguration {

			@Nested
			@NestedTestConfiguration(EnclosingConfiguration.INHERIT)
			@ContextConfiguration(classes = LeafConfig.class)
			class InheritingLeaf {

			}

		}

	}

	@SpringBootTest(classes = App.class)
	static class EnclosingWithoutContextConfiguration {

		@Nested
		@SpringBootTest(classes = OtherApp.class)
		class RedeclaringInner {

		}

	}

	@SpringBootTest(classes = App.class)
	static class EnclosingWithDefaultConfiguration {

		@Nested
		class Inner {

		}

		@Nested
		@NestedTestConfiguration(EnclosingConfiguration.OVERRIDE)
		@SpringBootTest(classes = OtherApp.class)
		class OverridingInner {

		}

		@Configuration(proxyBeanMethods = false)
		static class DefaultConfig {

		}

	}

	@SpringBootTest(classes = App.class)
	@ContextConfiguration(classes = BaseConfig.class)
	static class Base {

	}

	@ContextConfiguration(classes = SubConfig.class)
	static class Sub extends Base {

	}

	@SpringBootTest(classes = App.class)
	@ContextConfiguration(classes = { BaseConfig.class, SubConfig.class })
	static class Flat {

	}

	@ContextConfiguration(classes = BaseConfig.class)
	static class ContextConfigurationOnlyBase {

	}

	@SpringBootTest(classes = App.class)
	static class Intermediate extends ContextConfigurationOnlyBase {

	}

	@ContextConfiguration(classes = LeafConfig.class)
	static class Leaf extends Intermediate {

	}

	@SpringBootTest(classes = OtherApp.class)
	@ContextConfiguration(classes = SubConfig.class)
	static class OverridingSub extends Base {

	}

	@ContextConfiguration
	static class BareSub extends Base {

		@Configuration(proxyBeanMethods = false)
		static class DefaultConfig {

		}

	}

	@ContextConfiguration(classes = SubConfig.class, inheritLocations = false)
	static class NonInheritingSub extends Base {

	}

	@SpringBootTest(classes = App.class)
	static class SpringBootTestOnlyBase {

	}

	@ContextHierarchy({ @ContextConfiguration(name = "parent", classes = EnclosingConfig.class),
			@ContextConfiguration(name = "child", classes = InnerConfig.class) })
	static class HierarchySub extends SpringBootTestOnlyBase {

	}

	@ContextConfiguration(classes = { BaseConfig.class, SubConfig.class })
	static class RedeclaringSub extends Base {

	}

	@SpringBootTest(classes = App.class)
	@ContextConfiguration(classes = BaseConfig.class, loader = AnnotationConfigContextLoader.class)
	static class CustomLoaderBase {

	}

	@ContextConfiguration
	static class CustomLoaderBareSub extends CustomLoaderBase {

		@Configuration(proxyBeanMethods = false)
		static class DefaultConfig {

		}

	}

	@ContextConfiguration(inheritLocations = false)
	static class BareNonInheritingSub extends Base {

		@Configuration(proxyBeanMethods = false)
		static class DefaultConfig {

		}

	}

	@SpringBootTest(classes = App.class)
	@ContextConfiguration(classes = SubConfig.class, inheritLocations = false)
	static class NonInheritingIntermediate extends ContextConfigurationOnlyBase {

	}

	@ContextConfiguration(classes = LeafConfig.class)
	static class NonInheritingLeaf extends NonInheritingIntermediate {

	}

	@SpringBootTest(classes = App.class)
	@ContextConfiguration(locations = "classpath:/base-context.xml")
	static class LocationsBase {

	}

	@ContextConfiguration(classes = SubConfig.class, inheritLocations = false)
	static class NonInheritingLocationsSub extends LocationsBase {

	}

	@SpringBootTest(classes = App.class)
	@ContextHierarchy({ @ContextConfiguration(name = "parent", classes = EnclosingConfig.class),
			@ContextConfiguration(name = "child", classes = BaseConfig.class) })
	static class HierarchyBase {

	}

	@ContextHierarchy(@ContextConfiguration(name = "child", classes = SubConfig.class))
	static class MergingHierarchySub extends HierarchyBase {

	}

	@ContextHierarchy(@ContextConfiguration(name = "child", classes = SubConfig.class, inheritLocations = false))
	static class NonInheritingHierarchySub extends HierarchyBase {

	}

	@SpringBootConfiguration
	static class App {

	}

	@SpringBootConfiguration
	static class OtherApp {

	}

	@Configuration(proxyBeanMethods = false)
	static class EnclosingConfig {

	}

	@Configuration(proxyBeanMethods = false)
	static class InnerConfig {

	}

	@Configuration(proxyBeanMethods = false)
	static class BaseConfig {

	}

	@Configuration(proxyBeanMethods = false)
	static class SubConfig {

	}

	@Configuration(proxyBeanMethods = false)
	static class LeafConfig {

	}

}
