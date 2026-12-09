package com.etk2000.jia.gradle;

import org.gradle.api.Plugin;
import org.gradle.api.Project;
import org.gradle.api.tasks.SourceSetContainer;
import org.gradle.api.tasks.compile.JavaCompile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.Callable;

/**
 * The {@code com.etk2000.import-alias} plugin: runs the import-alias javac plugin in every {@code JavaCompile}
 * task whose processor path carries it, and puts the {@code @Import} annotations on the compile-only classpath of
 * every Java and Android Gradle Plugin source set.
 */
public class ImportAliasGradlePlugin implements Plugin<Project> {
	private static final String COMPILER_CONFIGURATION = "importAliasCompiler";

	private static final Properties BUILD_INFO = loadBuildInfo();
	private static final String ANNOTATIONS = coordinate("java-import-aliasing-annotations");
	private static final String JAVAC_PLUGIN = coordinate("java-import-aliasing-javac");

	private static final List<String> ADD_EXPORTS = List.of(BUILD_INFO.getProperty("addExports").split(" "));

	/** Applied by every Android Gradle Plugin module plugin (application, library, dynamic-feature, test). */
	private static final String ANDROID_BASE_PLUGIN = "com.android.base";
	/**
	 * Each AGP source set's own configurations, not the variant ones that extend them ({@code debugCompileOnly},
	 * ...): AGP warns about dependencies on a variant it disabled, such as {@code androidTestRelease}.
	 */
	private static final Map<String, String> ANDROID_DEPENDENCIES = Map.ofEntries(
			Map.entry("compileOnly", ANNOTATIONS),
			Map.entry("androidTestCompileOnly", ANNOTATIONS),
			Map.entry("testCompileOnly", ANNOTATIONS),
			Map.entry("testFixturesCompileOnly", ANNOTATIONS),
			Map.entry("screenshotTestCompileOnly", ANNOTATIONS),
			Map.entry("annotationProcessor", JAVAC_PLUGIN),
			Map.entry("androidTestAnnotationProcessor", JAVAC_PLUGIN),
			Map.entry("testAnnotationProcessor", JAVAC_PLUGIN),
			Map.entry("testFixturesAnnotationProcessor", JAVAC_PLUGIN),
			Map.entry("screenshotTestAnnotationProcessor", JAVAC_PLUGIN)
	);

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

		project.getPluginManager().withPlugin("java-base", plugin -> project.getExtensions()
				.getByType(SourceSetContainer.class)
				.configureEach(sourceSet -> project.getDependencies()
						.add(sourceSet.getCompileOnlyConfigurationName(), ANNOTATIONS)));

		// AGP sets each JavaCompile's processor path from its own configurations, overwriting the one set below,
		// so the javac plugin goes on the configurations that path is built from instead.
		project.getPluginManager().withPlugin(ANDROID_BASE_PLUGIN, plugin -> project.getConfigurations()
				.matching(configuration -> ANDROID_DEPENDENCIES.containsKey(configuration.getName()))
				.configureEach(configuration -> project.getDependencies()
						.add(configuration.getName(), ANDROID_DEPENDENCIES.get(configuration.getName()))));

		project.getTasks().withType(JavaCompile.class).configureEach(task -> {
			final var options = task.getOptions();

			options.setFork(true);
			final var forkOptions = options.getForkOptions();
			final var jvmArgs = new ArrayList<String>();
			if (forkOptions.getJvmArgs() != null)
				jvmArgs.addAll(forkOptions.getJvmArgs());
			jvmArgs.addAll(ADD_EXPORTS);
			forkOptions.setJvmArgs(jvmArgs);

			final var existing = options.getAnnotationProcessorPath();
			options.setAnnotationProcessorPath(existing == null ? compiler : existing.plus(compiler));
			options.getCompilerArgumentProviders().add(new ImportAliasXplugin(
					project.files((Callable<?>) options::getAnnotationProcessorPath), task.getPath()));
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
