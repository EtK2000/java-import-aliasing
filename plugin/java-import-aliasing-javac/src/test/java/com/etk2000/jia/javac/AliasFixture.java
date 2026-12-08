package com.etk2000.jia.javac;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The source shape every test in this module compiles — a {@code header} (alias declarations, and any imports
 * they interact with) above {@code public class Fixture}, plus the target types the aliases point at.
 */
final class AliasFixture {

	static final String NAME = "com.example.fixture.Fixture";

	static final String PACKAGE = "package com.example.fixture;";

	static final String POINT = "package pkg; public record Point(int x, int y) {}";

	static final String BOX = "package pkg; public record Box(Point p) {}";

	static final String COLOR = "package pkg; public enum Color { RED, GREEN }";

	static final String MARKER = "package pkg; public @interface Marker {}";

	static String alias(String name, String target) {
		return "@com.etk2000.jia.Import(type = " + target + ".class, as = \"" + name + "\")";
	}

	/** A {@code RUNTIME}-retention declaration, so a test can read the annotation back off the compiled fixture. */
	static String annotationType(String name, String members) {
		return "package pkg; import java.lang.annotation.*; @Target(ElementType.FIELD) "
				+ "@Retention(RetentionPolicy.RUNTIME) public @interface " + name + " { " + members + " }";
	}

	static AliasCompiler.Result compile(String header, String body) {
		return compile(header, body, Map.of());
	}

	static AliasCompiler.Result compile(String header, String body, Map<String, String> extraSources) {
		Map<String, String> sources = new LinkedHashMap<>(extraSources);
		sources.put(NAME, PACKAGE + "\n" + header + "\npublic class Fixture {\n" + body + "\n}\n");
		return AliasCompiler.compile(sources, true);
	}

	static Object invoke(AliasCompiler.Result result, String method) throws Exception {
		Class<?> type = result.load(NAME);
		return type.getMethod(method).invoke(type.getDeclaredConstructor().newInstance());
	}

	private AliasFixture() {
	}
}
