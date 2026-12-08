package com.etk2000.jia.intellij;

import com.intellij.codeInsight.daemon.impl.HighlightInfo;
import com.intellij.codeInspection.LocalInspectionEP;

import java.util.List;

public class ShadowedImportTargetInspectionTest extends ImportAliasInspectionTestBase {

	private static final String STARTS_WITH_ALIAS = "is an alias declared on this class";
	private static final String CAPTURED = "is hidden by a nearer declaration where alias";
	private static final String FIX = "Write the @Import target fully qualified";

	@Override
	protected void setUp() throws Exception {
		super.setUp();
		myFixture.addClass("package lib; public class Node {}");
	}

	public void testTargetQualifiedByItsOwnAliasIsFlagged() {
		List<HighlightInfo> infos = highlight("import java.util.*;\n"
				+ "@com.etk2000.jia.Import(type = Map.Entry.class, as = \"Map\")\nclass H { Map m; }\n",
				new ShadowedImportTargetInspection());
		assertProblem(infos, "@Import target 'Map.Entry': 'Map' " + STARTS_WITH_ALIAS
				+ "; write the target fully qualified", "Map.Entry");
	}

	public void testTargetQualifiedByItsOwnAliasFixWritesFullyQualifiedTarget() {
		String fixed = applyFix("import java.util.*;\n"
				+ "@com.etk2000.jia.Import(type = Map.Entry.class, as = \"Map\")\nclass H { Map m; }\n",
				new ShadowedImportTargetInspection(), FIX);
		assertTrue(fixed, fixed.contains("type = java.util.Map.Entry.class"));
	}

	public void testTargetQualifiedBySiblingAliasIsFlagged() {
		List<HighlightInfo> infos = highlight("import java.util.*;\n"
				+ "@com.etk2000.jia.Import(type = Map.Entry.class, as = \"ME\")\n"
				+ "@com.etk2000.jia.Import(type = java.util.Date.class, as = \"Map\")\nclass H { ME m; }\n",
				new ShadowedImportTargetInspection());
		assertEquals(List.of("Map.Entry"), underlinedTexts(infos, "@Import target 'Map.Entry': 'Map' "
				+ STARTS_WITH_ALIAS + "; write the target fully qualified"));
	}

	public void testFullyQualifiedTargetNamedLikeAliasIsNotFlagged() {
		List<HighlightInfo> infos = highlight(
				"@com.etk2000.jia.Import(type = java.util.Map.Entry.class, as = \"Map\")\nclass H { Map m; }\n",
				new ShadowedImportTargetInspection());
		assertFalse(descriptions(infos).toString(), hasAnywhere(infos, STARTS_WITH_ALIAS) || hasAnywhere(infos, CAPTURED));
	}

	public void testRedundantSelfAliasIsNotFlagged() {
		List<HighlightInfo> infos = highlight("import java.util.Date;\n"
				+ "@com.etk2000.jia.Import(type = Date.class, as = \"Date\")\nclass H { Date d; }\n",
				new ShadowedImportTargetInspection());
		assertFalse(descriptions(infos).toString(), hasAnywhere(infos, STARTS_WITH_ALIAS) || hasAnywhere(infos, CAPTURED));
	}

	public void testNestedAliasNamedLikeOuterTargetQualifierIsNotFlagged() {
		List<HighlightInfo> infos = highlight("import java.util.*;\n"
				+ "@com.etk2000.jia.Import(type = Map.Entry.class, as = \"ME\")\nclass H {\n"
				+ "  @com.etk2000.jia.Import(type = java.util.Date.class, as = \"Map\")\n  static class In { ME m; }\n}\n",
				new ShadowedImportTargetInspection());
		assertFalse(descriptions(infos).toString(), hasAnywhere(infos, STARTS_WITH_ALIAS) || hasAnywhere(infos, CAPTURED));
	}

	public void testMemberClassNamedLikeTargetIsFlaggedOnceOnTheImport() {
		List<HighlightInfo> infos = highlight("import lib.Node;\n"
				+ "@com.etk2000.jia.Import(type = Node.class, as = \"N\")\nclass H { static class Node {} N root; N other; }\n",
				new ShadowedImportTargetInspection());
		assertProblem(infos, "@Import target 'Node': 'Node' " + CAPTURED
				+ " 'N' is used; write the target fully qualified", "Node");
	}

	public void testCapturedTargetFixWritesFullyQualifiedTarget() {
		String fixed = applyFix("import lib.Node;\n"
				+ "@com.etk2000.jia.Import(type = Node.class, as = \"N\")\nclass H { static class Node {} N root; }\n",
				new ShadowedImportTargetInspection(), FIX);
		assertTrue(fixed, fixed.contains("type = lib.Node.class"));
	}

	public void testTypeParameterNamedLikeTargetIsFlagged() {
		List<HighlightInfo> infos = highlight("import java.util.Date;\n"
				+ "@com.etk2000.jia.Import(type = Date.class, as = \"D\")\nclass H { <Date> void g(D d) {} }\n",
				new ShadowedImportTargetInspection());
		assertEquals(List.of("Date"), underlinedTexts(infos, "@Import target 'Date': 'Date' " + CAPTURED
				+ " 'D' is used; write the target fully qualified"));
	}

	public void testLocalClassNamedLikeTargetIsFlagged() {
		List<HighlightInfo> infos = highlight("import java.util.Date;\n"
				+ "@com.etk2000.jia.Import(type = Date.class, as = \"D\")\nclass H { void m() { class Date {} D d = null; } }\n",
				new ShadowedImportTargetInspection());
		assertTrue(descriptions(infos).toString(), hasAnywhere(infos, CAPTURED));
	}

	public void testVariableNamedLikeTargetIsFlaggedAsQualifier() {
		List<HighlightInfo> infos = highlight("@com.etk2000.jia.Import(type = Integer.class, as = \"I\")\n"
				+ "class H { int m() { String Integer = \"\"; return I.parseInt(\"2\"); } }\n",
				new ShadowedImportTargetInspection());
		assertTrue(descriptions(infos).toString(), hasAnywhere(infos, "@Import target 'Integer': 'Integer' " + CAPTURED));
	}

	public void testVariableNamedLikeTargetIsHarmlessInTypePosition() {
		List<HighlightInfo> infos = highlight("@com.etk2000.jia.Import(type = Integer.class, as = \"I\")\n"
				+ "class H { int m() { String Integer = \"\"; I i = 2; return i; } }\n",
				new ShadowedImportTargetInspection());
		assertFalse(descriptions(infos).toString(), hasAnywhere(infos, CAPTURED));
	}

	public void testTypeDeclaredOutsideTheAliasOwnerIsNotFlagged() {
		List<HighlightInfo> infos = highlight("class H {\n  static class Node {}\n"
				+ "  @com.etk2000.jia.Import(type = Node.class, as = \"N\")\n  static class In { N n; }\n}\n",
				new ShadowedImportTargetInspection());
		assertFalse(descriptions(infos).toString(), hasAnywhere(infos, CAPTURED));
	}

	public void testNestedAliasOfOuterAliasIsNotFlagged() {
		List<HighlightInfo> infos = highlight("@com.etk2000.jia.Import(type = java.util.Date.class, as = \"JDate\")\n"
				+ "class H {\n  @com.etk2000.jia.Import(type = JDate.class, as = \"D\")\n  static class In { D d; long t() { return d.getTime(); } }\n}\n",
				new ShadowedImportTargetInspection());
		assertFalse(descriptions(infos).toString(), hasAnywhere(infos, CAPTURED) || hasAnywhere(infos, "Cannot resolve"));
	}

	public void testRegisteredAtErrorByDefault() {
		LocalInspectionEP ep = registration("com.etk2000.jia.intellij.ShadowedImportTargetInspection");
		assertNotNull("not registered in plugin.xml", ep);
		assertTrue("must be on by default", ep.enabledByDefault);
		assertEquals("ERROR", ep.level);
	}
}
