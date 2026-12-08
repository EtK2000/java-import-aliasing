package com.etk2000.jia.intellij;

import com.intellij.codeInsight.daemon.impl.HighlightInfo;
import com.intellij.codeInspection.LocalInspectionEP;
import com.intellij.codeInspection.ex.QuickFixWrapper;

import java.util.List;

public class InvalidImportAliasInspectionTest extends ImportAliasInspectionTestBase {

	private static final String NOT_LITERAL = "@Import 'as' must be a string literal; constants aren't supported, "
			+ "because aliases are applied before constants are evaluated";

	@Override
	protected void setUp() throws Exception {
		super.setUp();
		myFixture.addClass("package lib; public final class Names { public static final String DATE = \"JDate\"; }");
	}

	public void testConstantIsFlagged() {
		List<HighlightInfo> infos = highlight("@com.etk2000.jia.Import(type = java.util.Date.class, as = lib.Names.DATE)\n"
				+ "class H { JDate d; }\n", new InvalidImportAliasInspection());
		assertProblem(infos, NOT_LITERAL, "lib.Names.DATE");
	}

	public void testConstantAliasStillResolvesSoTheOnlyErrorIsTheInspection() {
		List<HighlightInfo> infos = highlight("@com.etk2000.jia.Import(type = java.util.Date.class, as = lib.Names.DATE)\n"
				+ "class H { JDate d; }\n", new InvalidImportAliasInspection());
		assertFalse(descriptions(infos).toString(), hasAnywhere(infos, "Cannot resolve symbol"));
	}

	public void testParenthesizedLiteralIsFlagged() {
		List<HighlightInfo> infos = highlight("@com.etk2000.jia.Import(type = java.util.Date.class, as = (\"JDate\"))\n"
				+ "class H { JDate d; }\n", new InvalidImportAliasInspection());
		assertProblem(infos, NOT_LITERAL, "(\"JDate\")");
	}

	public void testLiteralIsNotFlagged() {
		List<HighlightInfo> infos = highlight("@com.etk2000.jia.Import(type = java.util.Date.class, as = \"JDate\")\n"
				+ "class H { JDate d; }\n", new InvalidImportAliasInspection());
		assertFalse(hasAnywhere(infos, NOT_LITERAL));
	}

	public void testConcatenatedLiteralsAreNotFlagged() {
		List<HighlightInfo> infos = highlight("@com.etk2000.jia.Import(type = java.util.Date.class, as = \"J\" + \"Date\")\n"
				+ "class H { JDate d; }\n", new InvalidImportAliasInspection());
		assertFalse(hasAnywhere(infos, NOT_LITERAL));
	}

	public void testLiteralConcatenatedWithConstantIsFlagged() {
		List<HighlightInfo> infos = highlight("@com.etk2000.jia.Import(type = java.util.Date.class, as = \"J\" + lib.Names.DATE)\n"
				+ "class H { }\n", new InvalidImportAliasInspection());
		assertTrue(hasAnywhere(infos, NOT_LITERAL));
	}

	public void testInvalidIdentifierIsFlagged() {
		List<HighlightInfo> infos = highlight("@com.etk2000.jia.Import(type = java.util.Date.class, as = \"1bad\")\n"
				+ "class H { }\n", new InvalidImportAliasInspection());
		assertProblem(infos, "@Import 'as' must be a valid Java identifier, not '1bad'", "\"1bad\"");
	}

	public void testKeywordIsFlagged() {
		List<HighlightInfo> infos = highlight("@com.etk2000.jia.Import(type = java.util.Date.class, as = \"class\")\n"
				+ "class H { }\n", new InvalidImportAliasInspection());
		assertProblem(infos, "@Import 'as' must be a valid Java identifier, not 'class'", "\"class\"");
	}

	public void testPrimitiveTypeIsFlagged() {
		List<HighlightInfo> infos = highlight("@com.etk2000.jia.Import(type = int.class, as = \"I\")\n"
				+ "class H { }\n", new InvalidImportAliasInspection());
		assertProblem(infos, "@Import 'type' must be a class, interface, enum, record or annotation, not 'int'", "int");
	}

	public void testArrayTypeIsFlagged() {
		List<HighlightInfo> infos = highlight("@com.etk2000.jia.Import(type = String[].class, as = \"Strings\")\n"
				+ "class H { }\n", new InvalidImportAliasInspection());
		assertProblem(infos, "@Import 'type' must be a class, interface, enum, record or annotation, not 'String[]'",
				"String[]");
	}

	public void testNoQuickFixIsOffered() {
		highlight("@com.etk2000.jia.Import(type = java.util.Date.class, as = lib.Names.DATE)\nclass H { }\n",
				new InvalidImportAliasInspection());
		List<String> ours = myFixture.getAllQuickFixes().stream()
				.map(QuickFixWrapper::unwrap)
				.filter(fix -> fix != null && fix.getClass().getName().startsWith("com.etk2000"))
				.map(fix -> fix.getFamilyName())
				.toList();
		assertEquals(List.of(), ours);
	}

	public void testRegisteredAtErrorByDefault() {
		LocalInspectionEP ep = registration("com.etk2000.jia.intellij.InvalidImportAliasInspection");
		assertNotNull("not registered in plugin.xml", ep);
		assertTrue("must be on by default", ep.enabledByDefault);
		assertEquals("ERROR", ep.level);
	}
}
