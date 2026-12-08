package com.etk2000.jia.javac;

import static com.etk2000.jia.javac.AliasBytecode.assertSameBytecode;
import static com.etk2000.jia.javac.AliasBytecode.date;
import static com.etk2000.jia.javac.AliasBytecode.sample;

import org.junit.jupiter.api.Test;

/** Pins the bytecode of an alias nested inside a compound type — generics, arrays, wildcards. */
class AliasBytecodeTypeShapeTest {

	@Test
	void genericTypeArgument() {
		assertSameBytecode(date().body("public java.util.List<JDate> f;"));
	}

	@Test
	void nestedGenericTypeArgument() {
		assertSameBytecode(date().body("public java.util.Map<String, java.util.List<JDate>> f;"));
	}

	@Test
	void aliasOfGenericTypeParameterized() {
		assertSameBytecode(sample().alias("AL", "java.util.ArrayList").body("public AL<String> f;"));
	}

	@Test
	void wildcardUpperBound() {
		assertSameBytecode(date().body("public java.util.List<? extends JDate> f;"));
	}

	@Test
	void wildcardLowerBound() {
		assertSameBytecode(date().body("public java.util.List<? super JDate> f;"));
	}

	@Test
	void arrayType() {
		assertSameBytecode(date().body("public JDate[] f;"));
	}

	@Test
	void multiDimensionalArrayType() {
		assertSameBytecode(date().body("public JDate[][] f;"));
	}

	@Test
	void arrayInsideGenericArgument() {
		assertSameBytecode(date().body("public java.util.List<JDate[]> f;"));
	}

	@Test
	void intersectionCastType() {
		assertSameBytecode(date()
				.body("public java.io.Serializable m(Object o) { return (JDate & java.io.Serializable) o; }"));
	}

	@Test
	void nestedTypeOfAliasedOuter() {
		assertSameBytecode(sample().alias("MP", "java.util.Map").body("public MP.Entry<String, String> f;"));
	}
}
