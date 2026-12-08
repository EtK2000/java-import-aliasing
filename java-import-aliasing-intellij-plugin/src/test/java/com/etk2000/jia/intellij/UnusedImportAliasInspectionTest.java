package com.etk2000.jia.intellij;

import com.intellij.codeInsight.daemon.impl.HighlightInfo;
import com.intellij.codeInspection.LocalInspectionEP;

import java.util.List;

public class UnusedImportAliasInspectionTest extends ImportAliasInspectionTestBase {

	private static final String UNUSED = "' is never used";
	private static final String UNUSED_JDATE = "Alias 'JDate' is never used";
	private static final String JDATE = "@com.etk2000.jia.Import(type = java.util.Date.class, as = \"JDate\")";

	public void testUnusedFlaggedWhenNeverUsed() {
		List<HighlightInfo> infos = highlight(JDATE + "\nclass H { long ts; }\n", new UnusedImportAliasInspection());
		assertProblem(infos, UNUSED_JDATE, JDATE);
	}

	public void testUnusedNotFlaggedWhenUsedAsFieldType() {
		List<HighlightInfo> infos = highlight(
				"@com.etk2000.jia.Import(type = java.util.Date.class, as = \"JDate\")\n"
						+ "class H { JDate f; }\n",
				new UnusedImportAliasInspection());
		assertFalse("a field-type usage counts", hasAnywhere(infos, UNUSED));
	}

	public void testUnusedNotFlaggedWhenUsedInNestedClass() {
		List<HighlightInfo> infos = highlight(
				"@com.etk2000.jia.Import(type = java.util.Date.class, as = \"JDate\")\n"
						+ "class H { class Inner { JDate f; } }\n",
				new UnusedImportAliasInspection());
		assertFalse("an inherited-alias usage in a nested class counts", hasAnywhere(infos, UNUSED));
	}

	public void testUnusedNotFlaggedWhenUsedInNewExpression() {
		List<HighlightInfo> infos = highlight(
				"@com.etk2000.jia.Import(type = java.util.Date.class, as = \"JDate\")\n"
						+ "class H { Object m() { return new JDate(); } }\n",
				new UnusedImportAliasInspection());
		assertFalse("a `new JDate()` usage counts", hasAnywhere(infos, UNUSED));
	}

	public void testUnusedFlaggedWhenNameIsOnlyAVariable() {
		List<HighlightInfo> infos = highlight(
				JDATE + "\nclass H { long m() { long JDate = 0; return JDate; } }\n",
				new UnusedImportAliasInspection());
		assertProblem(infos, UNUSED_JDATE, JDATE);
	}

	public void testUnusedFlagsOnlyTheOuterAliasWhenInnerShadowsAndUses() {
		List<HighlightInfo> infos = highlight(
				JDATE + "\n"
						+ "class H {\n"
						+ "    @com.etk2000.jia.Import(type = lib.Other.class, as = \"JDate\")\n"
						+ "    class Inner { JDate f; }\n"
						+ "}\n",
				new UnusedImportAliasInspection());
		assertProblem(infos, UNUSED_JDATE, JDATE);
	}

	public void testUnusedFlaggedInsideImportsContainer() {
		List<HighlightInfo> infos = highlight(
				"@com.etk2000.jia.Imports({\n"
						+ "    " + JDATE + ",\n"
						+ "    @com.etk2000.jia.Import(type = lib.Other.class, as = \"O\")\n"
						+ "})\n"
						+ "class H { O o; }\n",
				new UnusedImportAliasInspection());
		assertProblem(infos, UNUSED_JDATE, JDATE);
	}

	public void testUnusedRegisteredAtWarningByDefault() {
		LocalInspectionEP ep = registration("com.etk2000.jia.intellij.UnusedImportAliasInspection");
		assertNotNull("the inspection must be registered in plugin.xml", ep);
		assertTrue("must be on by default", ep.enabledByDefault);
		assertEquals("default severity must be WARNING", "WARNING", ep.level);
	}

	public void testUnusedFixRemovesStandaloneImport() {
		String after = applyFix(
				"@com.etk2000.jia.Import(type = java.util.Date.class, as = \"JDate\")\n"
						+ "class H { long ts; }\n",
				new UnusedImportAliasInspection(), "Remove @Import");
		assertFalse("the @Import is removed: " + after, after.contains("etk2000.jia.Import"));
		assertTrue("the rest of the class is intact: " + after, after.contains("long ts;"));
	}

	public void testUnusedFixRemovesOnlyTheUnusedEntryFromContainer() {
		String after = applyFix(
				"@com.etk2000.jia.Imports({\n"
						+ "    @com.etk2000.jia.Import(type = java.util.Date.class, as = \"JDate\"),\n"
						+ "    @com.etk2000.jia.Import(type = lib.Other.class, as = \"O\")\n"
						+ "})\n"
						+ "class H { O o; }\n",
				new UnusedImportAliasInspection(), "Remove @Import");
		assertFalse("the unused entry is gone: " + after, after.contains("java.util.Date.class"));
		assertTrue("the used entry is kept: " + after, after.contains("lib.Other.class"));
		assertTrue("the used entry keeps resolving: " + after, after.contains("O o;"));
	}

	public void testUnusedFixRemovesWholeContainerWhenSoleEntry() {
		String after = applyFix(
				"@com.etk2000.jia.Imports({\n"
						+ "    @com.etk2000.jia.Import(type = java.util.Date.class, as = \"JDate\")\n"
						+ "})\n"
						+ "class H { long ts; }\n",
				new UnusedImportAliasInspection(), "Remove @Import");
		assertFalse("the whole @Imports is removed with its sole entry: " + after, after.contains("Import"));
		assertTrue("the class body is intact: " + after, after.contains("long ts;"));
	}

	// In each of these the alias's ONLY use is the named position, so an inspection blind to it would wrongly
	// offer to delete the @Import.

	public void testUnusedNotFlaggedWhenOnlyUseIsAConstructorReference() {
		List<HighlightInfo> infos = highlight(
				JDATE + "\nclass H { java.util.function.Supplier<java.util.Date> s = JDate::new; }\n",
				new UnusedImportAliasInspection());
		assertFalse("a `JDate::new` usage counts", hasAnywhere(infos, UNUSED));
	}

	public void testUnusedNotFlaggedWhenOnlyUseIsAnUnboundMethodReference() {
		List<HighlightInfo> infos = highlight(
				JDATE + "\nclass H { java.util.function.Function<java.util.Date, Long> f = JDate::getTime; }\n",
				new UnusedImportAliasInspection());
		assertFalse("a `JDate::getTime` usage counts", hasAnywhere(infos, UNUSED));
	}

	public void testUnusedNotFlaggedWhenOnlyUseIsAnIntersectionCast() {
		List<HighlightInfo> infos = highlight(
				JDATE + "\nclass H { Object m(Object o) { return (JDate & java.io.Serializable) o; } }\n",
				new UnusedImportAliasInspection());
		assertFalse("an intersection-cast usage counts", hasAnywhere(infos, UNUSED));
	}

	public void testUnusedNotFlaggedWhenOnlyUseIsAPermitsClause() {
		List<HighlightInfo> infos = highlight(
				"@com.etk2000.jia.Import(type = H.Leaf.class, as = \"LeafAlias\")\n"
						+ "class H {\n"
						+ "    sealed static class Root permits LeafAlias {}\n"
						+ "    static final class Leaf extends Root {}\n"
						+ "}\n",
				new UnusedImportAliasInspection());
		assertFalse("a `permits LeafAlias` usage counts", hasAnywhere(infos, UNUSED));
	}

	public void testUnusedNotFlaggedWhenDeclaredThroughBracelessContainer() {
		List<HighlightInfo> infos = highlight(
				"@com.etk2000.jia.Imports(@com.etk2000.jia.Import(type = java.util.Date.class, as = \"JDate\"))\n"
						+ "class H { JDate f; }\n",
				new UnusedImportAliasInspection());
		assertFalse("the brace-less container declares a real alias", hasAnywhere(infos, UNUSED));
	}
}
