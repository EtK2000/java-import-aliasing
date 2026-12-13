package com.etk2000.jia.gradle;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.gradle.testkit.runner.GradleRunner;
import org.gradle.testkit.runner.TaskOutcome;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

class ImportAliasGradlePluginFunctionalTest {
	private static final List<String> ADD_EXPORTS = List.of(
			"--add-exports=jdk.compiler/com.sun.tools.javac.api=ALL-UNNAMED",
			"--add-exports=jdk.compiler/com.sun.tools.javac.tree=ALL-UNNAMED",
			"--add-exports=jdk.compiler/com.sun.tools.javac.util=ALL-UNNAMED"
	);

	private static final String MISSING_PLUGIN_WARNING = "import-alias: the javac plugin is not on";

	@TempDir
	Path projectDir;

	@Test
	void realBuildConfiguresCompileTask() {
		writeJavaBuild("", """
				tasks.register('printCompileConfig') {
				    def opts = tasks.named('compileJava').get().options
				    doLast {
				        println "FORK=${opts.fork}"
				        println "XPLUGIN=${opts.allCompilerArgs.contains('-Xplugin:ImportAlias')}"
				        println "JVMARGS=${opts.forkOptions.jvmArgs}"
				    }
				}
				""");

		final var output = runner("printCompileConfig").build().getOutput();
		assertTrue(output.contains("FORK=true"), output);
		assertTrue(output.contains("XPLUGIN=true"), output);
		for (final var export : ADD_EXPORTS)
			assertTrue(output.contains(export), export + " missing from:\n" + output);
	}

	@Test
	void realBuildPutsJavacPluginOnProcessorPath() {
		writeJavaBuild("", """
				tasks.register('printProcessorPath') {
				    def procPath = tasks.named('compileJava').get().options.annotationProcessorPath
				    doLast { procPath.files.each { println "PROC=${it.name}" } }
				}
				""");

		final var output = runner("printProcessorPath").build().getOutput();
		final var version = System.getProperty("importAlias.version");
		assertTrue(output.contains("PROC=java-import-aliasing-javac-" + version + ".jar"), output);
	}

	/** Test fixtures also pass {@code -Xplugin:ImportAlias} themselves, as a hand-written build might. */
	@Test
	void realBuildRewritesAlias() {
		writeJavaBuild(" id 'java-test-fixtures';",
				"tasks.named('compileTestFixturesJava') { options.compilerArgs.add('-Xplugin:ImportAlias') }\n");
		write("src/main/java/demo/AliasUser.java", aliasUser("demo"));
		write("src/testFixtures/java/demo/fixtures/AliasUser.java", aliasUser("demo.fixtures"));

		final var result = runner("compileJava", "compileTestFixturesJava", "--configuration-cache").build();
		assertEquals(TaskOutcome.SUCCESS, result.task(":compileJava").getOutcome());
		assertEquals(TaskOutcome.SUCCESS, result.task(":compileTestFixturesJava").getOutcome());

		assertRewritten(projectDir.resolve("build/classes/java/main/demo/AliasUser.class"));
		assertRewritten(projectDir.resolve("build/classes/java/testFixtures/demo/fixtures/AliasUser.class"));
		assertFalse(result.getOutput().contains(MISSING_PLUGIN_WARNING), result.getOutput());
	}

	@Test
	void overwrittenProcessorPathStillCompiles() {
		writeJavaBuild("", "afterEvaluate { tasks.named('compileJava') { options.annotationProcessorPath = files() } }\n");
		write("src/main/java/demo/Plain.java", "package demo;\npublic class Plain {}\n");

		final var result = runner("compileJava", "--configuration-cache").build();
		assertEquals(TaskOutcome.SUCCESS, result.task(":compileJava").getOutcome());
		assertTrue(result.getOutput().contains(MISSING_PLUGIN_WARNING + " :compileJava's processor path"),
				result.getOutput());
	}

	@Test
	void realAndroidBuildRewritesAlias() throws IOException {
		final var agpVersion = System.getProperty("importAlias.agpVersion");
		assertNotNull(agpVersion, "importAlias.agpVersion system property must be set by the build");
		final var compileSdk = System.getProperty("importAlias.compileSdk");
		assertNotNull(compileSdk, "importAlias.compileSdk system property must be set by the build");
		final var sourceSets = List.of("main", "test", "androidTest");
		write("settings.gradle", """
				pluginManagement {
				    repositories { google(); mavenCentral(); gradlePluginPortal() }
				}
				rootProject.name = 'android-functional-test'
				""");
		write("local.properties", "sdk.dir=" + androidSdk().toString().replace("\\", "\\\\") + "\n");
		write("build.gradle", """
				plugins {
				    id 'com.android.application' version '%s'
				    id 'com.etk2000.import-alias'
				}
				repositories { google(); mavenCentral() }
				%s
				android {
				    namespace 'demo.app'
				    compileSdk %s
				}
				""".formatted(agpVersion, flatDirRepo(), compileSdk));
		write("src/main/AndroidManifest.xml", "<manifest xmlns:android=\"http://schemas.android.com/apk/res/android\"/>\n");
		for (final var sourceSet : sourceSets)
			write("src/" + sourceSet + "/java/demo/" + sourceSet + "/AliasUser.java", aliasUser("demo." + sourceSet));

		final var output = runner("compileDebugJavaWithJavac", "compileDebugUnitTestJavaWithJavac",
				"compileDebugAndroidTestJavaWithJavac").build().getOutput();
		assertFalse(output.contains(MISSING_PLUGIN_WARNING), output);
		assertFalse(output.contains("dependencies are ignored"), output);

		for (final var sourceSet : sourceSets)
			assertRewritten(findClass(projectDir.resolve("build/intermediates/javac"),
					"demo/" + sourceSet + "/AliasUser.class"));
	}

	/** The env vars AGP reads, then Android Studio's default install location on macOS, Linux and Windows. */
	private static Path androidSdk() {
		final var home = System.getProperty("user.home");
		final var candidates = new ArrayList<Path>();
		Stream.of("ANDROID_HOME", "ANDROID_SDK_ROOT").map(System::getenv).filter(Objects::nonNull).map(Path::of)
				.forEach(candidates::add);
		candidates.add(Path.of(home, "Library", "Android", "sdk"));
		candidates.add(Path.of(home, "Android", "Sdk"));
		final var localAppData = System.getenv("LOCALAPPDATA");
		if (localAppData != null)
			candidates.add(Path.of(localAppData, "Android", "Sdk"));

		return candidates.stream()
				.filter(Files::isDirectory)
				.findFirst()
				.orElseThrow(() -> new AssertionError("no Android SDK: set ANDROID_HOME (looked in " + candidates + ")"));
	}

	private static String aliasUser(String packageName) {
		return """
				package %s;

				import com.etk2000.jia.Import;

				@Import(type = java.util.Date.class, as = "JDate")
				public class AliasUser {
				    JDate when = new JDate(0L);
				}
				""".formatted(packageName);
	}

	private static void assertRewritten(Path classFile) {
		assertTrue(readIso(classFile).contains("java/util/Date"),
				classFile + " should reference the rewritten target type");
	}

	private static Path findClass(Path root, String classFile) throws IOException {
		try (var files = Files.walk(root)) {
			return files.filter(file -> file.toString().replace('\\', '/').endsWith(classFile))
					.findFirst()
					.orElseThrow(() -> new AssertionError(classFile + " was not compiled under " + root));
		}
	}

	private GradleRunner runner(String... arguments) {
		return GradleRunner.create()
				.withProjectDir(projectDir.toFile())
				.withPluginClasspath()
				.withArguments(arguments);
	}

	private void writeJavaBuild(String extraPlugins, String tail) {
		write("settings.gradle", "rootProject.name = 'functional-test'\n");
		write("build.gradle", "plugins { id 'java';" + extraPlugins + " id 'com.etk2000.import-alias' }\n"
				+ flatDirRepo() + "\n" + tail);
	}

	private String flatDirRepo() {
		final var prop = System.getProperty("importAlias.artifactDirs");
		assertNotNull(prop, "importAlias.artifactDirs system property must be set by the build");
		final var dirs = List.of(prop.split(File.pathSeparator)).stream()
				.map(dir -> "'" + dir.replace("\\", "\\\\") + "'")
				.collect(Collectors.joining(", "));
		return "repositories { flatDir { dirs " + dirs + " } }";
	}

	private void write(String relativePath, String content) {
		try {
			final var target = projectDir.resolve(relativePath);
			Files.createDirectories(target.getParent());
			Files.writeString(target, content);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static String readIso(Path file) {
		try {
			return new String(Files.readAllBytes(file), StandardCharsets.ISO_8859_1);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}
