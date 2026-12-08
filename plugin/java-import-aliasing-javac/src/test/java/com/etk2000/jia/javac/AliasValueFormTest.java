package com.etk2000.jia.javac;

import static com.etk2000.jia.javac.AliasFixture.NAME;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import java.util.Map;

/** {@code as} is read straight off the parse tree, so only a string literal works. */
class AliasValueFormTest {

	private static final String LITERAL_REQUIRED = "@Import 'as' must be a string literal; constants aren't supported, "
			+ "because aliases are applied before constants are evaluated";

	private static final Map<String, String> NAMES = Map.of("pkg.Names",
			"package pkg; public final class Names { public static final String DATE = \"JDate\"; }");

	@Test
	void qualifiedConstantIsError() {
		AliasCompiler.Result result = AliasFixture.compile(
				"@com.etk2000.jia.Import(type = java.util.Date.class, as = pkg.Names.DATE)", "", NAMES);
		assertFalse(result.success());
		assertTrue(result.hasErrorContaining(LITERAL_REQUIRED), result::errors);
	}

	@Test
	void simpleNameConstantIsError() {
		AliasCompiler.Result result = AliasFixture.compile(
				"import static pkg.Names.DATE;\n@com.etk2000.jia.Import(type = java.util.Date.class, as = DATE)", "", NAMES);
		assertFalse(result.success());
		assertTrue(result.hasErrorContaining(LITERAL_REQUIRED), result::errors);
	}

	@Test
	void parenthesizedLiteralIsError() {
		AliasCompiler.Result result = AliasFixture.compile(
				"@com.etk2000.jia.Import(type = java.util.Date.class, as = (\"JDate\"))", "");
		assertFalse(result.success());
		assertTrue(result.hasErrorContaining(LITERAL_REQUIRED), result::errors);
	}

	@Test
	void concatenatedLiteralsAreFoldedByTheParser() throws Exception {
		AliasCompiler.Result result = AliasFixture.compile(
				"@com.etk2000.jia.Import(type = java.util.Date.class, as = \"J\" + \"Date\")", "public JDate f;");
		assertTrue(result.success(), result::errors);
		assertSame(java.util.Date.class, result.load(NAME).getDeclaredField("f").getType());
	}
}
