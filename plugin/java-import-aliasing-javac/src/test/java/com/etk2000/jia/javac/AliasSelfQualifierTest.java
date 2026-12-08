package com.etk2000.jia.javac;

import static com.etk2000.jia.javac.AliasFixture.NAME;
import static com.etk2000.jia.javac.AliasFixture.alias;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** A target whose leading name is itself an alias on the same class must be written fully qualified. */
class AliasSelfQualifierTest {

	@Test
	void aliasNamedLikeItsOwnTargetQualifierIsError() {
		AliasCompiler.Result result = AliasFixture.compile("import java.util.*;\n" + alias("Map", "Map.Entry"),
				"public Map m;");
		assertFalse(result.success());
		assertTrue(result.hasErrorContaining("@Import target 'Map.Entry': 'Map' is an alias declared on this class; "
				+ "write the target fully qualified (type = <package>.Map.Entry.class)"),
				result::errors);
	}

	@Test
	void fullyQualifiedSuggestionComesFromSingleTypeImport() {
		AliasCompiler.Result result = AliasFixture.compile("import java.util.Map;\n" + alias("Map", "Map.Entry"),
				"public Map m;");
		assertFalse(result.success());
		assertTrue(result.hasErrorContaining("(type = java.util.Map.Entry.class)"), result::errors);
	}

	@Test
	void targetQualifiedBySiblingAliasIsError() {
		AliasCompiler.Result result = AliasFixture.compile("import java.util.*;\n"
				+ alias("ME", "Map.Entry") + " " + alias("Map", "java.util.Date"), "public ME m;");
		assertFalse(result.success());
		assertTrue(result.hasErrorContaining("@Import target 'Map.Entry': 'Map' is an alias declared on this class"),
				result::errors);
	}

	@Test
	void fullyQualifiedTargetNamedLikeAliasCompiles() throws Exception {
		AliasCompiler.Result result = AliasFixture.compile(alias("Map", "java.util.Map.Entry"), "public Map m;");
		assertTrue(result.success(), result::errors);
		assertSame(java.util.Map.Entry.class, result.load(NAME).getDeclaredField("m").getType());
	}

	@Test
	void nestedAliasNamedLikeOuterTargetQualifierDoesNotCaptureIt() throws Exception {
		AliasCompiler.Result result = AliasFixture.compile("import java.util.*;\n" + alias("ME", "Map.Entry"),
				alias("Map", "java.util.Date") + " public static class In { public ME m; }");
		assertTrue(result.success(), result::errors);
		assertSame(java.util.Map.Entry.class, result.load(NAME + "$In").getDeclaredField("m").getType());
	}
}
