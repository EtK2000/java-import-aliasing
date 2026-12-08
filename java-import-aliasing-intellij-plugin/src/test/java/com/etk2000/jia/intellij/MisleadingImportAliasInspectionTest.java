package com.etk2000.jia.intellij;

import com.intellij.codeInsight.daemon.impl.HighlightInfo;
import com.intellij.codeInspection.LocalInspectionEP;

import java.util.List;

public class MisleadingImportAliasInspectionTest extends ImportAliasInspectionTestBase {

	private static final String MISLEADING = "' but stands for '";

	private static String misleadingMessage(String alias, String shadowedFqn, String targetFqn) {
		return "Alias '" + alias + "' reads like '" + shadowedFqn + "' but stands for '" + targetFqn + "'";
	}

	public void testMisleadingNotFlaggedForSingleTypeImportClash() {
		List<HighlightInfo> infos = highlight(
				"import java.util.Date;\n"
						+ "@com.etk2000.jia.Import(type = java.time.Instant.class, as = \"Date\")\n"
						+ "class H { Date d; }\n",
				new MisleadingImportAliasInspection());
		assertFalse("a single-type-import clash is the conflicting-alias inspection's error, not misleading",
				hasAnywhere(infos, MISLEADING));
	}

	public void testMisleadingFlaggedWhenAliasNamesAJavaLangType() {
		List<HighlightInfo> infos = highlight(
				"@com.etk2000.jia.Import(type = java.time.Instant.class, as = \"Thread\")\n"
						+ "class H {}\n",
				new MisleadingImportAliasInspection());
		assertProblem(infos, misleadingMessage("Thread", "java.lang.Thread", "java.time.Instant"), "\"Thread\"");
	}

	public void testMisleadingNotFlaggedWhenAliasEqualsTargetName() {
		List<HighlightInfo> infos = highlight(
				"import java.util.Date;\n"
						+ "@com.etk2000.jia.Import(type = java.util.Date.class, as = \"Date\")\n"
						+ "class H { Date d; }\n",
				new MisleadingImportAliasInspection());
		assertFalse("as == target name must not be reported as misleading", hasAnywhere(infos, MISLEADING));
	}

	public void testMisleadingNotFlaggedWhenAliasNamesNoInScopeType() {
		List<HighlightInfo> infos = highlight(
				"@com.etk2000.jia.Import(type = java.util.Date.class, as = \"JDate\")\n"
						+ "class H { JDate d; }\n",
				new MisleadingImportAliasInspection());
		assertFalse("an alias that names no real type in scope is not misleading", hasAnywhere(infos, MISLEADING));
	}

	public void testMisleadingFlaggedViaOnDemandImport() {
		List<HighlightInfo> infos = highlight(
				"import java.util.*;\n"
						+ "@com.etk2000.jia.Import(type = java.time.Instant.class, as = \"Date\")\n"
						+ "class H { Date d; }\n",
				new MisleadingImportAliasInspection());
		assertProblem(infos, misleadingMessage("Date", "java.util.Date", "java.time.Instant"), "\"Date\"");
	}

	public void testMisleadingRegisteredAtWeakWarningByDefault() {
		LocalInspectionEP ep = registration("com.etk2000.jia.intellij.MisleadingImportAliasInspection");
		assertNotNull("the inspection must be registered in plugin.xml", ep);
		assertTrue("must be on by default", ep.enabledByDefault);
		assertEquals("default severity must be WEAK WARNING", "WEAK WARNING", ep.level);
	}

	public void testMisleadingFixRenamesAliasAndUsages() {
		String after = applyFix(
				"import java.util.*;\n"
						+ "@com.etk2000.jia.Import(type = java.time.Instant.class, as = \"Date\")\n"
						+ "class H {\n"
						+ "    Date field;\n"
						+ "    Date make() { return new Date(); }\n"
						+ "}\n",
				new MisleadingImportAliasInspection(), "Rename alias to 'Instant'");
		assertTrue("the alias string becomes the target name: " + after, after.contains("as = \"Instant\""));
		assertTrue("the field usage is renamed: " + after, after.contains("Instant field;"));
		assertTrue("the constructor usage is renamed: " + after, after.contains("new Instant()"));
		assertFalse("no stale \"Date\" alias usage remains: " + after, after.contains("Date field"));
		assertTrue("the target class literal is untouched: " + after, after.contains("java.time.Instant.class"));
	}

	public void testMisleadingFixRenamesUsageInNestedClass() {
		String after = applyFix(
				"import java.util.*;\n"
						+ "@com.etk2000.jia.Import(type = java.time.Instant.class, as = \"Date\")\n"
						+ "class H {\n"
						+ "    class Inner { Date field; }\n"
						+ "}\n",
				new MisleadingImportAliasInspection(), "Rename alias to 'Instant'");
		assertTrue("the inherited-alias usage inside a nested class is renamed too: " + after,
				after.contains("Instant field;"));
		assertFalse("no stale nested \"Date\" usage remains: " + after, after.contains("Date field"));
	}

	public void testMisleadingFixRenamesGenericUsage() {
		String after = applyFix(
				"import java.util.*;\n"
						+ "@com.etk2000.jia.Import(type = java.time.Instant.class, as = \"Date\")\n"
						+ "class H {\n"
						+ "    java.util.List<Date> boxed;\n"
						+ "}\n",
				new MisleadingImportAliasInspection(), "Rename alias to 'Instant'");
		assertTrue("the alias inside a generic argument is renamed: " + after, after.contains("List<Instant>"));
		assertFalse("no stale \"Date\" generic argument remains: " + after, after.contains("List<Date>"));
	}
}
