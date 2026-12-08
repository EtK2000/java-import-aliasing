package com.etk2000.jia.javac;

import static com.etk2000.jia.javac.AliasFixture.NAME;
import static com.etk2000.jia.javac.AliasFixture.alias;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import java.lang.reflect.TypeVariable;
import java.util.List;
import java.util.Map;

import javax.tools.Diagnostic;

/** The rewrite follows Java's own scoping: variables obscure, nearer types hide, and expansions are never re-read. */
class AliasShadowingTest {

	private static final String SB = alias("SB", "java.lang.StringBuilder");
	private static final String JDATE = alias("JDate", "java.util.Date");
	private static final String HIDDEN = "is hidden by a nearer declaration where alias";

	@Test
	void fieldNamedLikeAliasWinsAsQualifier() throws Exception {
		AliasCompiler.Result result = AliasFixture.compile(SB,
				"public SB SB = new SB(\"ab\"); public int m() { return SB.length(); }");
		assertReturns(2, result);
		assertSame(StringBuilder.class, result.load(NAME).getDeclaredField("SB").getType());
	}

	@Test
	void localNamedLikeAliasWinsAsQualifier() throws Exception {
		assertReturns(2, AliasFixture.compile(SB, "public int m() { SB SB = new SB(\"ab\"); return SB.length(); }"));
	}

	@Test
	void parameterNamedLikeAliasWinsAsQualifier() throws Exception {
		assertReturns(2, AliasFixture.compile(SB,
				"public int m() { return len(new SB(\"ab\")); } int len(SB SB) { return SB.length(); }"));
	}

	@Test
	void lambdaParameterNamedLikeAliasWinsAsQualifier() throws Exception {
		assertReturns(2, AliasFixture.compile(SB, "public int m() { java.util.function.ToIntFunction<SB> f = "
				+ "SB -> SB.length(); return f.applyAsInt(new SB(\"ab\")); }"));
	}

	@Test
	void catchParameterNamedLikeAliasWinsAsQualifier() throws Exception {
		assertReturns("x", AliasFixture.compile(alias("RE", "java.lang.RuntimeException"),
				"public String m() { try { throw new RE(\"x\"); } catch (RE RE) { return RE.getMessage(); } }"));
	}

	@Test
	void patternBindingNamedLikeAliasWinsAsQualifier() throws Exception {
		assertReturns(2, AliasFixture.compile(SB,
				"public int m() { Object o = new SB(\"ab\"); return o instanceof SB SB ? SB.length() : 0; }"));
	}

	@Test
	void forEachVariableNamedLikeAliasWinsAsQualifier() throws Exception {
		assertReturns(2, AliasFixture.compile(SB, "public int m() { int n = 0; "
				+ "for (SB SB : java.util.List.of(new SB(\"ab\"))) n += SB.length(); return n; }"));
	}

	@Test
	void resourceNamedLikeAliasWinsAsQualifier() throws Exception {
		assertReturns("ab", AliasFixture.compile(alias("SW", "java.io.StringWriter"),
				"public String m() throws Exception { try (SW SW = new SW()) { SW.write(\"ab\"); return SW.toString(); } }"));
	}

	@Test
	void enumConstantNamedLikeAliasWinsAsQualifier() throws Exception {
		assertReturns(2, AliasFixture.compile(SB,
				"enum E { SB; int len() { return SB.name().length(); } } public int m() { return E.SB.len(); }"));
	}

	@Test
	void recordComponentNamedLikeAliasWinsAsQualifier() throws Exception {
		assertReturns(2, AliasFixture.compile(SB, "record R(SB SB) { int len() { return SB.length(); } } "
				+ "public int m() { return new R(new SB(\"ab\")).len(); }"));
	}

	@Test
	void outerFieldNamedLikeAliasWinsInNestedClass() throws Exception {
		assertReturns(2, AliasFixture.compile(SB, "public SB SB = new SB(\"ab\"); "
				+ "class In { int len() { return SB.length(); } } public int m() { return new In().len(); }"));
	}

	@Test
	void staticallyImportedFieldNamedLikeAliasWinsAsQualifier() throws Exception {
		assertReturns(2, AliasFixture.compile("import static java.lang.System.out;\n"
				+ alias("out", "java.io.PrintStream"), "public int m() { out.flush(); return 2; }"));
	}

	@Test
	void variableNamedLikeAliasWinsAsMethodReferenceReceiver() throws Exception {
		assertReturns(2, AliasFixture.compile(SB, "public int m() { SB SB = new SB(\"ab\"); "
				+ "java.util.function.IntSupplier s = SB::length; return s.getAsInt(); }"));
	}

	@Test
	void classLiteralIgnoresVariableNamedLikeAlias() throws Exception {
		assertReturns(StringBuilder.class, AliasFixture.compile(SB,
				"public SB SB = new SB(); public Class<?> m() { return SB.class; }"));
	}

	@Test
	void localDeclaredLaterDoesNotObscureEarlierUse() throws Exception {
		assertReturns(2, AliasFixture.compile(alias("Int", "java.lang.Integer"),
				"public int m() { int a = Int.parseInt(\"2\"); Int Int = 0; return a + Int; }"));
	}

	@Test
	void localInSiblingBlockDoesNotObscure() throws Exception {
		assertReturns(2, AliasFixture.compile(alias("Int", "java.lang.Integer"),
				"public int m() { { Int Int = 1; } return Int.parseInt(\"2\"); }"));
	}

	@Test
	void methodTypeParameterHidesAlias() throws Exception {
		assertReturns("a", AliasFixture.compile(JDATE,
				"public <JDate> JDate id(JDate x) { return x; } public Object m() { return id(\"a\"); }"));
	}

	@Test
	void classTypeParameterHidesAlias() throws Exception {
		AliasCompiler.Result result = AliasFixture.compile(JDATE, "public static class G<JDate> { public JDate v; }");
		assertTrue(result.success(), result::errors);
		assertInstanceOf(TypeVariable.class, result.load(NAME + "$G").getDeclaredField("v").getGenericType());
	}

	@Test
	void localClassHidesAlias() throws Exception {
		AliasCompiler.Result result = AliasFixture.compile(JDATE,
				"public String m() { class JDate { } return new JDate().getClass().getName(); }");
		assertReturns(NAME + "$1JDate", result);
	}

	@Test
	void memberClassOfNestedClassHidesOuterAlias() throws Exception {
		AliasCompiler.Result result = AliasFixture.compile(JDATE,
				"public static class In { public static class JDate {} public JDate d; }");
		assertTrue(result.success(), result::errors);
		assertSame(result.load(NAME + "$In$JDate"), result.load(NAME + "$In").getDeclaredField("d").getType());
	}

	@Test
	void memberClassNamedLikeAliasOnSameClassIsError() {
		AliasCompiler.Result result = AliasFixture.compile(JDATE, "static class JDate {} public JDate d;");
		assertFalse(result.success());
		assertTrue(result.hasErrorContaining("Alias 'JDate' clashes with the type 'JDate' declared in 'Fixture'"), result::errors);
	}

	@Test
	void arrayClassLiteralIsRewritten() throws Exception {
		assertReturns(java.util.Date[].class, AliasFixture.compile(JDATE, "public Class<?> m() { return JDate[].class; }"));
	}

	@Test
	void twoDimensionalArrayClassLiteralIsRewritten() throws Exception {
		assertReturns(java.util.Date[][].class,
				AliasFixture.compile(JDATE, "public Class<?> m() { return JDate[][].class; }"));
	}

	@Test
	void hostAnnotationDoesNotSeeHostsOwnAlias() {
		AliasCompiler.Result result = AliasFixture.compile(JDATE + " @pkg.Anno(JDate.class)", "",
				Map.of("pkg.Anno", "package pkg; public @interface Anno { Class<?> value(); }"));
		assertFalse(result.success());
		assertTrue(result.hasErrorContaining("JDate"), result::errors);
	}

	@Test
	void hostQualifiedAliasIsNotAnAlias() {
		AliasCompiler.Result result = AliasFixture.compile(JDATE, "public Fixture.JDate d;");
		assertFalse(result.success());
		assertTrue(result.hasErrorContaining("JDate"), result::errors);
	}

	@Test
	void inheritedFieldNamedLikeAliasIsNotSeen() {
		AliasCompiler.Result result = AliasFixture.compile(SB,
				"static class Sub extends pkg.Base { int len() { return SB.length(); } }",
				Map.of("pkg.Base", "package pkg; public class Base { public StringBuilder SB = new StringBuilder(); }"));
		assertFalse(result.success(), "an inherited field is invisible at parse time, so the qualifier is still rewritten");
	}

	@Test
	void memberClassNamedLikeTargetLeadingNameIsError() {
		AliasCompiler.Result result = AliasFixture.compile("import pkg.Node;\n" + alias("N", "Node"),
				"static class Node {} public N root;", Map.of("pkg.Node", "package pkg; public class Node {}"));
		assertFalse(result.success());
		assertTrue(result.hasErrorContaining(HIDDEN), result::errors);
	}

	@Test
	void capturedTargetIsReportedOnceOnTheImport() {
		AliasCompiler.Result result = AliasFixture.compile("import pkg.Node;\n" + alias("N", "Node"),
				"static class Node {} public N a; public N b;", Map.of("pkg.Node", "package pkg; public class Node {}"));
		List<Long> lines = result.diagnostics().stream()
				.filter(d -> String.valueOf(d.getMessage(null)).contains(HIDDEN))
				.map(Diagnostic::getLineNumber)
				.toList();
		assertEquals(List.of(3L), lines, result::errors);
	}

	@Test
	void typeParameterNamedLikeTargetLeadingNameIsError() {
		AliasCompiler.Result result = AliasFixture.compile("import java.util.Date;\n" + alias("D", "Date"),
				"public <Date> void g(D d) { }");
		assertFalse(result.success());
		assertTrue(result.hasErrorContaining(HIDDEN), result::errors);
	}

	@Test
	void localClassNamedLikeTargetLeadingNameIsError() {
		AliasCompiler.Result result = AliasFixture.compile("import java.util.Date;\n" + alias("D", "Date"),
				"public void m() { class Date { } D d = null; }");
		assertFalse(result.success());
		assertTrue(result.hasErrorContaining(HIDDEN), result::errors);
	}

	@Test
	void variableNamedLikeTargetLeadingNameIsErrorAsQualifier() {
		AliasCompiler.Result result = AliasFixture.compile(alias("I", "Integer"),
				"public int m() { String Integer = \"x\"; return I.parseInt(\"2\"); }");
		assertFalse(result.success());
		assertTrue(result.hasErrorContaining(HIDDEN), result::errors);
	}

	@Test
	void variableNamedLikeTargetLeadingNameIsHarmlessInTypePosition() throws Exception {
		assertReturns(2, AliasFixture.compile(alias("I", "Integer"),
				"public int m() { String Integer = \"x\"; I i = 2; return i; }"));
	}

	@Test
	void typeDeclaredOutsideTheAliasOwnerDoesNotHideTarget() throws Exception {
		AliasCompiler.Result result = AliasFixture.compile("", "public static class Node {} "
				+ alias("N", "Node") + " public static class In { public N n; }");
		assertTrue(result.success(), result::errors);
		assertSame(result.load(NAME + "$Node"), result.load(NAME + "$In").getDeclaredField("n").getType());
	}

	@Test
	void nestedAliasOfOuterAliasResolvesThroughTheChain() throws Exception {
		AliasCompiler.Result result = AliasFixture.compile(JDATE,
				alias("D", "JDate") + " public static class In { public D d; }");
		assertTrue(result.success(), result::errors);
		assertSame(java.util.Date.class, result.load(NAME + "$In").getDeclaredField("d").getType());
	}

	@Test
	void aliasOfSiblingAliasIsError() {
		AliasCompiler.Result result = AliasFixture.compile(JDATE + " " + alias("D", "JDate"), "public D d;");
		assertFalse(result.success());
		assertTrue(result.hasErrorContaining("@Import target 'JDate': 'JDate' is an alias declared on this class"),
				result::errors);
	}

	private static void assertReturns(Object expected, AliasCompiler.Result result) throws Exception {
		assertTrue(result.success(), result::errors);
		assertEquals(expected, AliasFixture.invoke(result, "m"));
	}
}
