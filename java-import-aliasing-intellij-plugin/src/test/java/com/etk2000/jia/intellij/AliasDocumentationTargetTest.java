package com.etk2000.jia.intellij;

import com.intellij.codeInsight.lookup.LookupElement;
import com.intellij.lang.documentation.ide.IdeDocumentationTargetProvider;
import com.intellij.lang.documentation.psi.PsiElementDocumentationTarget;
import com.intellij.lang.documentation.psi.UtilKt;
import com.intellij.openapi.extensions.LoadingOrder;
import com.intellij.platform.backend.documentation.DocumentationTarget;
import com.intellij.platform.backend.documentation.PsiDocumentationTargetProvider;
import com.intellij.psi.PsiClass;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.psi.PsiMethod;
import com.intellij.testFramework.DumbModeTestUtils;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * What the IDE documents for an alias, end to end: the target, before any {@code psiTargetProvider} (like Android
 * Studio's SDK provider) is handed the synthetic class.
 */
public class AliasDocumentationTargetTest extends AliasIdeTestBase {

	/** Stands in for Android Studio's SDK provider: claims whatever navigates into the target's file. */
	private static final class SdkStyleProvider implements PsiDocumentationTargetProvider {
		final List<PsiElement> claimed = new ArrayList<>();

		@Override
		public @Nullable DocumentationTarget documentationTarget(@NotNull PsiElement element, @Nullable PsiElement originalElement) {
			PsiFile file = element.getNavigationElement().getContainingFile();
			if (file == null || !"Documented.java".equals(file.getName())) {
				return null;
			}
			claimed.add(element);
			return UtilKt.createPsiDocumentationTarget(element, originalElement);
		}
	}

	@Override
	protected void setUp() throws Exception {
		super.setUp();
		addDocumentedClass();
	}

	private SdkStyleProvider registerSdkStyleProvider() {
		SdkStyleProvider provider = new SdkStyleProvider();
		PsiDocumentationTargetProvider.EP_NAME.getPoint().registerExtension(provider, LoadingOrder.FIRST, getTestRootDisposable());
		return provider;
	}

	private List<? extends DocumentationTarget> targetsAtCaret(String body) {
		myFixture.configureByText("DocHost.java", DOCUMENTED_ALIAS + "public class DocHost {\n" + body + "\n}");
		return IdeDocumentationTargetProvider.getInstance(getProject())
				.documentationTargets(myFixture.getEditor(), myFixture.getFile(), myFixture.getCaretOffset());
	}

	private static PsiElement documentedElement(List<? extends DocumentationTarget> targets) {
		return assertInstanceOf(assertOneElement(targets), PsiElementDocumentationTarget.class).getTargetElement();
	}

	private PsiClass documentedClass() {
		return myFixture.findClass("lib.Documented");
	}

	private PsiMethod documentedConstructor() {
		return documentedClass().getConstructors()[0];
	}

	public void testAliasTypeReferenceDocumentsTarget() {
		PsiElement documented = documentedElement(targetsAtCaret("    DA<caret>lias field;"));
		assertEquals(documentedClass(), documented);
		assertEquals("parity with the unaliased reference",
				documentedElement(targetsAtCaret("    lib.Docu<caret>mented field;")), documented);
	}

	public void testAliasTypeReferenceReachesSdkStyleProviderAsTarget() {
		SdkStyleProvider provider = registerSdkStyleProvider();
		assertEquals(documentedClass(), documentedElement(targetsAtCaret("    DA<caret>lias field;")));
		assertEquals(List.of(documentedClass()), provider.claimed);
	}

	public void testCaretRightAfterAliasReachesSdkStyleProviderAsTarget() {
		SdkStyleProvider provider = registerSdkStyleProvider();
		assertEquals(documentedClass(), documentedElement(targetsAtCaret("    DAlias<caret> field;")));
		assertEquals(List.of(documentedClass()), provider.claimed);
	}

	public void testAliasConstructorCallDocumentsTargetConstructor() {
		PsiElement documented = documentedElement(targetsAtCaret("    Object o = new DA<caret>lias(1);"));
		assertEquals(documentedConstructor(), documented);
		assertEquals("parity with the unaliased constructor call",
				documentedElement(targetsAtCaret("    Object o = new lib.Docu<caret>mented(1);")), documented);
	}

	public void testAliasConstructorCallReachesSdkStyleProviderAsTargetConstructor() {
		SdkStyleProvider provider = registerSdkStyleProvider();
		assertEquals(documentedConstructor(), documentedElement(targetsAtCaret("    Object o = new DA<caret>lias(1);")));
		assertEquals(List.of(documentedConstructor()), provider.claimed);
	}

	public void testAliasAnonymousSubclassDocumentsLikeTheUnaliasedOne() {
		PsiElement documented = documentedElement(targetsAtCaret("    Object o = new DA<caret>lias(1) {};"));
		assertEquals("parity with the unaliased anonymous subclass",
				documentedElement(targetsAtCaret("    Object o = new lib.Docu<caret>mented(1) {};")), documented);
	}

	private PsiElement customElementAt(int offset) {
		return new AliasDocumentationProvider().getCustomDocumentationElement(myFixture.getEditor(), myFixture.getFile(),
				myFixture.getFile().findElementAt(offset), offset);
	}

	private PsiElement customElementAtCaret() {
		return customElementAt(myFixture.getCaretOffset());
	}

	public void testDumbModeLeftToPlatform() {
		myFixture.configureByText("DocHost.java", DOCUMENTED_ALIAS + "public class DocHost { DA<caret>lias field; }");
		DumbModeTestUtils.runInDumbModeSynchronously(getProject(), () -> assertNull(customElementAtCaret()));
	}

	public void testOpenLookupDoesNotRedirectDocsElsewhere() {
		myFixture.configureByText("DocHost.java", DOCUMENTED_ALIAS + "public class DocHost { String s; D<caret> field; }");
		LookupElement alias = lookupItem(myFixture.completeBasic(), "DAlias");
		myFixture.getLookup().setCurrentItem(alias);
		int elsewhere = myFixture.getFile().getText().indexOf("String") + 1;
		assertNull("the selected lookup item must not stand in for what's under the caret", customElementAt(elsewhere));
	}

	public void testAliasOfUnresolvedTargetLeftToPlatform() {
		myFixture.configureByText("DocHost.java", "@com.etk2000.jia.Import(type = Missing.class, as = \"MAlias\")\n"
				+ "public class DocHost { MA<caret>lias field; }");
		assertNull(customElementAtCaret());
	}

	public void testNonAliasReferenceLeftToPlatform() {
		myFixture.configureByText("Plain.java", "public class Plain { lib.Docu<caret>mented field; }");
		assertNull(customElementAtCaret());
	}

	private LookupElement completionItem(String lookupString) {
		myFixture.configureByText("DocHost.java", DOCUMENTED_ALIAS + "public class DocHost { D<caret> field; }");
		return lookupItem(myFixture.completeBasic(), lookupString);
	}

	public void testAliasCompletionItemReachesSdkStyleProviderAsTarget() {
		LookupElement item = completionItem("DAlias");
		SdkStyleProvider provider = registerSdkStyleProvider();
		List<? extends DocumentationTarget> targets = IdeDocumentationTargetProvider.getInstance(getProject())
				.documentationTargets(myFixture.getEditor(), myFixture.getFile(), item);
		assertEquals(documentedClass(), documentedElement(targets));
		assertEquals(List.of(documentedClass()), provider.claimed);
	}

	public void testNonAliasCompletionItemLeftToPlatform() {
		LookupElement item = completionItem("DocHost");
		assertNull(new AliasDocumentationProvider()
				.getDocumentationElementForLookupItem(getPsiManager(), item.getObject(), item.getPsiElement()));
	}
}
