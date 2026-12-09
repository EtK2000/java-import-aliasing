package com.etk2000.jia.gradle;

import org.gradle.api.file.FileCollection;
import org.gradle.api.logging.Logging;
import org.gradle.api.tasks.Classpath;
import org.gradle.process.CommandLineArgumentProvider;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Names the javac plugin only when the task's final processor path carries it. Other plugins (AGP among them)
 * can replace the path set at configuration time, and javac fails on an {@code -Xplugin} it can't find.
 * <p>
 * The plugin is recognized the way javac finds it, by its service registration, so another version or a
 * transformed copy of the jar still counts.
 */
final class ImportAliasXplugin implements CommandLineArgumentProvider {
	static final String SERVICE_FILE = "META-INF/services/com.sun.source.util.Plugin";
	static final String PLUGIN_CLASS = "com.etk2000.jia.javac.ImportAliasPlugin";

	private final FileCollection processorPath;
	private final String taskPath;

	/** @param processorPath a lazy view of the task's processor path, read only once configuration is done */
	ImportAliasXplugin(FileCollection processorPath, String taskPath) {
		this.processorPath = processorPath;
		this.taskPath = taskPath;
	}

	@Classpath
	public FileCollection getProcessorPath() {
		return processorPath;
	}

	@Override
	public Iterable<String> asArguments() {
		if (processorPath.getFiles().stream().anyMatch(ImportAliasXplugin::declaresPlugin))
			return List.of("-Xplugin:ImportAlias");

		Logging.getLogger(ImportAliasXplugin.class).warn(
				"import-alias: the javac plugin is not on {}'s processor path (another plugin replaced it), so @Import "
						+ "aliases there won't be rewritten. Add com.etk2000:java-import-aliasing-javac to the "
						+ "configuration that path is built from.", taskPath);
		return List.of();
	}

	private static boolean declaresPlugin(File entry) {
		try {
			if (entry.isDirectory())
				return listsPlugin(entry.toPath().resolve(SERVICE_FILE));
			if (!entry.isFile())
				return false;
			try (var jar = FileSystems.newFileSystem(entry.toPath())) {
				return listsPlugin(jar.getPath(SERVICE_FILE));
			}
		} catch (IOException e) {
			throw new UncheckedIOException("failed to read " + entry, e);
		}
	}

	/** Service files list one class per line; {@code #} starts a comment. */
	private static boolean listsPlugin(Path serviceFile) throws IOException {
		if (!Files.isRegularFile(serviceFile))
			return false;
		try (var lines = Files.lines(serviceFile)) {
			return lines.map(line -> line.split("#", 2)[0].trim()).anyMatch(PLUGIN_CLASS::equals);
		}
	}
}
