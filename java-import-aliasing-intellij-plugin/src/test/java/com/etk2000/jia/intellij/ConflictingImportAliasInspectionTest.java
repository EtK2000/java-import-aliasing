package com.etk2000.jia.intellij;

import com.intellij.codeInsight.daemon.impl.HighlightInfo;
import com.intellij.codeInspection.LocalInspectionEP;

import java.util.List;

public class ConflictingImportAliasInspectionTest extends ImportAliasInspectionTestBase {

	private static final String CONFLICT = "clashes with the single-type import of";

	public void testConflictFlaggedWhenAliasNamesAnImportedDifferentType() {
		List<HighlightInfo> infos = highlight(
				"import java.util.Date;\n"
						+ "@com.etk2000.jia.Import(type = java.time.Instant.class, as = \"Date\")\n"
						+ "class H { Date d; }\n",
				new ConflictingImportAliasInspection());
		assertProblem(infos, "Alias 'Date' " + CONFLICT + " 'java.util.Date'", "java.time.Instant");
	}

	public void testConflictFlaggedEvenWhenAliasEqualsTargetOwnName() {
		List<HighlightInfo> infos = highlight(
				"import java.sql.Date;\n"
						+ "@com.etk2000.jia.Import(type = java.util.Date.class, as = \"Date\")\n"
						+ "class H { Date d; }\n",
				new ConflictingImportAliasInspection());
		assertProblem(infos, "Alias 'Date' " + CONFLICT + " 'java.sql.Date'", "java.util.Date");
	}

	public void testNoConflictWhenImportRebindsTheSameType() {
		List<HighlightInfo> infos = highlight(
				"import java.util.Date;\n"
						+ "@com.etk2000.jia.Import(type = java.util.Date.class, as = \"Date\")\n"
						+ "class H { Date d; }\n",
				new ConflictingImportAliasInspection());
		assertFalse("importing the same type the alias targets is redundant, not a conflict",
				hasAnywhere(infos, CONFLICT));
	}

	public void testNoConflictWhenImportRebindsTheSameTypeBySimpleName() {
		List<HighlightInfo> infos = highlight(
				"import java.util.Date;\n"
						+ "@com.etk2000.jia.Import(type = Date.class, as = \"Date\")\n"
						+ "class H { Date d; }\n",
				new ConflictingImportAliasInspection());
		assertFalse(hasAnywhere(infos, CONFLICT));
	}

	public void testNoConflictForOnDemandImport() {
		List<HighlightInfo> infos = highlight(
				"import java.util.*;\n"
						+ "@com.etk2000.jia.Import(type = java.time.Instant.class, as = \"Date\")\n"
						+ "class H { Date d; }\n",
				new ConflictingImportAliasInspection());
		assertFalse("an alias legally shadows an on-demand import, so it is not a hard conflict",
				hasAnywhere(infos, CONFLICT));
	}

	public void testRedundantIsSuppressedWhenConflicting() {
		List<HighlightInfo> infos = highlight(
				"import java.sql.Date;\n"
						+ "@com.etk2000.jia.Import(type = java.util.Date.class, as = \"Date\")\n"
						+ "class H { Date d; }\n",
				new RedundantImportAliasInspection());
		assertFalse("Redundant must not fire when the name conflicts with an import", hasAnywhere(infos, "Redundant alias"));
	}

	public void testConflictRegisteredAtErrorByDefault() {
		LocalInspectionEP ep = registration("com.etk2000.jia.intellij.ConflictingImportAliasInspection");
		assertNotNull("the inspection must be registered in plugin.xml", ep);
		assertTrue("must be on by default", ep.enabledByDefault);
		assertEquals("default severity must be ERROR", "ERROR", ep.level);
	}

	public void testConflictFixRemovesImport() {
		String after = applyFix(
				"import java.util.Date;\n"
						+ "@com.etk2000.jia.Import(type = java.time.Instant.class, as = \"Date\")\n"
						+ "class H { Date d; }\n",
				new ConflictingImportAliasInspection(), "Remove @Import");
		assertFalse("the conflicting @Import is removed: " + after, after.contains("@com.etk2000.jia.Import"));
		assertTrue("the real import stays: " + after, after.contains("import java.util.Date;"));
	}
}
