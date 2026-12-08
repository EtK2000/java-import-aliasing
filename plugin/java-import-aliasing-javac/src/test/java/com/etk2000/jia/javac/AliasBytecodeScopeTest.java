package com.etk2000.jia.javac;

import static com.etk2000.jia.javac.AliasBytecode.assertSameBytecode;
import static com.etk2000.jia.javac.AliasBytecode.date;
import static com.etk2000.jia.javac.AliasBytecode.sample;

import org.junit.jupiter.api.Test;

/**
 * Pins the bytecode of an alias reaching into a nested scope. Every class file the compile emits is
 * compared, so the nested, local and anonymous classes are pinned alongside the outer one.
 */
class AliasBytecodeScopeTest {

	@Test
	void nestedClassInheritsOuterAlias() {
		assertSameBytecode(date().body("public static class In { public JDate f; }"));
	}

	@Test
	void nestedClassOverridesAlias() {
		assertSameBytecode(sample()
				.alias("D", "java.util.Date")
				.body("""
						public D outer;
						@com.etk2000.jia.Import(type = java.sql.Date.class, as = "D") public static class In { public D inner; }""")
				.targetBody("""
						public java.util.Date outer;
						public static class In { public java.sql.Date inner; }"""));
	}

	@Test
	void localClassInheritsAlias() {
		assertSameBytecode(date().body("public void m() { class Local { JDate f; } new Local(); }"));
	}

	@Test
	void anonymousClassBodyUsesAlias() {
		assertSameBytecode(date().body(
				"public Object m() { return new Runnable() { public void run() { JDate d = new JDate(0L); } }; }"));
	}

	@Test
	void unusedAliasDeclarationLeavesNoTrace() {
		assertSameBytecode(date().body("public int f;"));
	}
}
