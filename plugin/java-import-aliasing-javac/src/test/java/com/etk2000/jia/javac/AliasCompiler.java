package com.etk2000.jia.javac;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.stream.Stream;

import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.ToolProvider;

final class AliasCompiler {

	private static final String CLASS_SUFFIX = ".class";

	record Result(boolean success, List<Diagnostic<? extends JavaFileObject>> diagnostics, ClassLoader classes,
			Path output) {

		/** Every class file the compile produced, keyed by binary name. */
		SortedMap<String, byte[]> classFiles() {
			try (Stream<Path> files = Files.walk(output)) {
				SortedMap<String, byte[]> byName = new TreeMap<>();
				for (Path file : files.filter(f -> f.toString().endsWith(CLASS_SUFFIX)).toList()) {
					String relative = output.relativize(file).toString();
					byName.put(relative.substring(0, relative.length() - CLASS_SUFFIX.length())
							.replace(File.separatorChar, '.'), Files.readAllBytes(file));
				}
				return byName;
			}
			catch (IOException e) {
				throw new UncheckedIOException("could not read class files under " + output, e);
			}
		}

		Class<?> load(String name) {
			try {
				return Class.forName(name, true, classes);
			}
			catch (ClassNotFoundException e) {
				throw new IllegalStateException("compiled class not found: " + name + "\n" + errors(), e);
			}
		}

		boolean hasErrorContaining(String fragment) {
			return diagnostics.stream()
					.filter(d -> d.getKind() == Diagnostic.Kind.ERROR)
					.anyMatch(d -> String.valueOf(d.getMessage(null)).contains(fragment));
		}

		String errors() {
			final var text = new StringBuilder();
			for (var d : diagnostics) {
				text.append(d.getKind()).append(": ").append(d.getMessage(null)).append('\n');
			}
			return text.toString();
		}
	}

	static Result compile(String className, String source) {
		return compile(Map.of(className, source), true);
	}

	static Result compile(Map<String, String> sources, boolean withPlugin) {
		JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
		DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
		Path output = createTempDir();

		List<JavaFileObject> units = new ArrayList<>();
		sources.forEach((name, code) -> units.add(sourceFile(name, code)));

		String classpath = System.getProperty("java.class.path");
		List<String> options = new ArrayList<>(List.of("-d", output.toString(), "-classpath", classpath));
		if (withPlugin) {
			// javac's ServiceLoader finds -Xplugin implementations on the processor path.
			options.add("-processorpath");
			options.add(classpath);
			options.add("-Xplugin:ImportAlias");
		}

		boolean success = compiler.getTask(null, null, diagnostics, options, null, units).call();
		return new Result(success, diagnostics.getDiagnostics(), loaderFor(output), output);
	}

	private static JavaFileObject sourceFile(String className, String code) {
		final var uri = URI.create("string:///" + className.replace('.', '/') + ".java");
		return new SimpleJavaFileObject(uri, JavaFileObject.Kind.SOURCE) {
			@Override
			public CharSequence getCharContent(boolean ignoreEncodingErrors) {
				return code;
			}
		};
	}

	private static Path createTempDir() {
		try {
			return Files.createTempDirectory("alias-compile");
		}
		catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static ClassLoader loaderFor(Path dir) {
		try {
			return new URLClassLoader(new URL[]{dir.toUri().toURL()}, AliasCompiler.class.getClassLoader());
		}
		catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private AliasCompiler() {
	}
}