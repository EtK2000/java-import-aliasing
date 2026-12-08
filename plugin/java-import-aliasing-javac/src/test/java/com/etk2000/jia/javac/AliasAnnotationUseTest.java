package com.etk2000.jia.javac;

import static com.etk2000.jia.javac.AliasFixture.NAME;
import static com.etk2000.jia.javac.AliasFixture.alias;
import static com.etk2000.jia.javac.AliasFixture.annotationType;
import static com.etk2000.jia.javac.AliasFixture.compile;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.annotation.Annotation;
import java.util.Map;

import org.junit.jupiter.api.Test;

class AliasAnnotationUseTest {

	@Test
	void aliasUsedAsMarkerAnnotationIsRewritten() throws Exception {
		AliasCompiler.Result result = compile(alias("Mk", "pkg.Marker"), "@Mk public int f;",
				Map.of("pkg.Marker", annotationType("Marker", "")));
		assertTrue(result.success(), result::errors);
		Annotation[] present = result.load(NAME).getDeclaredField("f").getDeclaredAnnotations();
		assertEquals(1, present.length);
		assertEquals("pkg.Marker", present[0].annotationType().getName());
	}

	@Test
	void aliasUsedAsAnnotationWithElementIsRewritten() throws Exception {
		AliasCompiler.Result result = compile(alias("Nm", "pkg.Named"), "@Nm(\"hi\") public int f;",
				Map.of("pkg.Named", annotationType("Named", "String value();")));
		assertTrue(result.success(), result::errors);
		Annotation[] present = result.load(NAME).getDeclaredField("f").getDeclaredAnnotations();
		assertEquals(1, present.length);
		assertEquals("pkg.Named", present[0].annotationType().getName());
		assertEquals("hi", present[0].annotationType().getMethod("value").invoke(present[0]));
	}
}
