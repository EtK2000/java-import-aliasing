package com.etk2000.jia.javac;

import static com.etk2000.jia.javac.AliasBytecode.assertSameBytecode;
import static com.etk2000.jia.javac.AliasBytecode.date;
import static com.etk2000.jia.javac.AliasBytecode.sample;

import org.junit.jupiter.api.Test;

class AliasBytecodeDeclarationTest {

	@Test
	void instanceFieldType() {
		assertSameBytecode(date().body("public JDate f;"));
	}

	@Test
	void staticFieldType() {
		assertSameBytecode(date().body("public static JDate f;"));
	}

	@Test
	void methodParameterType() {
		assertSameBytecode(date().body("public long m(JDate d) { return d.getTime(); }"));
	}

	@Test
	void methodReturnType() {
		assertSameBytecode(date().body("public JDate m() { return null; }"));
	}

	@Test
	void constructorParameterType() {
		assertSameBytecode(date().body("public JDate d; public Fixture(JDate d) { this.d = d; }"));
	}

	@Test
	void localVariableType() {
		assertSameBytecode(date().body("public long m() { JDate d = new JDate(1L); return d.getTime(); }"));
	}

	@Test
	void catchParameterType() {
		assertSameBytecode(sample()
				.alias("JEx", "java.io.IOException")
				.body("""
						public void m() { try { g(); } catch (JEx e) {} }
						void g() throws java.io.IOException {}"""));
	}

	@Test
	void multiCatchUnionType() {
		assertSameBytecode(sample()
				.alias("JEx", "java.io.IOException")
				.alias("JRt", "java.lang.RuntimeException")
				.body("""
						public void m() { try { g(); } catch (JEx | JRt e) {} }
						void g() throws java.io.IOException {}"""));
	}

	@Test
	void enhancedForVariableType() {
		assertSameBytecode(date().body(
				"public int m(java.util.List<java.util.Date> l) { int n = 0; for (JDate d : l) n++; return n; }"));
	}

	@Test
	void tryWithResourcesVariableType() {
		assertSameBytecode(sample()
				.alias("SR", "java.io.StringReader")
				.body("public int m() throws java.io.IOException { try (SR r = new SR(\"x\")) { return r.read(); } }"));
	}

	@Test
	void lambdaExplicitParameterType() {
		assertSameBytecode(date()
				.body("public java.util.function.Consumer<java.util.Date> m() { return (JDate d) -> {}; }"));
	}

	@Test
	void recordComponentType() {
		assertSameBytecode(date().header("public record Fixture(JDate d)"));
	}
}
