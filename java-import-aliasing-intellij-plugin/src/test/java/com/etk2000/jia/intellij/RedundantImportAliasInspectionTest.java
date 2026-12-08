package com.etk2000.jia.intellij;

import com.intellij.codeInsight.daemon.impl.HighlightInfo;
import com.intellij.codeInspection.LocalInspectionEP;

import java.util.List;

public class RedundantImportAliasInspectionTest extends ImportAliasInspectionTestBase {

	private static final String REDUNDANT = "Redundant alias";
	private static final String REDUNDANT_DATE =
			"Redundant alias 'Date': it is the target's own name, so a regular import does the same";
	private static final String DATE_ALIAS = "@com.etk2000.jia.Import(type = java.util.Date.class, as = \"Date\")";

	public void testRedundantFlagged() {
		List<HighlightInfo> infos = highlight(DATE_ALIAS + "\nclass H {}\n", new RedundantImportAliasInspection());
		assertProblem(infos, REDUNDANT_DATE, DATE_ALIAS);
	}

	public void testRedundantNotFlaggedWhenAliasDiffersFromTarget() {
		List<HighlightInfo> infos = highlight(
				"@com.etk2000.jia.Import(type = java.util.Date.class, as = \"JDate\")\n"
						+ "class H { JDate d; }\n",
				new RedundantImportAliasInspection());
		assertFalse("the intended-alias convention (JDate) must not be flagged", hasAnywhere(infos, REDUNDANT));
	}

	public void testRedundantFlaggedInsideImportsContainer() {
		List<HighlightInfo> infos = highlight(
				"@com.etk2000.jia.Imports({\n"
						+ "    " + DATE_ALIAS + ",\n"
						+ "    @com.etk2000.jia.Import(type = lib.Other.class, as = \"O\")\n"
						+ "})\n"
						+ "class H {}\n",
				new RedundantImportAliasInspection());
		assertProblem(infos, REDUNDANT_DATE, DATE_ALIAS);
	}

	public void testRedundantNotFlaggedWhenTargetUnresolved() {
		List<HighlightInfo> infos = highlight(
				"@com.etk2000.jia.Import(type = does.not.Exist.class, as = \"Date\")\n"
						+ "class H {}\n",
				new RedundantImportAliasInspection());
		assertFalse("an unresolved target has no simple name to match against", hasAnywhere(infos, REDUNDANT));
	}

	public void testRedundantRegisteredAtWarningByDefault() {
		LocalInspectionEP ep = registration("com.etk2000.jia.intellij.RedundantImportAliasInspection");
		assertNotNull("the inspection must be registered in plugin.xml", ep);
		assertTrue("must be on by default", ep.enabledByDefault);
		assertEquals("default severity must be WARNING", "WARNING", ep.level);
	}

	public void testRedundantFixReplacesWithImport() {
		String after = applyFix(
				"@com.etk2000.jia.Import(type = java.util.Date.class, as = \"Date\")\n"
						+ "class H { Date d; }\n",
				new RedundantImportAliasInspection(), "Replace with a regular import");
		assertTrue("adds a regular import of the target: " + after, after.contains("import java.util.Date;"));
		assertFalse("removes the @Import: " + after, after.contains("etk2000.jia.Import"));
		assertTrue("the usage is left in place: " + after, after.contains("Date d;"));
	}

	public void testRedundantFixDoesNotDuplicateExistingImport() {
		String after = applyFix(
				"import java.util.Date;\n"
						+ "@com.etk2000.jia.Import(type = java.util.Date.class, as = \"Date\")\n"
						+ "class H { Date d; }\n",
				new RedundantImportAliasInspection(), "Replace with a regular import");
		assertFalse("must remove the @Import: " + after, after.contains("etk2000.jia.Import"));
		int first = after.indexOf("import java.util.Date;");
		assertTrue("import present", first >= 0);
		assertEquals("must not add a duplicate import: " + after,
				first, after.lastIndexOf("import java.util.Date;"));
	}
}
