package com.etk2000.jia.gradle;

import org.gradle.api.Plugin;
import org.gradle.api.Project;
import org.gradle.api.plugins.JavaPlugin;
import org.gradle.api.tasks.compile.JavaCompile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/**
 * The {@code com.etk2000.import-alias} plugin: runs the import-alias javac plugin in every {@code JavaCompile}
 * task and puts the {@code @Import} annotations on the compile-only classpaths.
 */
public class ImportAliasGradlePlugin implements Plugin<Project> {
	private static final String COMPILER_CONFIGURATION = "importAliasCompiler";

	private static final Properties BUILD_INFO = loadBuildInfo();
	private static final String ANNOTATIONS = coordinate("java-import-aliasing-annotations");
	private static final String JAVAC_PLUGIN = coordinate("java-import-aliasing-javac");

	private static final List<String> ADD_EXPORTS = List.of(BUILD_INFO.getProperty("addExports").split(" "));

	/** Created by Gradle when the plugin is applied. */
	public ImportAliasGradlePlugin() {
	}

	@Override
	public void apply(Project project) {
		final var compiler = project.getConfigurations().create(COMPILER_CONFIGURATION, configuration -> {
			configuration.setCanBeConsumed(false);
			configuration.setCanBeResolved(true);
			configuration.setDescription("The import-alias javac plugin, placed on javac's processor path.");
		});
		project.getDependencies().add(COMPILER_CONFIGURATION, JAVAC_PLUGIN);

		project.getPlugins().withType(JavaPlugin.class, javaPlugin -> {
			project.getDependencies().add(JavaPlugin.COMPILE_ONLY_CONFIGURATION_NAME, ANNOTATIONS);
			project.getDependencies().add(JavaPlugin.TEST_COMPILE_ONLY_CONFIGURATION_NAME, ANNOTATIONS);
		});

		project.getTasks().withType(JavaCompile.class).configureEach(task -> {
			final var options = task.getOptions();

			options.setFork(true);
			final var forkOptions = options.getForkOptions();
			final var jvmArgs = new ArrayList<String>();
			if (forkOptions.getJvmArgs() != null)
				jvmArgs.addAll(forkOptions.getJvmArgs());
			jvmArgs.addAll(ADD_EXPORTS);
			forkOptions.setJvmArgs(jvmArgs);

			options.getCompilerArgs().add("-Xplugin:ImportAlias");

			final var existing = options.getAnnotationProcessorPath();
			options.setAnnotationProcessorPath(existing == null ? compiler : existing.plus(compiler));
		});
	}

	private static Properties loadBuildInfo() {
		final var properties = new Properties();
		try (var in = ImportAliasGradlePlugin.class.getResourceAsStream("import-alias.properties")) {
			if (in == null)
				throw new IllegalStateException("import-alias.properties is missing from the plugin jar");
			properties.load(in);
		} catch (IOException e) {
			throw new UncheckedIOException("failed to read import-alias.properties", e);
		}
		return properties;
	}

	private static String coordinate(String artifact) {
		return BUILD_INFO.getProperty("group") + ':' + artifact + ':' + BUILD_INFO.getProperty("version");
	}
}
