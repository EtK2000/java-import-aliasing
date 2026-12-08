package com.etk2000.jia.javac;

import static com.etk2000.jia.javac.AliasFixture.COLOR;
import static com.etk2000.jia.javac.AliasFixture.alias;
import static com.etk2000.jia.javac.AliasFixture.compile;
import static com.etk2000.jia.javac.AliasFixture.invoke;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;

import org.junit.jupiter.api.Test;

class AliasMemberAccessTest {

	@Test
	void classLiteralThroughAliasIsRewritten() throws Exception {
		AliasCompiler.Result result = compile(alias("JDate", "java.util.Date"),
				"public Class<?> c() { return JDate.class; }");
		assertTrue(result.success(), result::errors);
		assertSame(java.util.Date.class, invoke(result, "c"));
	}

	@Test
	void enumConstantThroughAliasIsRewritten() throws Exception {
		AliasCompiler.Result result = compile(alias("Col", "pkg.Color"), "public Object r() { return Col.RED; }",
				Map.of("pkg.Color", COLOR));
		assertTrue(result.success(), result::errors);
		assertEquals("RED", invoke(result, "r").toString());
	}

	@Test
	void staticMethodThroughAliasIsRewritten() throws Exception {
		AliasCompiler.Result result = compile(alias("JI", "java.lang.Integer"),
				"public int p() { return JI.parseInt(\"42\"); }");
		assertTrue(result.success(), result::errors);
		assertEquals(42, invoke(result, "p"));
	}

	@Test
	void staticFieldThroughAliasIsRewritten() throws Exception {
		AliasCompiler.Result result = compile(alias("JI", "java.lang.Integer"),
				"public int m() { return JI.MAX_VALUE; }");
		assertTrue(result.success(), result::errors);
		assertEquals(Integer.MAX_VALUE, invoke(result, "m"));
	}
}
