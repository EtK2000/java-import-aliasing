package com.etk2000.jia.intellij;

import com.intellij.codeInsight.daemon.impl.HighlightInfo;
import com.intellij.codeInspection.LocalInspectionEP;
import com.intellij.openapi.util.text.StringUtil;

import java.util.List;
import java.util.Set;

public class DuplicateImportAliasInspectionTest extends ImportAliasInspectionTestBase {

	private static final String DUPLICATE_D =
			"Duplicate alias 'D': more than one @Import on this class declares it";
	private static final String UTIL_D = "@com.etk2000.jia.Import(type = java.util.Date.class, as = \"D\")";
	private static final String SQL_D = "@com.etk2000.jia.Import(type = java.sql.Date.class, as = \"D\")";

	public void testDuplicateAliasFlaggedOnBothImports() {
		List<HighlightInfo> infos = highlight(
				UTIL_D + "\n" + SQL_D + "\nclass H {}\n",
				new DuplicateImportAliasInspection());
		assertEquals("both duplicate declarations are flagged: " + descriptions(infos),
				2, withMessage(infos, DUPLICATE_D).size());
		assertEquals(Set.of(UTIL_D, SQL_D), Set.copyOf(underlinedTexts(infos, DUPLICATE_D)));
	}

	public void testDuplicateInImportsContainerFlagged() {
		List<HighlightInfo> infos = highlight(
				"@com.etk2000.jia.Imports({\n"
						+ "    " + UTIL_D + ",\n"
						+ "    " + SQL_D + "\n"
						+ "})\n"
						+ "class H {}\n",
				new DuplicateImportAliasInspection());
		assertEquals("duplicates nested in @Imports are flagged too: " + descriptions(infos),
				2, withMessage(infos, DUPLICATE_D).size());
		assertEquals(Set.of(UTIL_D, SQL_D), Set.copyOf(underlinedTexts(infos, DUPLICATE_D)));
	}

	public void testDistinctAliasesNotFlagged() {
		List<HighlightInfo> infos = highlight(
				"@com.etk2000.jia.Import(type = java.util.Date.class, as = \"D1\")\n"
						+ "@com.etk2000.jia.Import(type = java.sql.Date.class, as = \"D2\")\n"
						+ "class H {}\n",
				new DuplicateImportAliasInspection());
		assertFalse("distinct alias names are fine", hasAnywhere(infos, "Duplicate alias"));
	}

	public void testDuplicateRegisteredAtErrorByDefault() {
		LocalInspectionEP ep = registration("com.etk2000.jia.intellij.DuplicateImportAliasInspection");
		assertNotNull("the inspection must be registered in plugin.xml", ep);
		assertTrue("must be on by default", ep.enabledByDefault);
		assertEquals("default severity must be ERROR", "ERROR", ep.level);
	}

	public void testDuplicateFixRemovesOneDeclaration() {
		String after = applyFix(
				"@com.etk2000.jia.Import(type = java.util.Date.class, as = \"D\")\n"
						+ "@com.etk2000.jia.Import(type = java.sql.Date.class, as = \"D\")\n"
						+ "class H {}\n",
				new DuplicateImportAliasInspection(), "Remove @Import");
		assertEquals("exactly one @Import binding \"D\" remains: " + after, 1, StringUtil.getOccurrenceCount(after, "as = \"D\""));
	}
}
