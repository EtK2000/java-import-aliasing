package com.etk2000.jia.javac;

import static com.etk2000.jia.javac.AliasBytecode.assertSameBytecode;
import static com.etk2000.jia.javac.AliasBytecode.color;
import static com.etk2000.jia.javac.AliasBytecode.date;
import static com.etk2000.jia.javac.AliasBytecode.point;
import static com.etk2000.jia.javac.AliasBytecode.sample;
import static com.etk2000.jia.javac.AliasFixture.BOX;

import org.junit.jupiter.api.Test;

class AliasBytecodeExpressionTest {

	@Test
	void objectCreation() {
		assertSameBytecode(date().body("public Object m() { return new JDate(); }"));
	}

	@Test
	void objectCreationDiamond() {
		assertSameBytecode(sample()
				.alias("AL", "java.util.ArrayList")
				.body("public java.util.ArrayList<String> m() { return new AL<>(); }"));
	}

	@Test
	void anonymousClassCreation() {
		assertSameBytecode(sample()
				.alias("JRun", "java.lang.Runnable")
				.body("public Object m() { return new JRun() { public void run() {} }; }"));
	}

	@Test
	void genericConstructorTypeArgument() {
		assertSameBytecode(date()
				.source("pkg.Gen", "package pkg; public class Gen { public <T> Gen() {} }")
				.body("public Object m() { return new <JDate>pkg.Gen(); }"));
	}

	@Test
	void arrayCreation() {
		assertSameBytecode(date().body("public Object m() { return new JDate[0]; }"));
	}

	@Test
	void arrayCreationWithInitializer() {
		assertSameBytecode(date().body("public Object m() { return new JDate[] { null }; }"));
	}

	@Test
	void castToAlias() {
		assertSameBytecode(date().body("public long m(Object o) { return ((JDate) o).getTime(); }"));
	}

	@Test
	void castToGenericWithAlias() {
		assertSameBytecode(date()
				.body("public java.util.List<java.util.Date> m(Object o) { return (java.util.List<JDate>) o; }"));
	}

	@Test
	void classLiteral() {
		assertSameBytecode(date().body("public Class<?> m() { return JDate.class; }"));
	}

	@Test
	void staticMethodInvocation() {
		assertSameBytecode(sample()
				.alias("JI", "java.lang.Integer")
				.body("public int m() { return JI.parseInt(\"42\"); }"));
	}

	@Test
	void staticFieldAccess() {
		assertSameBytecode(sample().alias("JI", "java.lang.Integer").body("public int m() { return JI.MAX_VALUE; }"));
	}

	@Test
	void enumConstantAccess() {
		assertSameBytecode(color().body("public Object m() { return Col.RED; }"));
	}

	@Test
	void classicInstanceof() {
		assertSameBytecode(date().body("public boolean m(Object o) { return o instanceof JDate; }"));
	}

	@Test
	void instanceofBindingPattern() {
		assertSameBytecode(date().body("public boolean m(Object o) { return o instanceof JDate d && d.getTime() > 0L; }"));
	}

	@Test
	void switchTypePattern() {
		assertSameBytecode(date()
				.body("public int m(Object o) { return switch (o) { case JDate d -> 1; default -> 0; }; }"));
	}

	@Test
	void recordDeconstructionPattern() {
		assertSameBytecode(point().body("public boolean m(Object o) { return o instanceof RP(int x, int y) && x == y; }"));
	}

	@Test
	void nestedRecordDeconstructionPattern() {
		assertSameBytecode(point()
				.alias("BX", "pkg.Box")
				.source("pkg.Box", BOX)
				.body("public boolean m(Object o) { return o instanceof BX(RP(int x, int y)) && x == y; }"));
	}

	@Test
	void switchRecordDeconstructionPattern() {
		assertSameBytecode(point()
				.body("public int m(Object o) { return switch (o) { case RP(int x, int y) -> x + y; default -> -1; }; }"));
	}

	@Test
	void qualifiedEnumConstantCaseLabel() {
		assertSameBytecode(color()
				.body("public int m(pkg.Color c) { return switch (c) { case Col.RED -> 1; case Col.GREEN -> 2; }; }"));
	}

	@Test
	void explicitMethodTypeArgument() {
		assertSameBytecode(date().body(
				"public java.util.List<java.util.Date> m() { return java.util.Collections.<JDate>emptyList(); }"));
	}

	@Test
	void throwExpression() {
		assertSameBytecode(sample()
				.alias("JRt", "java.lang.RuntimeException")
				.body("public void m() { throw new JRt(\"x\"); }"));
	}
}
