package com.etk2000.jia.javac;

import static com.etk2000.jia.javac.AliasFixture.COLOR;
import static com.etk2000.jia.javac.AliasFixture.NAME;
import static com.etk2000.jia.javac.AliasFixture.PACKAGE;
import static com.etk2000.jia.javac.AliasFixture.POINT;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.io.Writer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import java.util.regex.Matcher;
import java.util.spi.ToolProvider;
import java.util.stream.Collectors;

/**
 * Compiles the same fixture twice — once written against an alias with the plugin enabled, once written
 * against the aliased type's fully qualified name with the plugin absent — and compares the class files
 * the two compiles produce.
 * <p>
 * The two sources are generated so that they are line-for-line parallel, which the comparison depends on:
 * a class file records source lines, and synthetic members (bridge methods, record accessors) inherit the
 * line the class declaration starts on. That is why {@link Sample#aliasSource()} emits the {@code @Import}
 * declarations on the class-header line rather than above it — an annotation on its own line would push the
 * declaration down and shift those recorded lines, a difference unrelated to what the alias rewrites.
 */
final class AliasBytecode {

	static Sample sample() {
		return new Sample();
	}

	static Sample date() {
		return sample().alias("JDate", "java.util.Date");
	}

	static Sample point() {
		return sample().alias("RP", "pkg.Point").source("pkg.Point", POINT);
	}

	static Sample color() {
		return sample().alias("Col", "pkg.Color").source("pkg.Color", COLOR);
	}

	/**
	 * On a mismatch the disassembly of both is compared first, so the failure names the attribute that moved
	 * rather than a byte offset.
	 */
	static void assertSameBytecode(Sample sample) {
		AliasCompiler.Result aliased = compile(sample.aliasSources(), true, "alias form");
		AliasCompiler.Result target = compile(sample.targetSources(), false, "hand-written target form");

		SortedMap<String, byte[]> expected = target.classFiles();
		SortedMap<String, byte[]> actual = aliased.classFiles();
		assertEquals(expected.keySet(), actual.keySet(), "generated class files");

		expected.forEach((name, want) -> {
			byte[] got = actual.get(name);
			if (Arrays.equals(want, got)) {
				return;
			}
			assertEquals(disassemble(target, name), disassemble(aliased, name),
					() -> name + " compiles differently from the hand-written target form");
			fail(name + " differs at byte " + Arrays.mismatch(want, got) + " (" + want.length + " vs " + got.length
					+ " bytes) even though the disassembly matches — attribute order?");
		});
	}

	private static AliasCompiler.Result compile(Map<String, String> sources, boolean withPlugin, String what) {
		AliasCompiler.Result result = AliasCompiler.compile(sources, withPlugin);
		assertTrue(result.success(), () -> what + " must compile\n" + result.errors() + "\n" + sources.get(NAME));
		return result;
	}

	private static String disassemble(AliasCompiler.Result result, String binaryName) {
		ToolProvider javap = ToolProvider.findFirst("javap")
				.orElseThrow(() -> new IllegalStateException("javap is not available on this JDK"));
		StringWriter out = new StringWriter();
		javap.run(new PrintWriter(out), new PrintWriter(Writer.nullWriter()), "-v", "-p", "-c", "-classpath",
				result.output().toString(), binaryName);
		return out.toString().lines()
				.filter(line -> !line.startsWith("Classfile "))
				.filter(line -> !line.contains("SHA-256 checksum"))
				.filter(line -> !line.trim().startsWith("Last modified"))
				.collect(Collectors.joining("\n"));
	}

	private enum Form {
		REPEATED, CONTAINER, BRACELESS_CONTAINER
	}

	/** A fixture in two spellings: once through aliases, once through the aliased types themselves. */
	static final class Sample {

		private final Map<String, String> aliases = new LinkedHashMap<>();
		private final Map<String, String> extraSources = new LinkedHashMap<>();
		private final List<String> imports = new ArrayList<>();
		private String header = "public class Fixture";
		private String body = "";
		private String targetBody;
		private Form form = Form.REPEATED;

		private Sample() {
		}

		Sample alias(String name, String target) {
			aliases.put(name, target);
			return this;
		}

		Sample header(String header) {
			this.header = header;
			return this;
		}

		Sample body(String body) {
			this.body = body;
			return this;
		}

		/** For fixtures where a nested scope rebinds an alias name, which substitution cannot express. */
		Sample targetBody(String body) {
			this.targetBody = body;
			return this;
		}

		/** Emitted into both spellings alike. */
		Sample imports(String... statements) {
			imports.addAll(List.of(statements));
			return this;
		}

		Sample source(String className, String code) {
			extraSources.put(className, code);
			return this;
		}

		Sample viaImportsContainer() {
			form = Form.CONTAINER;
			return this;
		}

		/** Java lets a single-element array value drop its braces, so {@code @Imports} has two legal spellings. */
		Sample viaBracelessImportsContainer() {
			form = Form.BRACELESS_CONTAINER;
			return this;
		}

		Map<String, String> aliasSources() {
			return sources(aliasSource());
		}

		Map<String, String> targetSources() {
			return sources(targetSource());
		}

		String aliasSource() {
			return render(declarations() + header, body);
		}

		String targetSource() {
			return render(substitute(header), targetBody == null ? substitute(body) : targetBody);
		}

		private Map<String, String> sources(String fixture) {
			Map<String, String> sources = new LinkedHashMap<>(extraSources);
			sources.put(NAME, fixture);
			return sources;
		}

		private String render(String header, String body) {
			StringBuilder source = new StringBuilder(PACKAGE).append('\n');
			imports.forEach(statement -> source.append(statement).append('\n'));
			return source.append(header).append(" {\n").append(body).append("\n}\n").toString();
		}

		private String declarations() {
			List<String> declarations = aliases.entrySet().stream()
					.map(entry -> AliasFixture.alias(entry.getKey(), entry.getValue()))
					.toList();
			return switch (form) {
				case REPEATED -> String.join(" ", declarations) + " ";
				case CONTAINER -> "@com.etk2000.jia.Imports({" + String.join(", ", declarations) + "}) ";
				case BRACELESS_CONTAINER -> "@com.etk2000.jia.Imports(" + String.join(", ", declarations) + ") ";
			};
		}

		private String substitute(String code) {
			String substituted = code;
			for (Map.Entry<String, String> alias : aliases.entrySet()) {
				substituted = substituted.replaceAll("\\b" + alias.getKey() + "\\b",
						Matcher.quoteReplacement(alias.getValue()));
			}
			return substituted;
		}
	}

	private AliasBytecode() {
	}
}
