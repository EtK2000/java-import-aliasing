package com.etk2000.jia.gradle;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.gradle.api.Project;
import org.gradle.api.artifacts.Configuration;
import org.gradle.api.artifacts.Dependency;
import org.gradle.api.plugins.JavaBasePlugin;
import org.gradle.api.plugins.JavaPlugin;
import org.gradle.api.tasks.SourceSetContainer;
import org.gradle.api.tasks.compile.JavaCompile;
import org.gradle.testfixtures.ProjectBuilder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Properties;

class ImportAliasGradlePluginTest {
	private static final String COMPILER_CONFIGURATION = "importAliasCompiler";
	private static final String ANDROID_BASE_PLUGIN = "com.android.base";
	private static final String ANNOTATIONS_ARTIFACT = "java-import-aliasing-annotations";
	private static final String JAVAC_ARTIFACT = "java-import-aliasing-javac";

	private static final List<String> ADD_EXPORTS = List.of(
			"--add-exports=jdk.compiler/com.sun.tools.javac.api=ALL-UNNAMED",
			"--add-exports=jdk.compiler/com.sun.tools.javac.tree=ALL-UNNAMED",
			"--add-exports=jdk.compiler/com.sun.tools.javac.util=ALL-UNNAMED"
	);

	@Test
	void forkEnabled() {
		assertTrue(compileJava(javaProjectWithPlugin()).getOptions().isFork());
	}

	@Test
	void allFiveAddExportsPresent() {
		final var jvmArgs = compileJava(javaProjectWithPlugin()).getOptions().getForkOptions().getJvmArgs();
		assertTrue(jvmArgs.containsAll(ADD_EXPORTS));
	}

	@Test
	void preExistingJvmArgsPreserved() {
		final var project = ProjectBuilder.builder().build();
		project.getPluginManager().apply(JavaPlugin.class);
		project.getTasks().withType(JavaCompile.class).configureEach(task ->
				task.getOptions().getForkOptions().setJvmArgs(List.of("-Dsentinel=preserved")));
		project.getPluginManager().apply(ImportAliasGradlePlugin.class);

		final var jvmArgs = compileJava(project).getOptions().getForkOptions().getJvmArgs();
		assertTrue(jvmArgs.contains("-Dsentinel=preserved"));
		assertTrue(jvmArgs.containsAll(ADD_EXPORTS));
	}

	@Test
	void annotationsOnCompileOnly() {
		final var compileOnly = configuration(javaProjectWithPlugin(), JavaPlugin.COMPILE_ONLY_CONFIGURATION_NAME);
		assertNotNull(findDependency(compileOnly, ANNOTATIONS_ARTIFACT));
	}

	@Test
	void annotationsOnTestCompileOnly() {
		final var testCompileOnly = configuration(javaProjectWithPlugin(), JavaPlugin.TEST_COMPILE_ONLY_CONFIGURATION_NAME);
		assertNotNull(findDependency(testCompileOnly, ANNOTATIONS_ARTIFACT));
	}

	@Test
	void annotationsOnTestFixturesCompileOnly() {
		final var project = javaProjectWithPlugin();
		project.getPluginManager().apply("java-test-fixtures");

		assertNotNull(findDependency(configuration(project, "testFixturesCompileOnly"), ANNOTATIONS_ARTIFACT));
	}

	@Test
	void annotationsOnSourceSetCreatedEarlier() {
		final var project = ProjectBuilder.builder().build();
		project.getPluginManager().apply(JavaPlugin.class);
		final var integrationTest = sourceSets(project).create("integrationTest");
		project.getPluginManager().apply(ImportAliasGradlePlugin.class);

		assertNotNull(findDependency(
				configuration(project, integrationTest.getCompileOnlyConfigurationName()), ANNOTATIONS_ARTIFACT));
	}

	@Test
	void javaBaseSourceSetsWired() {
		final var project = ProjectBuilder.builder().build();
		project.getPluginManager().apply(JavaBasePlugin.class);
		project.getPluginManager().apply(ImportAliasGradlePlugin.class);
		final var custom = sourceSets(project).create("custom");

		assertNotNull(findDependency(configuration(project, custom.getCompileOnlyConfigurationName()), ANNOTATIONS_ARTIFACT));
	}

	@Test
	void compilerConfigHasJavacPlugin() {
		final var compiler = configuration(javaProjectWithPlugin(), COMPILER_CONFIGURATION);
		assertFalse(compiler.isCanBeConsumed());
		assertTrue(compiler.isCanBeResolved());
		assertNotNull(findDependency(compiler, JAVAC_ARTIFACT));
	}

	@Test
	void coordinatesComeFromGeneratedProperties() throws IOException {
		final var buildInfo = new Properties();
		try (InputStream in = ImportAliasGradlePluginTest.class.getResourceAsStream(
				"/com/etk2000/jia/gradle/import-alias.properties")) {
			assertNotNull(in, "import-alias.properties should be on the classpath");
			buildInfo.load(in);
		}
		final var group = buildInfo.getProperty("group");
		final var version = buildInfo.getProperty("version");

		final var project = javaProjectWithPlugin();
		final var annotations = findDependency(
				configuration(project, JavaPlugin.COMPILE_ONLY_CONFIGURATION_NAME), ANNOTATIONS_ARTIFACT);
		assertEquals(group, annotations.getGroup());
		assertEquals(version, annotations.getVersion());

		final var javac = findDependency(configuration(project, COMPILER_CONFIGURATION), JAVAC_ARTIFACT);
		assertEquals(group, javac.getGroup());
		assertEquals(version, javac.getVersion());
	}

	@Test
	void bareProjectDoesNotWireAnnotations() {
		final var project = ProjectBuilder.builder().build();
		project.getPluginManager().apply(ImportAliasGradlePlugin.class);

		assertNotNull(project.getConfigurations().findByName(COMPILER_CONFIGURATION));
		assertNull(project.getConfigurations().findByName(JavaPlugin.COMPILE_ONLY_CONFIGURATION_NAME));
	}

	@ParameterizedTest(name = "{1} on {0}")
	@CsvSource({
			"compileOnly, " + ANNOTATIONS_ARTIFACT,
			"androidTestCompileOnly, " + ANNOTATIONS_ARTIFACT,
			"testCompileOnly, " + ANNOTATIONS_ARTIFACT,
			"testFixturesCompileOnly, " + ANNOTATIONS_ARTIFACT,
			"screenshotTestCompileOnly, " + ANNOTATIONS_ARTIFACT,
			"annotationProcessor, " + JAVAC_ARTIFACT,
			"androidTestAnnotationProcessor, " + JAVAC_ARTIFACT,
			"testAnnotationProcessor, " + JAVAC_ARTIFACT,
			"testFixturesAnnotationProcessor, " + JAVAC_ARTIFACT,
			"screenshotTestAnnotationProcessor, " + JAVAC_ARTIFACT,
	})
	void androidConfigurationWired(String configuration, String artifact) {
		final var project = ProjectBuilder.builder().build();
		project.getPluginManager().apply(ImportAliasGradlePlugin.class);
		project.getPluginManager().apply(ANDROID_BASE_PLUGIN);

		assertNotNull(findDependency(project.getConfigurations().create(configuration), artifact));
	}

	@Test
	void androidAppliedBeforeImportAlias() {
		final var project = ProjectBuilder.builder().build();
		project.getPluginManager().apply(ANDROID_BASE_PLUGIN);
		final var compileOnly = project.getConfigurations().create("compileOnly");
		final var processor = project.getConfigurations().create("annotationProcessor");
		project.getPluginManager().apply(ImportAliasGradlePlugin.class);

		assertNotNull(findDependency(compileOnly, ANNOTATIONS_ARTIFACT));
		assertNotNull(findDependency(processor, JAVAC_ARTIFACT));
	}

	@Test
	void javaProjectAnnotationProcessorUntouched() {
		final var project = javaProjectWithPlugin();

		assertTrue(configuration(project, JavaPlugin.ANNOTATION_PROCESSOR_CONFIGURATION_NAME).getDependencies().isEmpty());
		assertTrue(configuration(project, JavaPlugin.TEST_ANNOTATION_PROCESSOR_CONFIGURATION_NAME).getDependencies()
				.isEmpty());
	}

	@Test
	void bareProjectHasNoAndroidWiring() {
		final var project = ProjectBuilder.builder().build();
		project.getPluginManager().apply(ImportAliasGradlePlugin.class);
		final var compileOnly = project.getConfigurations().create("compileOnly");
		final var processor = project.getConfigurations().create("annotationProcessor");

		assertTrue(compileOnly.getDependencies().isEmpty());
		assertTrue(processor.getDependencies().isEmpty());
	}

	@Test
	void unrelatedConfigurationsUntouched() {
		final var project = ProjectBuilder.builder().build();
		project.getPluginManager().apply(ImportAliasGradlePlugin.class);
		project.getPluginManager().apply(ANDROID_BASE_PLUGIN);
		final var variantCompileOnly = project.getConfigurations().create("androidTestReleaseCompileOnly");
		final var variantProcessor = project.getConfigurations().create("debugAnnotationProcessor");
		final var compileOnlyApi = project.getConfigurations().create("compileOnlyApi");

		assertTrue(variantCompileOnly.getDependencies().isEmpty());
		assertTrue(variantProcessor.getDependencies().isEmpty());
		assertTrue(compileOnlyApi.getDependencies().isEmpty());
	}

	private static Project javaProjectWithPlugin() {
		final var project = ProjectBuilder.builder().build();
		project.getPluginManager().apply(JavaPlugin.class);
		project.getPluginManager().apply(ImportAliasGradlePlugin.class);
		return project;
	}

	private static SourceSetContainer sourceSets(Project project) {
		return project.getExtensions().getByType(SourceSetContainer.class);
	}

	private static JavaCompile compileJava(Project project) {
		return (JavaCompile) project.getTasks().getByName(JavaPlugin.COMPILE_JAVA_TASK_NAME);
	}

	private static Configuration configuration(Project project, String name) {
		return project.getConfigurations().getByName(name);
	}

	private static Dependency findDependency(Configuration configuration, String artifact) {
		return configuration.getDependencies().stream()
				.filter(dependency -> artifact.equals(dependency.getName()))
				.findFirst()
				.orElse(null);
	}
}
