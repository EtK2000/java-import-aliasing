package com.etk2000.jia.intellij;

import com.intellij.codeInsight.daemon.impl.HighlightInfo;
import com.intellij.lang.annotation.HighlightSeverity;
import com.intellij.psi.PsiClassType;
import com.intellij.psi.PsiFile;
import com.intellij.psi.PsiMethod;
import com.intellij.psi.PsiModifier;
import com.intellij.psi.PsiParameter;

import java.util.Arrays;
import java.util.List;

/** An alias's constructors carry the target constructor's {@code throws} list and access, as javac's rewrite does. */
public class AliasConstructorTest extends AliasIdeTestBase {

	@Override
	protected void setUp() throws Exception {
		super.setUp();
		myFixture.addClass("package lib; public class Thrower { "
				+ "public Thrower(String p) throws java.io.IOException, InterruptedException {} }");
		myFixture.addClass("package lib; public class Prot { protected Prot() {} Prot(int x) {} }");
		myFixture.addClass("package lib; public class Priv { public Priv() {} private Priv(int x) {} }");
		myFixture.addClass("package lib; public @interface Importance {}");
		myFixture.addClass("package lib; public class Annotated { public Annotated(@Importance int a, long b) {} }");
		myFixture.addClass("package lib; public class Old { @Deprecated public Old() {} }");
	}

	public void testCaughtConstructorExceptionIsNotFlaggedAsNeverThrown() {
		List<String> errors = highlightErrors(host("lib.Thrower", "Th",
				"void m() { try { new Th(\"x\"); } catch (java.io.IOException | InterruptedException e) {} }"));
		assertEquals(List.of(), errors);
	}

	public void testUncaughtConstructorExceptionIsFlagged() {
		List<String> errors = highlightErrors(host("lib.Thrower", "Th", "void m() { new Th(\"x\"); }"));
		assertTrue(errors.toString(), errors.stream().anyMatch(e -> e.startsWith("Unhandled exceptions:")
				|| e.startsWith("Unhandled exception: java.io.IOException")));
	}

	public void testEveryThrownTypeIsMirrored() {
		PsiMethod constructor = aliasConstructors("lib.Thrower").get(0);
		List<String> thrown = Arrays.stream(constructor.getThrowsList().getReferencedTypes())
				.map(PsiClassType::getCanonicalText).toList();
		assertEquals(List.of("java.io.IOException", "java.lang.InterruptedException"), thrown);
	}

	public void testPublicConstructorStaysPublic() {
		assertTrue(aliasConstructors("lib.Thrower").get(0).hasModifierProperty(PsiModifier.PUBLIC));
	}

	public void testProtectedConstructorStaysProtected() {
		List<PsiMethod> constructors = aliasConstructors("lib.Prot");
		assertEquals(1, constructors.size());
		assertTrue(constructors.get(0).hasModifierProperty(PsiModifier.PROTECTED));
	}

	public void testProtectedConstructorFromOtherPackageWorksForAnonymousSubclass() {
		assertEquals(List.of(), highlightErrors(host("lib.Prot", "P", "Object m() { return new P() {}; }")));
	}

	public void testProtectedConstructorFromOtherPackageWorksForSuperCall() {
		assertEquals(List.of(), highlightErrors(host("lib.Prot", "P", "static class S extends P { S() { super(); } }")));
	}

	public void testPackagePrivateConstructorFromOtherPackageIsFlagged() {
		assertFalse(highlightErrors(host("lib.Prot", "P", "void m() { new P(1); }")).isEmpty());
	}

	public void testPackagePrivateConstructorFromSamePackageWorks() {
		PsiFile file = myFixture.addFileToProject("lib/Demo.java", "package lib;\n" + host("lib.Prot", "P",
				"void m() { new P(1); }"));
		myFixture.configureFromExistingVirtualFile(file.getVirtualFile());
		List<HighlightInfo> errors = myFixture.doHighlighting(HighlightSeverity.ERROR);
		assertTrue(errors.toString(), errors.isEmpty());
	}

	public void testPrivateConstructorIsNotMirrored() {
		List<PsiMethod> constructors = aliasConstructors("lib.Priv");
		assertEquals(1, constructors.size());
		assertEquals(0, constructors.get(0).getParameterList().getParametersCount());
	}

	public void testParameterAnnotationIsMirrored() {
		PsiParameter a = aliasConstructors("lib.Annotated").get(0).getParameterList().getParameter(0);
		assertEquals(List.of("lib.Importance"), annotationNames(a.getAnnotations()));
	}

	public void testConstructorAnnotationIsMirrored() {
		assertEquals(List.of("java.lang.Deprecated"),
				annotationNames(aliasConstructors("lib.Old").get(0).getAnnotations()));
	}

	public void testUnannotatedConstructorGetsNoAnnotation() {
		assertEquals(List.of(), annotationNames(aliasConstructors("lib.Thrower").get(0).getAnnotations()));
	}

	public void testUnannotatedParameterGetsNoAnnotation() {
		PsiParameter p = aliasConstructors("lib.Thrower").get(0).getParameterList().getParameter(0);
		assertEquals(List.of(), annotationNames(p.getAnnotations()));
	}

	public void testAnnotationStaysOnItsOwnParameter() {
		PsiParameter b = aliasConstructors("lib.Annotated").get(0).getParameterList().getParameter(1);
		assertEquals(List.of(), annotationNames(b.getAnnotations()));
	}

	public void testVarargsConstructorAcceptsSeveralArguments() {
		assertEquals(List.of(), highlightErrors(host("java.lang.ProcessBuilder", "PB", "Object m() { return new PB(\"ls\", \"-l\"); }")));
	}

	private static String host(String target, String alias, String body) {
		return "@com.etk2000.jia.Import(type = " + target + ".class, as = \"" + alias + "\")\n"
				+ "public class Demo {\n    " + body + "\n}\n";
	}
}
