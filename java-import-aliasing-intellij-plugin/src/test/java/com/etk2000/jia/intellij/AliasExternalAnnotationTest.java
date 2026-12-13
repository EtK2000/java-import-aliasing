package com.etk2000.jia.intellij;

import com.intellij.codeInsight.AnnotationUtil;
import com.intellij.openapi.roots.libraries.Library;
import com.intellij.openapi.vfs.JarFileSystem;
import com.intellij.openapi.vfs.LocalFileSystem;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.openapi.vfs.newvfs.impl.VfsRootAccess;
import com.intellij.psi.PsiModifierListOwner;
import com.intellij.psi.PsiParameter;
import com.intellij.testFramework.IndexingTestUtil;
import com.intellij.testFramework.PsiTestUtil;

import java.nio.file.Path;
import java.util.List;

/**
 * An alias's constructors carry the target constructor's external annotations, which a library like the Android SDK
 * ships outside its classes, keyed by the target's own signature. Android lint reads them through
 * {@link AnnotationUtil#getAllAnnotations}, e.g. the {@code @IntDef} on {@code NotificationChannel}'s importance.
 */
public class AliasExternalAnnotationTest extends AliasIdeTestBase {

	private Library sdk;

	@Override
	protected void setUp() throws Exception {
		super.setUp();
		VirtualFile jar = LocalFileSystem.getInstance().refreshAndFindFileByNioFile(androidSdkStubJar());
		assertNotNull(jar);
		Path annotations = androidSdkStubAnnotations();
		// Outside the user's home, as in some checkouts, the test framework would refuse to read src/.
		VfsRootAccess.allowRootAccess(getTestRootDisposable(), annotations.toString());
		assertNotNull(LocalFileSystem.getInstance().refreshAndFindFileByNioFile(annotations));
		sdk = PsiTestUtil.newLibrary("android-sdk-stub")
				.classesRoot(JarFileSystem.getInstance().getJarRootForLocalFile(jar))
				.externalAnnotationsRoot(annotations.toString())
				.addTo(getModule());
		IndexingTestUtil.waitUntilIndexesAreReady(getProject());
	}

	@Override
	protected void tearDown() throws Exception {
		try {
			if (sdk != null) {
				PsiTestUtil.removeLibrary(getModule(), sdk);
			}
		}
		catch (Throwable t) {
			addSuppressedException(t);
		}
		finally {
			super.tearDown();
		}
	}

	private PsiParameter[] aliasConstructorParameters() {
		return aliasConstructors("android.app.NotificationChannel").get(0).getParameterList().getParameters();
	}

	private static List<String> allAnnotations(PsiModifierListOwner owner) {
		return annotationNames(AnnotationUtil.getAllAnnotations(owner, false, null, true));
	}

	public void testTargetParameterHasTheExternalAnnotation() {
		PsiParameter importance = myFixture.findClass("android.app.NotificationChannel").getConstructors()[0]
				.getParameterList().getParameter(2);
		assertEquals("the stub library's annotations root must apply", List.of("androidx.annotation.IntDef"),
				allAnnotations(importance));
	}

	public void testExternalAnnotationIsMirrored() {
		assertEquals(List.of("androidx.annotation.IntDef"), allAnnotations(aliasConstructorParameters()[2]));
	}

	public void testExternalConstructorAnnotationIsMirrored() {
		assertEquals(List.of("androidx.annotation.RequiresApi"),
				allAnnotations(aliasConstructors("android.app.NotificationChannel").get(0)));
	}

	public void testExternalAnnotationStaysOnItsOwnParameter() {
		PsiParameter[] parameters = aliasConstructorParameters();
		assertEquals(List.of(), allAnnotations(parameters[0]));
		assertEquals(List.of(), allAnnotations(parameters[1]));
	}
}
