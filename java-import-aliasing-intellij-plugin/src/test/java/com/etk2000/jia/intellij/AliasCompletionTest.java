package com.etk2000.jia.intellij;

import com.intellij.codeInsight.completion.CompletionType;
import com.intellij.codeInsight.lookup.Lookup;
import com.intellij.codeInsight.lookup.LookupElement;
import com.intellij.codeInsight.lookup.LookupElementPresentation;
import com.intellij.openapi.util.registry.Registry;

import java.awt.Color;
import java.util.Map;

public class AliasCompletionTest extends AliasIdeTestBase {

	private static final Map<String, String> TALIAS = Map.of("TAlias", "Target");

	public void testRewriteBareAliasType() {
		assertEquals("Target", AliasCompletionContributor.rewrite("TAlias", TALIAS));
	}

	public void testRewriteGenericArgument() {
		assertEquals("Class<Target>", AliasCompletionContributor.rewrite("Class<TAlias>", TALIAS));
	}

	public void testRewriteParameterList() {
		assertEquals("(Target date)", AliasCompletionContributor.rewrite("(TAlias date)", TALIAS));
	}

	public void testRewriteArray() {
		assertEquals("Target[]", AliasCompletionContributor.rewrite("TAlias[]", TALIAS));
	}

	public void testRewriteMultipleOccurrences() {
		assertEquals("Map<Target, Target>", AliasCompletionContributor.rewrite("Map<TAlias, TAlias>", TALIAS));
	}

	public void testRewriteMultipleAliases() {
		Map<String, String> two = Map.of("TAlias", "Target", "OAlias", "Other");
		assertEquals("Map<Target, Other>", AliasCompletionContributor.rewrite("Map<TAlias, OAlias>", two));
	}

	public void testRewriteLeavesPartialWordAlone() {
		assertNull("a prefix match is not a whole word", AliasCompletionContributor.rewrite("TAliasX", TALIAS));
		assertNull("a suffix match is not a whole word", AliasCompletionContributor.rewrite("XTAlias", TALIAS));
	}

	public void testRewriteAliasFreeReturnsNull() {
		assertNull("no alias, no rewrite", AliasCompletionContributor.rewrite("int", TALIAS));
	}

	public void testRewriteBlankReturnsNull() {
		assertNull(AliasCompletionContributor.rewrite(null, TALIAS));
		assertNull(AliasCompletionContributor.rewrite("", TALIAS));
	}

	public void testPresentationLeavesItemTextUntouched() {
		LookupElementPresentation presentation = new LookupElementPresentation();
		presentation.setItemText("TAlias");
		AliasCompletionContributor.rewritePresentation(presentation, TALIAS);
		assertEquals("the insertable item text must never be rewritten", "TAlias", presentation.getItemText());
	}

	public void testPresentationRewritesTypeTextPreservingGrayed() {
		LookupElementPresentation presentation = new LookupElementPresentation();
		presentation.setItemText("make");
		presentation.setTypeText("TAlias");
		presentation.setTypeGrayed(true);
		AliasCompletionContributor.rewritePresentation(presentation, TALIAS);
		assertEquals("Target", presentation.getTypeText());
		assertTrue("grayed styling is preserved", presentation.isTypeGrayed());
	}

	public void testPresentationRewritesTailPreservingGrayed() {
		LookupElementPresentation presentation = new LookupElementPresentation();
		presentation.setItemText("epochOf");
		presentation.setTypeText("long");
		presentation.appendTailText("(TAlias d)", true);
		AliasCompletionContributor.rewritePresentation(presentation, TALIAS);
		assertEquals("(Target d)", presentation.getTailText());
		assertTrue("the tail fragment stays grayed", presentation.getTailFragments().get(0).isGrayed());
		assertEquals("an alias-free type text is left alone", "long", presentation.getTypeText());
	}

	public void testPresentationRewritesColoredTailKeepingItsColor() {
		LookupElementPresentation presentation = new LookupElementPresentation();
		presentation.setItemText("make");
		presentation.setTailText(" (TAlias)", Color.RED);
		AliasCompletionContributor.rewritePresentation(presentation, TALIAS);
		assertEquals(" (Target)", presentation.getTailText());
		assertEquals(Color.RED, presentation.getTailFragments().get(0).getForegroundColor());
	}

	public void testPresentationAliasFreeIsNoOp() {
		LookupElementPresentation presentation = new LookupElementPresentation();
		presentation.setItemText("label");
		presentation.setTypeText("String");
		AliasCompletionContributor.rewritePresentation(presentation, TALIAS);
		assertEquals("String", presentation.getTypeText());
	}

	private LookupElement[] completeHostMembers() {
		addHost("    TAlias field;\n"
				+ "    TAlias make() { return null; }\n"
				+ "    long epochOf(TAlias date) { return date.tick(); }\n"
				+ "    java.util.List<TAlias> boxed() { return null; }\n"
				+ "    int plain;\n"
				+ "    String label() { return \"\"; }\n");
		myFixture.configureByText("Use.java", "class Use { void m(Host h) { h.<caret> } }");
		LookupElement[] items = myFixture.completeBasic();
		assertNotNull("member completion produced no lookup list", items);
		return items;
	}

	private static LookupElementPresentation present(LookupElement[] items, String lookupString) {
		return LookupElementPresentation.renderElement(lookupItem(items, lookupString));
	}

	public void testCompletionRewritesFieldTypeText() {
		String type = present(completeHostMembers(), "field").getTypeText();
		assertTrue("field type reads as the target: " + type, type.contains("Target"));
		assertFalse("field type does not leak the alias: " + type, type.contains("TAlias"));
	}

	public void testCompletionRewritesReturnTypeText() {
		String type = present(completeHostMembers(), "make").getTypeText();
		assertTrue("return type reads as the target: " + type, type.contains("Target"));
		assertFalse("return type does not leak the alias: " + type, type.contains("TAlias"));
	}

	public void testCompletionRewritesParameterTailText() {
		LookupElementPresentation presentation = present(completeHostMembers(), "epochOf");
		String tail = presentation.getTailText();
		assertTrue("parameter reads as the target: " + tail, tail.contains("Target"));
		assertFalse("parameter does not leak the alias: " + tail, tail.contains("TAlias"));
		assertEquals("the alias-free return type is left alone", "long", presentation.getTypeText());
	}

	public void testCompletionRewritesGenericTypeText() {
		String type = present(completeHostMembers(), "boxed").getTypeText();
		assertTrue("generic reads as List<Target>: " + type, type.contains("List<Target>"));
		assertFalse("generic does not leak the alias: " + type, type.contains("TAlias"));
	}

	public void testCompletionLeavesAliasFreeMembersUntouched() {
		LookupElement[] items = completeHostMembers();
		assertEquals("int", present(items, "plain").getTypeText());
		assertEquals("String", present(items, "label").getTypeText());
	}

	public void testCompletionNoAliasesInScopeIsNoOp() {
		myFixture.addClass("public class Plain { long value; }");
		myFixture.configureByText("UsePlain.java", "class UsePlain { void m(Plain p) { p.<caret> } }");
		LookupElement[] items = myFixture.completeBasic();
		assertNotNull(items);
		assertEquals("a class without aliases is rendered by the platform, unchanged",
				"long", present(items, "value").getTypeText());
	}

	public void testCompletionDoesNotRewriteAliasTypeNameItem() {
		myFixture.configureByText("Host.java",
				"@com.etk2000.jia.Import(type = lib.Target.class, as = \"TAlias\")\n"
						+ "@com.etk2000.jia.Import(type = lib.Other.class, as = \"TOther\")\n"
						+ "public class Host {\n    T<caret> field;\n}\n");
		LookupElement[] items = myFixture.completeBasic();
		assertNotNull("two matching aliases keep the completion list open", items);
		assertEquals("completing the alias as a type shows and inserts the alias name, not the target",
				"TAlias", present(items, "TAlias").getItemText());
	}

	private LookupElement[] completeTypeNamesInPackagedHost() {
		myFixture.configureByText("Host.java", "package host;\n"
				+ "@com.etk2000.jia.Import(type = lib.Target.class, as = \"TAlias\")\n"
				+ "public class Host {\n    T<caret> field;\n}\n");
		return myFixture.complete(CompletionType.BASIC, 2);
	}

	public void testCompletionAliasTypeItemShowsTargetPackage() {
		LookupElement[] items = completeTypeNamesInPackagedHost();
		String aliasTail = present(items, "TAlias").getTailText();
		assertFalse("the alias is not in the default package: " + aliasTail, aliasTail.contains("default package"));
		assertEquals("the alias reads as living in its target's package", present(items, "Target").getTailText(), aliasTail);
	}

	public void testCompletionRealTypeItemKeepsItsPackage() {
		assertTrue(present(completeTypeNamesInPackagedHost(), "Target").getTailText().contains("lib"));
	}

	private String smartNewTail(String declaredType, String lookupString) {
		myFixture.configureByText("Host.java", "package host;\n"
				+ "@com.etk2000.jia.Import(type = java.lang.Runnable.class, as = \"JRun\")\n"
				+ "public class Host {\n    " + declaredType + " r = new <caret>\n}\n");
		return present(myFixture.complete(CompletionType.SMART), lookupString).getTailText();
	}

	public void testCompletionAnonymousAliasItemShowsTargetPackage() {
		assertEquals("the anonymous-class item reads like the target's", smartNewTail("Runnable", "Runnable"),
				smartNewTail("JRun", "JRun"));
	}

	public void testCompletionAliasConstructorItemShowsTargetPackage() {
		Registry.get("java.completion.show.constructors").setValue(true, getTestRootDisposable());
		myFixture.configureByText("Host.java", "package host;\n"
				+ "@com.etk2000.jia.Import(type = lib.Target.class, as = \"TAlias\")\n"
				+ "public class Host {\n    TAlias x = new TA<caret>\n}\n");
		String tail = present(myFixture.completeBasic(), "TAlias").getTailText();
		assertTrue("the constructor item reads as living in its target's package: " + tail, tail.endsWith("(lib)"));
	}

	public void testCompletingAliasInsertsAliasWithoutImportingTarget() {
		myFixture.configureByText("Host.java", "package host;\n"
				+ "@com.etk2000.jia.Import(type = lib.Target.class, as = \"TAlias\")\n"
				+ "@com.etk2000.jia.Import(type = lib.Other.class, as = \"TAlt\")\n"
				+ "public class Host {\n    TA<caret> field;\n}\n");
		LookupElement alias = lookupItem(myFixture.completeBasic(), "TAlias");
		myFixture.getLookup().setCurrentItem(alias);
		myFixture.finishLookup(Lookup.NORMAL_SELECT_CHAR);
		String text = myFixture.getEditor().getDocument().getText();
		assertTrue("the alias name is inserted: " + text, text.contains("    TAlias field;"));
		assertFalse("the target is not imported: " + text, text.contains("import lib.Target"));
		assertFalse("the target is not spelled out: " + text, text.contains("lib.Target field"));
	}

	public void testCompletionAliasOfUnresolvedTargetKeepsItsTail() {
		myFixture.configureByText("Host.java", "package host;\n"
				+ "@com.etk2000.jia.Import(type = Missing.class, as = \"MAlias\")\n"
				+ "@com.etk2000.jia.Import(type = lib.Target.class, as = \"MTarget\")\n"
				+ "public class Host {\n    MA<caret> field;\n}\n");
		assertEquals("with no target to relocate to, the platform's label stands", " default package",
				present(myFixture.completeBasic(), "MAlias").getTailText());
	}
}
