package com.etk2000.jia.intellij;

import com.intellij.codeInsight.daemon.impl.HighlightInfo;
import com.intellij.codeInspection.LocalInspectionEP;
import com.intellij.codeInspection.ex.QuickFixWrapper;

import java.util.List;

public class QualifiedImportAliasInspectionTest extends ImportAliasInspectionTestBase {

	private static final String QUALIFIED = "Alias 'TAlias' can only be referenced by its simple name";
	private static final String FIX = "Use the alias's simple name";

	public void testHostQualifiedAliasInDeclaringClassIsFlagged() {
		List<HighlightInfo> infos = highlight(host("H.TAlias t;"), new QualifiedImportAliasInspection());
		assertProblem(infos, QUALIFIED, "H.TAlias");
	}

	public void testHostQualifiedAliasAsExpressionQualifierIsFlagged() {
		myFixture.addClass("package lib; public class Statics { public static long now() { return 0; } }");
		List<HighlightInfo> infos = highlight("@com.etk2000.jia.Import(type = lib.Statics.class, as = \"TAlias\")\n"
				+ "class H { long m() { return H.TAlias.now(); } }\n", new QualifiedImportAliasInspection());
		assertProblem(infos, QUALIFIED, "H.TAlias");
	}

	public void testAliasQualifiedFromAnotherFileIsFlagged() {
		myFixture.addClass("@com.etk2000.jia.Import(type = lib.Target.class, as = \"TAlias\")\npublic class Fixture {}");
		List<HighlightInfo> infos = highlight("class H { Fixture.TAlias t; }\n", new QualifiedImportAliasInspection());
		assertProblem(infos, QUALIFIED, "Fixture.TAlias");
	}

	public void testBareAliasIsNotFlagged() {
		List<HighlightInfo> infos = highlight(host("TAlias t;"), new QualifiedImportAliasInspection());
		assertFalse(hasAnywhere(infos, QUALIFIED));
	}

	public void testFixDropsQualifierWhereBareNameMeansTheSameAlias() {
		String fixed = applyFix(host("H.TAlias t;"), new QualifiedImportAliasInspection(), FIX);
		assertTrue(fixed, fixed.contains("{ TAlias t; }"));
	}

	public void testNoFixFromAnotherFile() {
		myFixture.addClass("@com.etk2000.jia.Import(type = lib.Target.class, as = \"TAlias\")\npublic class Fixture {}");
		highlight("class H { Fixture.TAlias t; }\n", new QualifiedImportAliasInspection());
		assertFalse(myFixture.getAllQuickFixes().stream().map(QuickFixWrapper::unwrap)
				.anyMatch(fix -> fix != null && FIX.equals(fix.getFamilyName())));
	}

	public void testRegisteredAtErrorByDefault() {
		LocalInspectionEP ep = registration("com.etk2000.jia.intellij.QualifiedImportAliasInspection");
		assertNotNull("not registered in plugin.xml", ep);
		assertTrue("must be on by default", ep.enabledByDefault);
		assertEquals("ERROR", ep.level);
	}

	private static String host(String body) {
		return "@com.etk2000.jia.Import(type = lib.Target.class, as = \"TAlias\")\nclass H { " + body + " }\n";
	}
}
