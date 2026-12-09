package com.etk2000.jia.gradle;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.gradle.api.Project;
import org.gradle.testfixtures.ProjectBuilder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

class ImportAliasXpluginTest {
	private static final List<String> ADDED = List.of("-Xplugin:ImportAlias");

	@TempDir
	Path dir;

	private final Project project = ProjectBuilder.builder().build();

	@Test
	void addedForJarDeclaringPlugin() throws IOException {
		final var jar = jar("jetified-java-import-aliasing-javac-9.9.9.jar", ImportAliasXplugin.PLUGIN_CLASS + "\n");
		assertEquals(ADDED, arguments(jar("other.jar", null), jar));
	}

	@Test
	void addedForDirectoryDeclaringPlugin() throws IOException {
		final var classes = dir.resolve("classes");
		Files.createDirectories(classes.resolve("META-INF/services"));
		Files.writeString(classes.resolve(ImportAliasXplugin.SERVICE_FILE), ImportAliasXplugin.PLUGIN_CLASS + "\n");
		assertEquals(ADDED, arguments(classes));
	}

	@Test
	void notAddedForOtherPlugin() throws IOException {
		assertEquals(List.of(), arguments(jar("other-plugin.jar", "com.example.OtherPlugin\n")));
	}

	@Test
	void notAddedForPlainJar() throws IOException {
		assertEquals(List.of(), arguments(jar("plain.jar", null)));
	}

	@Test
	void missingEntryIgnored() throws IOException {
		final var jar = jar("javac-plugin.jar", ImportAliasXplugin.PLUGIN_CLASS + "\n");
		assertEquals(ADDED, arguments(dir.resolve("missing.jar"), jar));
	}

	@Test
	void notAddedForEmptyPath() {
		assertEquals(List.of(), arguments());
	}

	@Test
	void serviceFileCommentsIgnored() throws IOException {
		final var jar = jar("javac-plugin.jar",
				"# registered plugins\n\ncom.example.OtherPlugin\n  " + ImportAliasXplugin.PLUGIN_CLASS + "  # ours\n");
		assertEquals(ADDED, arguments(jar));
	}

	private Iterable<String> arguments(Path... processorPath) {
		return new ImportAliasXplugin(project.files((Object[]) processorPath), ":compileJava").asArguments();
	}

	/** A jar whose plugin service file holds {@code serviceFile}, or that has no service file when it's null. */
	private Path jar(String name, String serviceFile) throws IOException {
		final var jar = dir.resolve(name);
		try (var out = new ZipOutputStream(Files.newOutputStream(jar))) {
			out.putNextEntry(new ZipEntry("placeholder.txt"));
			out.closeEntry();
			if (serviceFile != null) {
				out.putNextEntry(new ZipEntry(ImportAliasXplugin.SERVICE_FILE));
				out.write(serviceFile.getBytes(StandardCharsets.UTF_8));
				out.closeEntry();
			}
		}
		return jar;
	}
}
