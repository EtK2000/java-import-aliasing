package com.etk2000.jia.intellij.e2e;

import com.etk2000.jia.intellij.ConflictingImportAliasInspection;
import com.etk2000.jia.intellij.DuplicateImportAliasInspection;
import com.etk2000.jia.intellij.MisleadingImportAliasInspection;
import com.etk2000.jia.intellij.RedundantImportAliasInspection;
import com.etk2000.jia.intellij.UnusedImportAliasInspection;
import com.etk2000.jia.intellij.ImportAliasInspectionTestBase;

import com.intellij.codeInsight.daemon.impl.HighlightInfo;

import java.util.List;

public class ImportAliasInspectionScenarioTest extends ImportAliasInspectionTestBase {

	public void testRedundantAlias_isWarned_thenReplaceWithImportFixLeavesAPlainImport() {
		String source =
				"@com.etk2000.jia.Import(type = java.util.Date.class, as = \"Date\")\n"
						+ "class H {\n"
						+ "    Date when;\n"
						+ "}\n";
		List<HighlightInfo> warnings = highlight(source, new RedundantImportAliasInspection());
		assertTrue("the developer sees the alias flagged as redundant", hasAnywhere(warnings, "Redundant alias"));

		String fixed = applyFix(source, new RedundantImportAliasInspection(), "Replace with a regular import");
		assertTrue("...and the fix leaves a plain import of the target", fixed.contains("import java.util.Date;"));
		assertFalse("...with the @Import gone", fixed.contains("etk2000.jia.Import"));
		assertTrue("...and the field still reads as Date", fixed.contains("Date when;"));
	}

	public void testMisleadingAlias_isWeaklyWarned_thenRenameFixSyncsTheNameToItsTarget() {
		String source =
				"import java.util.*;\n"
						+ "@com.etk2000.jia.Import(type = java.time.Instant.class, as = \"Date\")\n"
						+ "class H {\n"
						+ "    Date moment = new Date();\n"
						+ "}\n";
		List<HighlightInfo> warnings = highlight(source, new MisleadingImportAliasInspection());
		assertTrue("the developer is warned the alias 'Date' reads like another type",
				hasAnywhere(warnings, "Alias 'Date' reads like 'java.util.Date' but stands for 'java.time.Instant'"));

		String fixed = applyFix(source, new MisleadingImportAliasInspection(), "Rename alias to 'Instant'");
		assertTrue("...and the fix renames the alias to the target's own name", fixed.contains("as = \"Instant\""));
		assertTrue("...renaming its every use too", fixed.contains("Instant moment = new Instant();"));
		assertFalse("...leaving no stale 'Date' alias use", fixed.contains("Date moment"));
	}

	public void testDuplicateAlias_isErrored_thenRemoveFixResolvesTheClash() {
		String source =
				"@com.etk2000.jia.Import(type = java.util.Date.class, as = \"D\")\n"
						+ "@com.etk2000.jia.Import(type = java.sql.Date.class, as = \"D\")\n"
						+ "class H {}\n";
		List<HighlightInfo> errors = highlight(source, new DuplicateImportAliasInspection());
		assertTrue("the developer sees the duplicated alias 'D' flagged", hasAnywhere(errors, "Duplicate alias 'D'"));

		String fixed = applyFix(source, new DuplicateImportAliasInspection(), "Remove @Import");
		List<HighlightInfo> after = highlight(fixed, new DuplicateImportAliasInspection());
		assertFalse("...and removing one @Import clears the duplicate", hasAnywhere(after, "Duplicate alias"));
	}

	public void testConflictingAlias_isErrored_thenRemoveFixDropsTheClashingImport() {
		String source =
				"import java.sql.Date;\n"
						+ "@com.etk2000.jia.Import(type = java.util.Date.class, as = \"Date\")\n"
						+ "class H {\n"
						+ "    Date when;\n"
						+ "}\n";
		List<HighlightInfo> errors = highlight(source, new ConflictingImportAliasInspection());
		assertTrue("the developer is told the alias clashes with the import",
				hasAnywhere(errors, "Alias 'Date' clashes with the single-type import of 'java.sql.Date'"));

		String fixed = applyFix(source, new ConflictingImportAliasInspection(), "Remove @Import");
		assertFalse("...and the fix removes the conflicting @Import", fixed.contains("etk2000.jia.Import"));
		assertTrue("...leaving the real import in place", fixed.contains("import java.sql.Date;"));
	}

	public void testUnusedAlias_isWarned_thenRemoveFixDeletesTheImport() {
		String source =
				"@com.etk2000.jia.Import(type = java.util.Date.class, as = \"JDate\")\n"
						+ "class H {\n"
						+ "    long timestamp;\n"
						+ "}\n";
		List<HighlightInfo> warnings = highlight(source, new UnusedImportAliasInspection());
		assertTrue("the developer sees the never-used alias flagged", hasAnywhere(warnings, "Alias 'JDate' is never used"));

		String fixed = applyFix(source, new UnusedImportAliasInspection(), "Remove @Import");
		assertFalse("...and the fix removes the @Import", fixed.contains("etk2000.jia.Import"));
		assertTrue("...leaving the rest of the class intact", fixed.contains("long timestamp;"));
	}

	public void testAllThreeInspections_fireIndependentlyInOneFile() {
		String source =
				"import java.util.Date;\n"
						+ "class Outer {\n"
						+ "    @com.etk2000.jia.Import(type = java.util.Date.class, as = \"Date\")\n"
						+ "    static class Redundant { Date d; }\n"
						+ "    @com.etk2000.jia.Import(type = java.time.Instant.class, as = \"Thread\")\n"
						+ "    static class Misleading { Thread t; }\n"
						+ "    @com.etk2000.jia.Import(type = java.util.Date.class, as = \"JUnused\")\n"
						+ "    static class Unused { long ts; }\n"
						+ "}\n";
		List<HighlightInfo> all = highlight(source,
				new RedundantImportAliasInspection(),
				new MisleadingImportAliasInspection(),
				new UnusedImportAliasInspection());
		assertEquals("exactly one redundant alias", 1, count(all, "Redundant alias"));
		assertEquals("exactly one misleading alias", 1, count(all, "' but stands for '"));
		assertEquals("exactly one unused alias", 1, count(all, "' is never used"));
	}
}
