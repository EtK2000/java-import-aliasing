package com.etk2000.jia.intellij;

import com.intellij.codeInsight.daemon.impl.HighlightInfo;
import com.intellij.lang.annotation.HighlightSeverity;
import com.intellij.psi.PsiClass;
import com.intellij.psi.PsiField;
import com.intellij.psi.util.InheritanceUtil;
import com.intellij.psi.util.PsiTypesUtil;

import java.util.List;

public class AliasTargetKindTest extends AliasIdeTestBase {

	@Override
	protected void setUp() throws Exception {
		super.setUp();
		myFixture.addClass("package lib; public enum Color { RED, GREEN }");
		myFixture.addClass("package lib; public record Point(int x, int y) {}");
		myFixture.addClass("package lib; public record Box(Point p) {}");
		myFixture.addClass("package lib; import java.lang.annotation.*; "
				+ "@Target({ElementType.FIELD, ElementType.TYPE}) @Retention(RetentionPolicy.SOURCE) public @interface Marker {}");
		myFixture.addClass("package lib; public class Boxed<T> { public T get() { return null; } public void set(T t) {} }");
		myFixture.addClass("package lib; public class Util { public static long now() { return 0; } }");
	}

	public void testEnumTargetResolvesInTypePosition() {
		assertNoErrors("@com.etk2000.jia.Import(type = lib.Color.class, as = \"Col\")\n"
				+ "class H { Col c; }\n");
	}

	public void testEnumConstantAccessThroughAliasResolves() {
		assertNoErrors("@com.etk2000.jia.Import(type = lib.Color.class, as = \"Col\")\n"
				+ "class H { Object r() { return Col.RED; } }\n");
	}

	public void testStaticMethodAccessThroughAliasResolves() {
		assertNoErrors("@com.etk2000.jia.Import(type = lib.Util.class, as = \"U\")\n"
				+ "class H { long t() { return U.now(); } }\n");
	}

	public void testRecordTargetResolvesInTypePosition() {
		PsiClass host = myFixture.addClass("@com.etk2000.jia.Import(type = lib.Point.class, as = \"RP\")\n"
				+ "public class Host { RP p; }");
		PsiField field = host.findFieldByName("p", false);
		assertNotNull(field);
		PsiClass alias = PsiTypesUtil.getPsiClass(field.getType());
		assertNotNull("alias did not resolve", alias);
		assertTrue("record alias is modelled as a record so deconstruction resolves", alias.isRecord());
		assertEquals("the alias exposes the target's record components", 2, alias.getRecordComponents().length);
		assertFalse("a record alias is not a subtype of its target in the IDE model",
				InheritanceUtil.isInheritor(alias, "lib.Point"));
	}

	public void testRecordDeconstructionPatternThroughAliasResolves() {
		assertNoErrors("@com.etk2000.jia.Import(type = lib.Point.class, as = \"RP\")\n"
				+ "class H { boolean m(Object o) { return o instanceof RP(int x, int y) && x == y; } }\n");
	}

	public void testNestedRecordPatternWithAliasedComponentResolvesViaFilter() {
		assertNoErrors("@com.etk2000.jia.Import(type = lib.Point.class, as = \"RP\")\n"
				+ "@com.etk2000.jia.Import(type = lib.Box.class, as = \"BX\")\n"
				+ "class H { boolean m(Object o) { return o instanceof BX(RP(int x, int y)) && x == y; } }\n");
	}

	public void testRecordAliasIsAssignableToTarget() {
		assertNoErrors("@com.etk2000.jia.Import(type = lib.Point.class, as = \"RP\")\n"
				+ "class H { lib.Point widen(RP rp) { return rp; } }\n");
	}

	public void testAnnotationTargetUsedAsAnnotationResolves() {
		assertNoErrors("@com.etk2000.jia.Import(type = lib.Marker.class, as = \"Mk\")\n"
				+ "class H { @Mk int f; }\n");
	}

	public void testParameterizedAliasResolvesWithoutRawTypeError() {
		PsiClass host = myFixture.addClass("@com.etk2000.jia.Import(type = lib.Boxed.class, as = \"GB\")\n"
				+ "public class Host { GB<String> g; }");
		PsiClass alias = host.findInnerClassByName("GB", false);
		assertNotNull("generic alias did not resolve", alias);
		assertEquals("the alias mirrors the target's arity so GB<String> is valid", 1, alias.getTypeParameters().length);
		assertNoErrors("@com.etk2000.jia.Import(type = lib.Boxed.class, as = \"GB\")\n"
				+ "class H { GB<String> g; }\n");
	}

	public void testParameterizedAliasPropagatesTypeArgumentToMembers() {
		assertNoErrors("@com.etk2000.jia.Import(type = lib.Boxed.class, as = \"GB\")\n"
				+ "class H { GB<String> g; String s() { return g.get(); } }\n");
	}

	public void testParameterizedAliasUnwrapsWithItsOwnArguments() {
		PsiClass host = myFixture.addClass("@com.etk2000.jia.Import(type = lib.Boxed.class, as = \"GB\")\n"
				+ "public class Host { GB<String> g; }");
		PsiClass string = myFixture.findClass("java.lang.String");
		assertEquals(type(myFixture.findClass("lib.Boxed"), type(string)),
				AliasHighlightInfoFilter.unwrapAliases(field(host, "g").getType()));
	}

	public void testTargetAssignedToParameterizedAliasNotFlagged() {
		assertNoErrors("@com.etk2000.jia.Import(type = lib.Boxed.class, as = \"GB\")\n"
				+ "class H { void m() { GB<String> g = new lib.Boxed<String>(); } }\n");
	}

	public void testTargetWithOtherArgumentAssignedToParameterizedAliasStillFlagged() {
		assertErrors("@com.etk2000.jia.Import(type = lib.Boxed.class, as = \"GB\")\n"
				+ "class H { void m() { GB<String> g = new lib.Boxed<Integer>(); } }\n");
	}

	public void testRawTargetAssignedToRawAliasNotFlagged() {
		assertNoErrors("@com.etk2000.jia.Import(type = lib.Boxed.class, as = \"GB\")\n"
				+ "class H { void m() { GB g = new lib.Boxed(); } }\n");
	}

	public void testTargetAssignedToWildcardAliasNotFlagged() {
		assertNoErrors("@com.etk2000.jia.Import(type = lib.Boxed.class, as = \"GB\")\n"
				+ "class H { void m() { GB<?> g = new lib.Boxed<String>(); } }\n");
	}

	public void testTwoParameterAliasKeepsArgumentOrder() {
		myFixture.addClass("package lib; public class Pair<A, B> {}");
		assertNoErrors("@com.etk2000.jia.Import(type = lib.Pair.class, as = \"P\")\n"
				+ "class H { void m() { P<String, Integer> p = new lib.Pair<String, Integer>(); } }\n");
	}

	public void testTwoParameterAliasWithSwappedArgumentsStillFlagged() {
		myFixture.addClass("package lib; public class Pair<A, B> {}");
		assertErrors("@com.etk2000.jia.Import(type = lib.Pair.class, as = \"P\")\n"
				+ "class H { void m() { P<String, Integer> p = new lib.Pair<Integer, String>(); } }\n");
	}

	public void testNestedClassTargetResolves() {
		assertNoErrors("@com.etk2000.jia.Import(type = java.util.Map.Entry.class, as = \"ME\")\n"
				+ "class H { ME<String, String> e; }\n");
	}

	public void testTwoAliasesForSameTargetBothResolve() {
		assertNoErrors("@com.etk2000.jia.Import(type = lib.Target.class, as = \"A1\")\n"
				+ "@com.etk2000.jia.Import(type = lib.Target.class, as = \"A2\")\n"
				+ "class H { A1 a; A2 b; }\n");
	}

	private void assertNoErrors(String source) {
		myFixture.configureByText("H.java", source);
		List<HighlightInfo> errors = myFixture.doHighlighting(HighlightSeverity.ERROR);
		assertTrue("expected no error highlights but got: " + describe(errors), errors.isEmpty());
	}

	private void assertErrors(String source) {
		myFixture.configureByText("H.java", source);
		assertFalse("expected the genuine error to stay", myFixture.doHighlighting(HighlightSeverity.ERROR).isEmpty());
	}

	private static String describe(List<HighlightInfo> errors) {
		StringBuilder text = new StringBuilder();
		for (HighlightInfo info : errors) {
			text.append('[').append(info.getText()).append(" -> ").append(info.getDescription()).append(']');
		}
		return text.toString();
	}
}
