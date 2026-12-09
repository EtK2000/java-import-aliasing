package com.etk2000.jia.intellij.androidstudio;

import com.etk2000.jia.intellij.AliasIdeTestBase;
import com.intellij.codeInsight.lookup.LookupElement;
import com.intellij.facet.Facet;
import com.intellij.facet.FacetManager;
import com.intellij.facet.FacetType;
import com.intellij.facet.FacetTypeRegistry;
import com.intellij.facet.ModifiableFacetModel;
import com.intellij.lang.documentation.ide.IdeDocumentationTargetProvider;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.application.ReadAction;
import com.intellij.openapi.application.WriteAction;
import com.intellij.openapi.util.ThrowableComputable;
import com.intellij.platform.backend.documentation.DocumentationTarget;
import com.intellij.psi.PsiClass;
import com.intellij.psi.PsiElement;
import com.intellij.testFramework.PsiTestUtil;

import java.nio.file.Path;
import java.util.concurrent.ExecutionException;

/**
 * Runs only in Android Studio ({@code testAndroidStudio}): its SDK documentation provider claims any element that
 * navigates into a jar named {@code android.jar}, once the project has an Android facet, and would render the
 * synthetic alias's {@code AndroidR extends android.R} header unless the alias is swapped for its target first.
 */
public class AndroidSdkAliasDocumentationTest extends AliasIdeTestBase {

	private static final String HOST_HEADER = "@com.etk2000.jia.Import(type = android.R.class, as = \"AndroidR\")\n";

	private Facet<?> androidFacet;

	@Override
	protected void setUp() throws Exception {
		super.setUp();
		Path jar = androidJar();
		PsiTestUtil.addLibrary(getTestRootDisposable(), getModule(), "android-sdk", jar.getParent().toString(),
				jar.getFileName().toString());
		FacetType<?, ?> androidFacetType = FacetTypeRegistry.getInstance().findFacetType("android");
		assertNotNull("the Android plugin must be loaded: run this via testAndroidStudio", androidFacetType);
		androidFacet = WriteAction.computeAndWait(() -> {
			ModifiableFacetModel model = FacetManager.getInstance(getModule()).createModifiableModel();
			Facet<?> facet = FacetManager.getInstance(getModule()).createFacet(androidFacetType, "Android", null);
			model.addFacet(facet);
			model.commit();
			return facet;
		});
	}

	@Override
	protected void tearDown() throws Exception {
		try {
			if (androidFacet != null) {
				WriteAction.runAndWait(() -> {
					ModifiableFacetModel model = FacetManager.getInstance(getModule()).createModifiableModel();
					model.removeFacet(androidFacet);
					model.commit();
				});
			}
		}
		catch (Throwable t) {
			addSuppressedException(t);
		}
		finally {
			super.tearDown();
		}
	}

	private static Path androidJar() {
		String jar = System.getProperty("jia.androidSdkStubJar");
		assertNotNull("jia.androidSdkStubJar is unset: run this via testAndroidStudio", jar);
		return Path.of(jar);
	}

	private PsiClass androidR() {
		PsiClass r = myFixture.findClass("android.R");
		assertTrue("android.R must come from the stub android.jar",
				r.getContainingFile().getVirtualFile().getPath().contains("android.jar!"));
		return r;
	}

	/** The provider check proves the harness reproduces the bug's precondition. */
	private static void assertSdkProviderDocuments(PsiElement expected, DocumentationTarget target) {
		assertTrue("Android Studio's SDK provider must document this: " + target.getClass().getName(),
				target.getClass().getName().startsWith("com.android.tools.idea.editing.documentation.target.AndroidSdk"));
		assertEquals(expected, target.getNavigatable());
	}

	/** Android Studio's symbol documentation provider asserts it runs off the EDT, as the IDE's hover does. */
	private static <T> T inBackgroundReadAction(ThrowableComputable<T, RuntimeException> lookup) {
		try {
			return ApplicationManager.getApplication().executeOnPooledThread(() -> ReadAction.compute(lookup)).get();
		}
		catch (InterruptedException | ExecutionException e) {
			throw new AssertionError(e);
		}
	}

	private DocumentationTarget targetAtCaret(String body) {
		myFixture.configureByText("Host.java", HOST_HEADER + "public class Host {\n" + body + "\n}");
		int offset = myFixture.getCaretOffset();
		return assertOneElement(inBackgroundReadAction(() -> IdeDocumentationTargetProvider.getInstance(getProject())
				.documentationTargets(myFixture.getEditor(), myFixture.getFile(), offset)));
	}

	public void testSdkClassControlIsDocumentedByAndroidProvider() {
		assertSdkProviderDocuments(androidR(), targetAtCaret("    android.<caret>R field;"));
	}

	public void testAliasOfSdkClassDocumentsTheSdkClass() {
		assertSdkProviderDocuments(androidR(), targetAtCaret("    Android<caret>R field;"));
	}

	public void testCaretRightAfterAliasOfSdkClassDocumentsTheSdkClass() {
		assertSdkProviderDocuments(androidR(), targetAtCaret("    AndroidR<caret> field;"));
	}

	public void testAliasConstructorOfSdkClassDocumentsTheSdkConstructor() {
		assertSdkProviderDocuments(androidR().getConstructors()[0], targetAtCaret("    Object o = new Android<caret>R();"));
	}

	public void testAliasCompletionItemOfSdkClassDocumentsTheSdkClass() {
		myFixture.configureByText("Host.java", HOST_HEADER + "public class Host { A<caret> field; }");
		LookupElement item = lookupItem(myFixture.completeBasic(), "AndroidR");
		assertSdkProviderDocuments(androidR(), assertOneElement(inBackgroundReadAction(() -> IdeDocumentationTargetProvider
				.getInstance(getProject()).documentationTargets(myFixture.getEditor(), myFixture.getFile(), item))));
	}
}
