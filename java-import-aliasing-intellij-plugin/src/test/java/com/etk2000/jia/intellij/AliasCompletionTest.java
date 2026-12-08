package com.etk2000.jia.intellij;

import com.intellij.codeInsight.lookup.LookupElement;
import com.intellij.codeInsight.lookup.LookupElementPresentation;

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
		for (LookupElement item : items) {
			if (lookupString.equals(item.getLookupString())) {
				return LookupElementPresentation.renderElement(item);
			}
		}
		throw new AssertionError("no completion item '" + lookupString + "'");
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
}
