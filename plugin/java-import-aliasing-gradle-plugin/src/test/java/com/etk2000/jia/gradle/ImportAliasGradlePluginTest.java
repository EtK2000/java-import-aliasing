package com.etk2000.jia.gradle;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.gradle.api.Project;
import org.gradle.api.artifacts.Configuration;
import org.gradle.api.artifacts.Dependency;
import org.gradle.api.plugins.JavaPlugin;
import org.gradle.api.tasks.compile.JavaCompile;
import org.gradle.testfixtures.ProjectBuilder;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Properties;

class ImportAliasGradlePluginTest {
	private static final String COMPILER_CONFIGURATION = "importAliasCompiler";

	private static final List<String> ADD_EXPORTS = List.of(
			"--add-exports=jdk.compiler/com.sun.tools.javac.api=ALL-UNNAMED",
			"--add-exports=jdk.compiler/com.sun.tools.javac.tree=ALL-UNNAMED",
			"--add-exports=jdk.compiler/com.sun.tools.javac.util=ALL-UNNAMED"
	);

	@Test
	void xpluginArgAdded() {
		assertTrue(compileJava(javaProjectWithPlugin()).getOptions().getCompilerArgs().contains("-Xplugin:ImportAlias"));
	}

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
		assertNotNull(findDependency(compileOnly, "java-import-aliasing-annotations"));
	}

	@Test
	void annotationsOnTestCompileOnly() {
		final var testCompileOnly = configuration(javaProjectWithPlugin(), JavaPlugin.TEST_COMPILE_ONLY_CONFIGURATION_NAME);
		assertNotNull(findDependency(testCompileOnly, "java-import-aliasing-annotations"));
	}

	@Test
	void compilerConfigHasJavacPlugin() {
		final var compiler = configuration(javaProjectWithPlugin(), COMPILER_CONFIGURATION);
		assertFalse(compiler.isCanBeConsumed());
		assertTrue(compiler.isCanBeResolved());
		assertNotNull(findDependency(compiler, "java-import-aliasing-javac"));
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
				configuration(project, JavaPlugin.COMPILE_ONLY_CONFIGURATION_NAME), "java-import-aliasing-annotations");
		assertEquals(group, annotations.getGroup());
		assertEquals(version, annotations.getVersion());

		final var javac = findDependency(configuration(project, COMPILER_CONFIGURATION), "java-import-aliasing-javac");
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

	private static Project javaProjectWithPlugin() {
		final var project = ProjectBuilder.builder().build();
		project.getPluginManager().apply(JavaPlugin.class);
		project.getPluginManager().apply(ImportAliasGradlePlugin.class);
		return project;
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
