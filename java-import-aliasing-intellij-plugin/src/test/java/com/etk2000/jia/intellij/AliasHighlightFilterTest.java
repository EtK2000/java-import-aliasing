package com.etk2000.jia.intellij;

import com.intellij.codeInsight.daemon.impl.HighlightInfo;
import com.intellij.codeInspection.reflectiveAccess.JavaReflectionMemberAccessInspection;
import com.intellij.java.codeserver.highlighting.JavaCompilationErrorBundle;
import com.intellij.lang.annotation.HighlightSeverity;
import com.intellij.psi.PsiClass;
import com.intellij.psi.PsiInstanceOfExpression;
import com.intellij.psi.PsiMethodCallExpression;
import com.intellij.psi.PsiType;
import com.intellij.psi.util.PsiTreeUtil;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class AliasHighlightFilterTest extends AliasIdeTestBase {

	public void testUnwrapAliasTypeToTarget() {
		PsiClass alias = addHost("    TAlias field;").findInnerClassByName("TAlias", false);
		assertEquals(type(myFixture.findClass("lib.Target")),
				AliasHighlightInfoFilter.unwrapAliases(type(alias)));
	}

	public void testUnwrapLeavesTargetUnchanged() {
		addHost("    TAlias field;");
		PsiType target = type(myFixture.findClass("lib.Target"));
		assertSame(target, AliasHighlightInfoFilter.unwrapAliases(target));
	}

	public void testUnwrapAliasInsideGenericArgument() {
		PsiClass alias = addHost("    TAlias field;").findInnerClassByName("TAlias", false);
		PsiClass classClass = myFixture.findClass("java.lang.Class");
		PsiType targetType = type(myFixture.findClass("lib.Target"));
		assertEquals(type(classClass, targetType),
				AliasHighlightInfoFilter.unwrapAliases(type(classClass, type(alias))));
	}

	public void testUnwrapLeavesAliasFreeGenericUnchanged() {
		addHost("    TAlias field;");
		PsiType classOfTarget = type(myFixture.findClass("java.lang.Class"), type(myFixture.findClass("lib.Target")));
		assertSame(classOfTarget, AliasHighlightInfoFilter.unwrapAliases(classOfTarget));
	}

	public void testUnwrapAliasArray() {
		PsiClass alias = addHost("    TAlias field;").findInnerClassByName("TAlias", false);
		PsiType target = type(myFixture.findClass("lib.Target"));
		assertEquals(target.createArrayType(),
				AliasHighlightInfoFilter.unwrapAliases(type(alias).createArrayType()));
	}

	public void testUnwrapLeavesUnrelatedTypeUnchanged() {
		addHost("    TAlias field;");
		PsiType string = type(myFixture.findClass("java.lang.String"));
		assertSame(string, AliasHighlightInfoFilter.unwrapAliases(string));
	}

	public void testFalsePositiveTargetAssignedToAliasVar() {
		PsiClass alias = addHost("    TAlias field;").findInnerClassByName("TAlias", false);
		PsiType target = type(myFixture.findClass("lib.Target"));
		assertTrue("`TAlias x = new Target()` is valid after unwrapping",
				AliasHighlightInfoFilter.isFalsePositiveUnderAliases(type(alias), target));
	}

	public void testFalsePositiveClassLiteralOfAlias() {
		PsiClass alias = addHost("    TAlias field;").findInnerClassByName("TAlias", false);
		PsiClass classClass = myFixture.findClass("java.lang.Class");
		PsiType classOfTarget = type(classClass, type(myFixture.findClass("lib.Target")));
		PsiType classOfAlias = type(classClass, type(alias));
		assertTrue("`Class<Target> c = TAlias.class` is valid after unwrapping",
				AliasHighlightInfoFilter.isFalsePositiveUnderAliases(classOfTarget, classOfAlias));
	}

	public void testFalsePositiveBetweenTwoAliasesOfSameTarget() {
		PsiClass host = myFixture.addClass(
				"@com.etk2000.jia.Import(type = lib.Target.class, as = \"TAlias\")\n"
						+ "@com.etk2000.jia.Import(type = lib.Target.class, as = \"UAlias\")\n"
						+ "public class TwoAliases {}\n");
		PsiType aliasT = type(host.findInnerClassByName("TAlias", false));
		PsiType aliasU = type(host.findInnerClassByName("UAlias", false));
		assertTrue("two aliases of the same target are interchangeable after unwrapping",
				AliasHighlightInfoFilter.isFalsePositiveUnderAliases(aliasU, aliasT));
	}

	public void testGenuineErrorWithAliasIsKept() {
		PsiClass alias = addHost("    TAlias field;").findInnerClassByName("TAlias", false);
		PsiType string = type(myFixture.findClass("java.lang.String"));
		assertFalse("String is not a Target even after unwrapping the alias",
				AliasHighlightInfoFilter.isFalsePositiveUnderAliases(type(alias), string));
	}

	public void testGenuineErrorWithoutAliasIsKept() {
		addHost("    TAlias field;");
		PsiType string = type(myFixture.findClass("java.lang.String"));
		PsiType target = type(myFixture.findClass("lib.Target"));
		assertFalse("no alias involved: a real mismatch must not be suppressed",
				AliasHighlightInfoFilter.isFalsePositiveUnderAliases(string, target));
	}

	public void testGenuineErrorInvariantArgumentWithAliasIsKept() {
		PsiClass alias = addHost("    TAlias field;").findInnerClassByName("TAlias", false);
		PsiClass classClass = myFixture.findClass("java.lang.Class");
		PsiType classOfAlias = type(classClass, type(alias));
		PsiType classOfString = type(classClass, type(myFixture.findClass("java.lang.String")));
		assertFalse("Class<Target> is not Class<String> after unwrapping",
				AliasHighlightInfoFilter.isFalsePositiveUnderAliases(classOfString, classOfAlias));
	}

	public void testTargetAssignedToAliasVarNotFlagged() {
		List<String> errors = highlightErrors(demoSource("    void m() { TAlias a = new lib.Target(); }"));
		assertEquals("`TAlias a = new Target()` must not be flagged: " + errors, Collections.emptyList(), errors);
	}

	public void testAliasClassLiteralAssignedToTargetClassNotFlagged() {
		List<String> errors = highlightErrors(demoSource("    Class<lib.Target> c = TAlias.class;"));
		assertEquals("`Class<Target> c = TAlias.class` must not be flagged: " + errors, Collections.emptyList(), errors);
	}

	public void testGenuineIncompatibleAssignmentInAliasClassStillFlagged() {
		List<String> errors = highlightErrors(demoSource("    void m() { TAlias a = \"str\"; }"));
		assertFalse("String assigned to an alias var is a real error and must stay: " + errors, errors.isEmpty());
	}

	public void testGenuineIncompatibleAssignmentWithoutAliasStillFlagged() {
		List<String> errors = highlightErrors(
				"public class Demo {\n"
						+ "    int x = \"s\";\n"
						+ "}\n");
		assertFalse("a real error in an alias-free class must not be suppressed: " + errors, errors.isEmpty());
	}

	public void testUninitializedAliasVariableStillFlagged() {
		List<String> errors = highlightErrors(demoSource("    void use(TAlias t) {}\n    void m() { TAlias d; use(d); }"));
		assertEquals(List.of("Variable 'd' might not have been initialized"), errors);
	}

	public void testPrivateAccessAssignedToAliasStillFlagged() {
		myFixture.addClass("package lib; public class Secret { private lib.Target t; }");
		List<String> errors = highlightErrors(demoSource(
				"    void m(lib.Secret s) { TAlias a = s.t; }"));
		assertEquals(List.of("'t' has private access in 'lib.Secret'"), errors);
	}

	public void testTargetPassedToAliasParameterNotFlagged() {
		assertEquals(List.of(), highlightErrors(demoSource(
				"    void use(TAlias t) {}\n    void m() { use(new lib.Target()); }")));
	}

	public void testTargetPassedToAliasConstructorParameterNotFlagged() {
		assertEquals(List.of(), highlightErrors(demoSource(
				"    static class Box { Box(TAlias t) {} }\n    void m() { new Box(new lib.Target()); }")));
	}

	public void testWrongArgumentToAliasParameterStillFlagged() {
		assertFalse(highlightErrors(demoSource("    void use(TAlias t) {}\n    void m() { use(\"s\"); }")).isEmpty());
	}

	public void testWrongArityToAliasParameterStillFlagged() {
		assertFalse(highlightErrors(demoSource(
				"    void use(TAlias t) {}\n    void m() { use(new lib.Target(), 1); }")).isEmpty());
	}

	public void testWrongArgumentWithoutAliasStillFlagged() {
		assertFalse(highlightErrors(demoSource("    void use(lib.Target t) {}\n    void m() { use(\"s\"); }")).isEmpty());
	}

	public void testIncompatibleTypesTemplateMatchesRenderedMessage() {
		JavaErrorTemplate template = new JavaErrorTemplate("type.incompatible", JavaErrorTemplate.ANY, JavaErrorTemplate.ANY);
		assertTrue(template.matches(JavaCompilationErrorBundle.message("type.incompatible", "lib.Target", "TAlias")));
	}

	public void testIncompatibleTypesTemplateRejectsOtherMessages() {
		JavaErrorTemplate template = new JavaErrorTemplate("type.incompatible", JavaErrorTemplate.ANY, JavaErrorTemplate.ANY);
		assertFalse(template.matches("Variable 'd' might not have been initialized"));
		assertFalse(template.matches(null));
	}

	public void testChoiceTemplateMatchesOnlyItsChoice() {
		JavaErrorTemplate implement = new JavaErrorTemplate("class.permitted.not.direct.subclass",
				JavaErrorTemplate.ANY, 2, JavaErrorTemplate.ANY);
		assertTrue(implement.matches(JavaCompilationErrorBundle.message("class.permitted.not.direct.subclass", "A", 2, "B")));
		assertFalse(implement.matches(JavaCompilationErrorBundle.message("class.permitted.not.direct.subclass", "A", 1, "B")));
	}

	private static PsiMethodCallExpression callNamed(PsiClass host, String name) {
		for (PsiMethodCallExpression call : PsiTreeUtil.findChildrenOfType(host, PsiMethodCallExpression.class)) {
			if (name.equals(call.getMethodExpression().getReferenceName())) {
				return call;
			}
		}
		fail("no call to " + name);
		return null;
	}

	public void testReflectionAliasParamWithTargetArgIsFalsePositive() {
		PsiClass host = addHost(
				"    long epoch(TAlias d) { return d.tick(); }\n"
						+ "    void r() throws Exception { Host.class.getDeclaredMethod(\"epoch\", lib.Target.class); }");
		assertTrue(AliasHighlightInfoFilter.isReflectiveAliasFalsePositive(callNamed(host, "getDeclaredMethod")));
	}

	public void testReflectionAliasParamWithAliasArgIsNotSuppressed() {
		PsiClass host = addHost(
				"    long epoch(TAlias d) { return d.tick(); }\n"
						+ "    void r() throws Exception { Host.class.getDeclaredMethod(\"epoch\", TAlias.class); }");
		assertFalse(AliasHighlightInfoFilter.isReflectiveAliasFalsePositive(callNamed(host, "getDeclaredMethod")));
	}

	public void testReflectionGenuineArgMismatchIsKept() {
		PsiClass host = addHost(
				"    long f(String s) { return 0; }\n"
						+ "    void r() throws Exception { Host.class.getDeclaredMethod(\"f\", Integer.class); }");
		assertFalse(AliasHighlightInfoFilter.isReflectiveAliasFalsePositive(callNamed(host, "getDeclaredMethod")));
	}

	public void testReflectionWrongNameIsKept() {
		PsiClass host = addHost(
				"    long epoch(TAlias d) { return d.tick(); }\n"
						+ "    void r() throws Exception { Host.class.getDeclaredMethod(\"noSuch\", lib.Target.class); }");
		assertFalse(AliasHighlightInfoFilter.isReflectiveAliasFalsePositive(callNamed(host, "getDeclaredMethod")));
	}

	public void testReflectionWrongArityIsKept() {
		PsiClass host = addHost(
				"    long epoch(TAlias d) { return d.tick(); }\n"
						+ "    void r() throws Exception { Host.class.getDeclaredMethod(\"epoch\"); }");
		assertFalse(AliasHighlightInfoFilter.isReflectiveAliasFalsePositive(callNamed(host, "getDeclaredMethod")));
	}

	public void testReflectionAliasConstructorParamIsFalsePositive() {
		PsiClass host = addHost(
				"    Host(TAlias d) {}\n"
						+ "    void r() throws Exception { Host.class.getDeclaredConstructor(lib.Target.class); }");
		assertTrue(AliasHighlightInfoFilter.isReflectiveAliasFalsePositive(callNamed(host, "getDeclaredConstructor")));
	}

	public void testNonReflectiveCallIsNotSuppressed() {
		PsiClass host = addHost(
				"    long epoch(TAlias d) { return d.tick(); }\n"
						+ "    long q() { return epoch(null); }");
		assertFalse(AliasHighlightInfoFilter.isReflectiveAliasFalsePositive(callNamed(host, "epoch")));
	}

	public void testReflectionUnknownOwnerIsKept() {
		PsiClass host = addHost(
				"    long epoch(TAlias d) { return d.tick(); }\n"
						+ "    void r(Class<?> c) throws Exception { c.getDeclaredMethod(\"epoch\", lib.Target.class); }");
		assertFalse(AliasHighlightInfoFilter.isReflectiveAliasFalsePositive(callNamed(host, "getDeclaredMethod")));
	}

	private void addRecordTargets() {
		myFixture.addClass("package lib; public record Coord(int x, int y) {}");
		myFixture.addClass("package lib; public record Box(Coord at) {}");
	}

	private static PsiInstanceOfExpression instanceOfIn(PsiClass host) {
		PsiInstanceOfExpression expression = PsiTreeUtil.findChildOfType(host, PsiInstanceOfExpression.class);
		assertNotNull("no instanceof found", expression);
		return expression;
	}

	public void testRecordAliasInstanceofAlwaysFalseIsSuppressed() {
		addRecordTargets();
		PsiClass host = myFixture.addClass(
				"@com.etk2000.jia.Import(type = lib.Coord.class, as = \"Pt\")\n"
						+ "@com.etk2000.jia.Import(type = lib.Box.class, as = \"BX\")\n"
						+ "public class Host { boolean m(Object o) { return o instanceof BX(Pt(int x, int y)); } }");
		assertTrue(AliasHighlightInfoFilter.isRecordPatternConstantConditionFalsePositive(instanceOfIn(host)));
	}

	public void testImpossibleRecordAliasInstanceofStillWarns() {
		addRecordTargets();
		PsiClass host = myFixture.addClass(
				"@com.etk2000.jia.Import(type = lib.Coord.class, as = \"Pt\")\n"
						+ "@com.etk2000.jia.Import(type = lib.Box.class, as = \"BX\")\n"
						+ "public class Host { boolean m(String s) { return s instanceof BX(Pt(int x, int y)); } }");
		assertFalse(AliasHighlightInfoFilter.isRecordPatternConstantConditionFalsePositive(instanceOfIn(host)));
	}

	public void testNonRecordAliasInstanceofIsNotTouched() {
		PsiClass host = addHost("    boolean m(Object o) { return o instanceof TAlias; }");
		assertFalse(AliasHighlightInfoFilter.isRecordPatternConstantConditionFalsePositive(instanceOfIn(host)));
	}

	public void testPlainRecordPatternIsNotTouched() {
		addRecordTargets();
		PsiClass host = myFixture.addClass(
				"public class Host { boolean m(Object o) { return o instanceof lib.Box(lib.Coord(int x, int y)); } }");
		assertFalse(AliasHighlightInfoFilter.isRecordPatternConstantConditionFalsePositive(instanceOfIn(host)));
	}

	private List<String> reflectionWarnings(String source) {
		myFixture.enableInspections(new JavaReflectionMemberAccessInspection());
		myFixture.configureByText("Demo.java", source);
		List<String> warnings = new ArrayList<>();
		for (HighlightInfo info : myFixture.doHighlighting()) {
			if (info.getSeverity() == HighlightSeverity.WARNING) {
				warnings.add(info.getDescription());
			}
		}
		return warnings;
	}

	public void testReflectionAliasParamNotFlagged() {
		List<String> warnings = reflectionWarnings(
				demoSource("    long epoch(TAlias d) { return d.tick(); }\n"
						+ "    void r() throws Exception { Demo.class.getDeclaredMethod(\"epoch\", lib.Target.class); }"));
		for (String warning : warnings) {
			assertFalse("reflective alias-param lookup must not warn: " + warnings,
					warning.contains("epoch") && warning.contains("specified argument types"));
		}
	}

	public void testReflectionGenuineMissingMethodStillFlagged() {
		List<String> warnings = reflectionWarnings(
				demoSource("    long epoch(TAlias d) { return d.tick(); }\n"
						+ "    void r() throws Exception { Demo.class.getDeclaredMethod(\"noSuch\"); }"));
		assertTrue("a genuinely missing reflective method must still warn: " + warnings,
				warnings.stream().anyMatch(warning -> warning.contains("noSuch")));
	}

	public void testReflectionGenuineArgMismatchStillFlagged() {
		List<String> warnings = reflectionWarnings(
				"public class Demo {\n"
						+ "    long f(String s) { return 0; }\n"
						+ "    void r() throws Exception { Demo.class.getDeclaredMethod(\"f\", Integer.class); }\n"
						+ "}\n");
		assertTrue("a genuine reflective arg mismatch must still warn: " + warnings,
				warnings.stream().anyMatch(warning -> warning.contains("f") && warning.contains("specified argument types")));
	}
}
