package com.etk2000.jia.javac;

import static com.etk2000.jia.javac.AliasFixture.COLOR;
import static com.etk2000.jia.javac.AliasFixture.MARKER;
import static com.etk2000.jia.javac.AliasFixture.NAME;
import static com.etk2000.jia.javac.AliasFixture.POINT;
import static com.etk2000.jia.javac.AliasFixture.alias;
import static com.etk2000.jia.javac.AliasFixture.compile;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.ParameterizedType;
import java.util.Map;

import org.junit.jupiter.api.Test;

class AliasTargetKindTest {

	@Test
	void enumTargetInTypePositionIsRewritten() throws Exception {
		AliasCompiler.Result result = compile(alias("Col", "pkg.Color"), "public Col c;", Map.of("pkg.Color", COLOR));
		assertTrue(result.success(), result::errors);
		assertEquals("pkg.Color", result.load(NAME).getDeclaredField("c").getType().getName());
	}

	@Test
	void recordTargetInTypePositionIsRewritten() throws Exception {
		AliasCompiler.Result result = compile(alias("RP", "pkg.Point"), "public RP p;", Map.of("pkg.Point", POINT));
		assertTrue(result.success(), result::errors);
		assertEquals("pkg.Point", result.load(NAME).getDeclaredField("p").getType().getName());
	}

	@Test
	void annotationTargetUsedAsPlainTypeIsRewritten() throws Exception {
		AliasCompiler.Result result = compile(alias("Mk", "pkg.Marker"), "public Mk m;", Map.of("pkg.Marker", MARKER));
		assertTrue(result.success(), result::errors);
		assertEquals("pkg.Marker", result.load(NAME).getDeclaredField("m").getType().getName());
	}

	@Test
	void genericTargetUsedRawIsRewritten() throws Exception {
		AliasCompiler.Result result = compile(alias("AL", "java.util.ArrayList"), "public AL f;");
		assertTrue(result.success(), result::errors);
		assertSame(java.util.ArrayList.class, result.load(NAME).getDeclaredField("f").getType());
	}

	@Test
	void genericTargetParameterizedOnAliasIsRewritten() throws Exception {
		AliasCompiler.Result result = compile(alias("AL", "java.util.ArrayList"), "public AL<String> f;");
		assertTrue(result.success(), result::errors);
		ParameterizedType type = (ParameterizedType) result.load(NAME).getDeclaredField("f").getGenericType();
		assertSame(java.util.ArrayList.class, type.getRawType());
		assertSame(String.class, type.getActualTypeArguments()[0]);
	}

	@Test
	void nestedClassTargetIsRewritten() throws Exception {
		AliasCompiler.Result result = compile(alias("ME", "java.util.Map.Entry"), "public ME<String, String> f;");
		assertTrue(result.success(), result::errors);
		assertSame(java.util.Map.Entry.class, result.load(NAME).getDeclaredField("f").getType());
	}

	@Test
	void twoAliasesForTheSameTargetBothRewrite() throws Exception {
		AliasCompiler.Result result = compile(alias("D1", "java.util.Date") + "\n" + alias("D2", "java.util.Date"),
				"public D1 a; public D2 b;");
		assertTrue(result.success(), result::errors);
		assertSame(java.util.Date.class, result.load(NAME).getDeclaredField("a").getType());
		assertSame(java.util.Date.class, result.load(NAME).getDeclaredField("b").getType());
	}
}
