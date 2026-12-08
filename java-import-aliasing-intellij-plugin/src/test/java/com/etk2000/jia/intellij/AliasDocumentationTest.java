package com.etk2000.jia.intellij;

import com.intellij.lang.LanguageDocumentation;
import com.intellij.lang.documentation.DocumentationProvider;
import com.intellij.openapi.editor.colors.EditorColorsManager;
import com.intellij.psi.PsiClass;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiMethod;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class AliasDocumentationTest extends AliasIdeTestBase {

	private PsiClass addDocumentedAliasHost() {
		myFixture.addClass("package lib; /** Doc for the target type. */ public class Documented {\n"
				+ "    /** Doc for the target constructor. */ public Documented(long t) {}\n"
				+ "    public long z() { return 0; }\n"
				+ "}");
		return myFixture.addClass(
				"@com.etk2000.jia.Import(type = lib.Documented.class, as = \"DAlias\")\n"
						+ "public class DocHost { DAlias field; }");
	}

	public void testTypeDocDelegatesToTarget() {
		PsiClass alias = addDocumentedAliasHost().findInnerClassByName("DAlias", false);
		String doc = new AliasDocumentationProvider().generateDoc(alias, null);
		assertNotNull("alias type should produce documentation", doc);
		assertTrue("shows the target's Javadoc: " + doc, doc.contains("Doc for the target type."));
		assertFalse("renders the target, not the synthetic alias header: " + doc, doc.contains("DAlias"));
	}

	public void testConstructorDocDelegatesToTargetConstructor() {
		PsiClass alias = addDocumentedAliasHost().findInnerClassByName("DAlias", false);
		String doc = new AliasDocumentationProvider().generateDoc(alias.getConstructors()[0], null);
		assertNotNull("alias constructor should produce documentation", doc);
		assertTrue("shows the target constructor's Javadoc: " + doc, doc.contains("Doc for the target constructor."));
	}

	public void testQuickNavigateInfoDelegatesToTarget() {
		PsiClass alias = addDocumentedAliasHost().findInnerClassByName("DAlias", false);
		String info = new AliasDocumentationProvider().getQuickNavigateInfo(alias, null);
		assertNotNull("alias type should produce quick-navigate info", info);
		assertTrue("shows the target type: " + info, info.contains("Documented"));
		assertFalse("not the synthetic alias header: " + info, info.contains("DAlias"));
	}

	public void testProviderIgnoresNonAliasElements() {
		addDocumentedAliasHost();
		PsiClass real = myFixture.findClass("lib.Documented");
		AliasDocumentationProvider provider = new AliasDocumentationProvider();
		assertNull("must not hijack real classes' docs", provider.generateDoc(real, null));
		assertNull("must not hijack real classes' quick info", provider.getQuickNavigateInfo(real, null));
	}

	private static DocumentationProvider registeredProviderFor(PsiElement element) {
		return LanguageDocumentation.INSTANCE.forLanguage(element.getLanguage());
	}

	public void testDocumentationProviderIsRegisteredAndWins() {
		PsiClass alias = addDocumentedAliasHost().findInnerClassByName("DAlias", false);
		DocumentationProvider registered = registeredProviderFor(alias);
		String doc = registered.generateDoc(alias, null);
		assertNotNull("registered provider chain should document the alias", doc);
		assertTrue("order=first must show the target's Javadoc: " + doc, doc.contains("Doc for the target type."));
		assertFalse("the platform's bare synthetic header must not win: " + doc, doc.contains("DAlias"));
	}

	private String quickNav(PsiElement element) {
		return new AliasDocumentationProvider().getQuickNavigateInfo(element, null);
	}

	public void testQuickNavRewritesAliasReturnType() {
		PsiClass host = addHost("    TAlias make() { return null; }");
		String info = quickNav(host.findMethodsByName("make", false)[0]);
		assertNotNull(info);
		assertTrue("shows the target: " + info, info.contains("Target"));
		assertFalse("does not leak the alias: " + info, info.contains("TAlias"));
	}

	public void testQuickNavRewritesAliasParameter() {
		PsiClass host = addHost("    long epoch(TAlias d) { return d.tick(); }");
		String info = quickNav(host.findMethodsByName("epoch", false)[0]);
		assertNotNull(info);
		assertTrue("shows the target: " + info, info.contains("Target"));
		assertFalse("does not leak the alias: " + info, info.contains("TAlias"));
	}

	public void testQuickNavRewritesAliasFieldType() {
		PsiClass host = addHost("    TAlias field;");
		String info = quickNav(field(host, "field"));
		assertNotNull(info);
		assertTrue("shows the target: " + info, info.contains("Target"));
		assertFalse("does not leak the alias: " + info, info.contains("TAlias"));
	}

	public void testQuickNavRewritesAliasInGeneric() {
		PsiClass host = addHost("    Class<TAlias> ac() { return null; }");
		String info = quickNav(host.findMethodsByName("ac", false)[0]);
		assertNotNull(info);
		assertTrue("shows Class<Target>: " + info, info.contains("Class") && info.contains("Target"));
		assertFalse("does not leak the alias: " + info, info.contains("TAlias"));
	}

	public void testQuickNavLeavesAliasFreeMemberToPlatform() {
		PsiClass host = addHost("    long plain(int x) { return x; }");
		assertNull("no alias in the signature: the platform's rendering must stand",
				quickNav(host.findMethodsByName("plain", false)[0]));
	}

	public void testQuickNavLeavesAliasFreeClassToPlatform() {
		PsiClass host = myFixture.addClass("public class Plain { long f(int x) { return x; } }");
		assertNull("no aliases in scope: the platform's rendering must stand",
				quickNav(host.findMethodsByName("f", false)[0]));
	}

	public void testQuickNavRewriteIsRegisteredAndWins() {
		PsiClass host = addHost("    TAlias make() { return null; }");
		PsiMethod make = host.findMethodsByName("make", false)[0];
		String info = registeredProviderFor(make).getQuickNavigateInfo(make, make);
		assertNotNull(info);
		assertTrue("order=first rewrite must win: " + info, info.contains("Target"));
		assertFalse("alias must not leak through the chain: " + info, info.contains("TAlias"));
	}

	private static String definitionOf(String doc) {
		Matcher block = Pattern.compile("<div class='definition'>.*?</div>", Pattern.DOTALL).matcher(doc);
		assertTrue("doc must contain a definition block: " + doc, block.find());
		return block.group();
	}

	public void testHoverDocRewritesAliasReturnType() {
		PsiClass host = addHost("    TAlias make() { return null; }");
		String definition = definitionOf(new AliasDocumentationProvider()
				.generateDoc(host.findMethodsByName("make", false)[0], null));
		assertTrue("signature shows the target: " + definition, definition.contains("Target"));
		assertFalse("signature does not leak the alias: " + definition, definition.contains("TAlias"));
	}

	public void testHoverDocRewritesAliasParameter() {
		PsiClass host = addHost("    long epochOf(TAlias date) { return date.tick(); }");
		String definition = definitionOf(new AliasDocumentationProvider()
				.generateDoc(host.findMethodsByName("epochOf", false)[0], null));
		assertTrue("signature shows the target: " + definition, definition.contains("Target"));
		assertFalse("signature does not leak the alias: " + definition, definition.contains("TAlias"));
	}

	public void testHoverDocRewritesAliasInGeneric() {
		PsiClass host = addHost("    Class<TAlias> aliasClass() { return null; }");
		String definition = definitionOf(new AliasDocumentationProvider()
				.generateDoc(host.findMethodsByName("aliasClass", false)[0], null));
		assertTrue("signature shows Class<Target>: " + definition, definition.contains("Class") && definition.contains("Target"));
		assertFalse("signature does not leak the alias: " + definition, definition.contains("TAlias"));
		assertTrue("the alias type argument is a link to the target: " + definition,
				definition.contains("psi_element://lib.Target"));
	}

	public void testHoverDocRewritesAliasToClickableTargetLink() {
		PsiClass host = addHost("    TAlias make() { return null; }");
		String definition = definitionOf(new AliasDocumentationProvider()
				.generateDoc(host.findMethodsByName("make", false)[0], null));
		String foreground = String.format("#%06x", EditorColorsManager.getInstance().getGlobalScheme()
				.getDefaultForeground().getRGB() & 0xFFFFFF);
		String expectedLink = "<a href=\"psi_element://lib.Target\"><code><span style=\"color:" + foreground
				+ ";\">Target</span></code></a>";
		assertTrue("alias must render as a clickable target link in the normal colour: " + definition,
				definition.contains(expectedLink));
		assertFalse("the synthetic alias's teal span must be replaced, not kept: " + definition,
				definition.contains("20999d"));
	}

	public void testHoverDocLeavesJavadocProseUntouched() {
		PsiClass host = addHost(
				"    /** Returns a fresh TAlias. The word TAlias here is prose, not a type. */\n"
						+ "    TAlias make() { return null; }");
		String doc = new AliasDocumentationProvider().generateDoc(host.findMethodsByName("make", false)[0], null);
		assertTrue("signature is rewritten to the target: " + doc, definitionOf(doc).contains("Target"));
		assertFalse("signature does not leak the alias: " + doc, definitionOf(doc).contains("TAlias"));
		assertTrue("Javadoc prose mentioning the alias must be left verbatim: " + doc,
				doc.contains("The word TAlias here is prose"));
	}

	public void testGenerateHoverDocRewritesSignatureOnly() {
		PsiClass host = addHost(
				"    /** Prose mentioning TAlias stays. */\n"
						+ "    TAlias make() { return null; }");
		String doc = new AliasDocumentationProvider().generateHoverDoc(host.findMethodsByName("make", false)[0], null);
		assertNotNull(doc);
		assertTrue("hover signature shows the target: " + doc, definitionOf(doc).contains("Target"));
		assertFalse("hover signature does not leak the alias: " + doc, definitionOf(doc).contains("TAlias"));
		assertTrue("hover Javadoc prose is left verbatim: " + doc, doc.contains("Prose mentioning TAlias stays"));
	}

	public void testHoverDocLeavesAliasFreeMemberToPlatform() {
		PsiClass host = addHost("    long plain(int x) { return x; }");
		assertNull("no alias in the signature: the platform's rendering must stand",
				new AliasDocumentationProvider().generateDoc(host.findMethodsByName("plain", false)[0], null));
	}

	public void testHoverDocRewriteIsRegisteredAndWins() {
		PsiClass host = addHost("    TAlias make() { return null; }");
		PsiMethod make = host.findMethodsByName("make", false)[0];
		String doc = registeredProviderFor(make).generateDoc(make, make);
		assertNotNull(doc);
		assertTrue("order=first rewrite must win in the doc body: " + doc, definitionOf(doc).contains("Target"));
		assertFalse("alias must not leak through the chain: " + doc, definitionOf(doc).contains("TAlias"));
	}

	public void testHoverDocRewritesThrowsAliasToCleanTargetLink() {
		PsiClass host = myFixture.addClass(
				"@com.etk2000.jia.Import(type = java.io.IOException.class, as = \"JEx\")\n"
						+ "public class ExHost { void mayThrow() throws JEx {} }");
		String definition = definitionOf(new AliasDocumentationProvider()
				.generateDoc(host.findMethodsByName("mayThrow", false)[0], null));
		assertTrue("the throws type links to the real target: " + definition,
				definition.contains("psi_element://java.io.IOException"));
		assertFalse("no stale host-qualified alias on the throws type: " + definition, definition.contains("ExHost"));
		assertFalse("the alias name must not leak into the signature: " + definition, definition.contains("JEx"));
	}
}
