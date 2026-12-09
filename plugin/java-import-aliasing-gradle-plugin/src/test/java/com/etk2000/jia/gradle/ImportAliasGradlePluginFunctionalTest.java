package com.etk2000.jia.gradle;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
import java.util.List;
import java.util.stream.Collectors;

class ImportAliasGradlePluginFunctionalTest {
	private static final List<String> ADD_EXPORTS = List.of(
			"--add-exports=jdk.compiler/com.sun.tools.javac.api=ALL-UNNAMED",
			"--add-exports=jdk.compiler/com.sun.tools.javac.tree=ALL-UNNAMED",
			"--add-exports=jdk.compiler/com.sun.tools.javac.util=ALL-UNNAMED"
	);

	@TempDir
	Path projectDir;

	@Test
	void realBuildConfiguresCompileTask() {
		writeSettings();
		write("build.gradle", """
				plugins { id 'java'; id 'com.etk2000.import-alias' }
				tasks.register('printCompileConfig') {
				    def opts = tasks.named('compileJava').get().options
				    doLast {
				        println "FORK=${opts.fork}"
				        println "XPLUGIN=${opts.compilerArgs.contains('-Xplugin:ImportAlias')}"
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
		writeSettings();
		write("build.gradle", "plugins { id 'java'; id 'com.etk2000.import-alias' }\n"
				+ flatDirRepo() + "\n"
				+ """
				tasks.register('printProcessorPath') {
				    def procPath = tasks.named('compileJava').get().options.annotationProcessorPath
				    doLast { procPath.files.each { println "PROC=${it.name}" } }
				}
				""");

		final var output = runner("printProcessorPath").build().getOutput();
		final var version = System.getProperty("importAlias.version");
		assertTrue(output.contains("PROC=java-import-aliasing-javac-" + version + ".jar"), output);
	}

	@Test
	void realBuildRewritesAlias() {
		writeSettings();
		write("build.gradle", "plugins { id 'java'; id 'com.etk2000.import-alias' }\n" + flatDirRepo() + "\n");
		write("src/main/java/demo/AliasUser.java", """
				package demo;

				import com.etk2000.jia.Import;

				@Import(type = java.util.Date.class, as = "JDate")
				public class AliasUser {
				    JDate when = new JDate(0L);
				    long time() { return when.getTime(); }
				}
				""");

		final var result = runner("compileJava").build();
		assertEquals(TaskOutcome.SUCCESS, result.task(":compileJava").getOutcome());

		final var classFile = projectDir.resolve("build/classes/java/main/demo/AliasUser.class");
		assertTrue(Files.exists(classFile), "compiled class should exist");
		assertTrue(readIso(classFile).contains("java/util/Date"),
				"class file should reference the rewritten target type");
	}

	private GradleRunner runner(String... arguments) {
		return GradleRunner.create()
				.withProjectDir(projectDir.toFile())
				.withPluginClasspath()
				.withArguments(arguments);
	}

	private void writeSettings() {
		write("settings.gradle", "rootProject.name = 'functional-test'\n");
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
