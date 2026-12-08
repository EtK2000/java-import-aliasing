package com.etk2000.jia.javac;

import static com.etk2000.jia.javac.AliasBytecode.assertSameBytecode;
import static com.etk2000.jia.javac.AliasBytecode.date;
import static com.etk2000.jia.javac.AliasBytecode.sample;

import org.junit.jupiter.api.Test;

class AliasBytecodeMethodReferenceTest {

	@Test
	void constructorReference() {
		assertSameBytecode(date()
				.body("public java.util.function.Supplier<java.util.Date> m() { return JDate::new; }"));
	}

	@Test
	void staticMethodReference() {
		assertSameBytecode(sample()
				.alias("JI", "java.lang.Integer")
				.body("public java.util.function.Function<String, Integer> m() { return JI::valueOf; }"));
	}

	@Test
	void unboundInstanceMethodReference() {
		assertSameBytecode(date()
				.body("public java.util.function.Function<java.util.Date, Long> m() { return JDate::getTime; }"));
	}

	@Test
	void arrayConstructorReference() {
		assertSameBytecode(date()
				.body("public java.util.function.IntFunction<java.util.Date[]> m() { return JDate[]::new; }"));
	}

	@Test
	void explicitTypeArgumentOnMethodReference() {
		assertSameBytecode(date()
				.source("pkg.Gen", "package pkg; public class Gen { public static <T> java.util.List<T> make() "
						+ "{ return java.util.List.of(); } }")
				.body("public java.util.function.Supplier<java.util.List<java.util.Date>> m() "
						+ "{ return pkg.Gen::<JDate>make; }"));
	}

	@Test
	void boundReferenceOnVariableIsUntouched() {
		assertSameBytecode(date()
				.body("public java.util.function.LongSupplier m(JDate d) { return d::getTime; }"));
	}
}
