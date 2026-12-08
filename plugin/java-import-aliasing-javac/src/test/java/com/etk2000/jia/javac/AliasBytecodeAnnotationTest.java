package com.etk2000.jia.javac;

import static com.etk2000.jia.javac.AliasBytecode.assertSameBytecode;
import static com.etk2000.jia.javac.AliasBytecode.date;
import static com.etk2000.jia.javac.AliasBytecode.sample;
import static com.etk2000.jia.javac.AliasFixture.annotationType;

import org.junit.jupiter.api.Test;

/** Pins the bytecode of an alias standing in for an annotation type, or named inside an annotation. */
class AliasBytecodeAnnotationTest {

	private static final String MARKER = annotationType("Marker", "");
	private static final String NAMED = annotationType("Named", "String value();");
	private static final String CLASS_VALUE = annotationType("ClassVal", "Class<?> value();");

	@Test
	void aliasAsAnnotationOnField() {
		assertSameBytecode(sample()
				.alias("Mk", "pkg.Marker")
				.source("pkg.Marker", MARKER)
				.body("@Mk public int f;"));
	}

	@Test
	void aliasAsAnnotationWithElementValue() {
		assertSameBytecode(sample()
				.alias("Nm", "pkg.Named")
				.source("pkg.Named", NAMED)
				.body("@Nm(\"hi\") public int f;"));
	}

	@Test
	void aliasClassLiteralAsAnnotationElementValue() {
		assertSameBytecode(date()
				.alias("CV", "pkg.ClassVal")
				.source("pkg.ClassVal", CLASS_VALUE)
				.body("@CV(JDate.class) public int f;"));
	}
}
