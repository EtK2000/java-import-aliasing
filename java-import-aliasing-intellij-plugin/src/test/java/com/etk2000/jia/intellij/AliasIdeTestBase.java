package com.etk2000.jia.intellij;

import com.intellij.codeInsight.daemon.impl.HighlightInfo;
import com.intellij.codeInsight.lookup.LookupElement;
import com.intellij.lang.annotation.HighlightSeverity;
import com.intellij.openapi.application.AccessToken;
import com.intellij.psi.JavaPsiFacade;
import com.intellij.psi.PsiAnnotation;
import com.intellij.psi.PsiClass;
import com.intellij.psi.PsiField;
import com.intellij.psi.PsiMethod;
import com.intellij.psi.PsiType;
import com.intellij.testFramework.LightProjectDescriptor;
import com.intellij.testFramework.LoggedErrorProcessor;
import com.intellij.testFramework.fixtures.LightJavaCodeInsightFixtureTestCase;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

public abstract class AliasIdeTestBase extends LightJavaCodeInsightFixtureTestCase {

	private AccessToken suppressedNoise;

	@Override
	protected LightProjectDescriptor getProjectDescriptor() {
		return JAVA_LATEST_WITH_LATEST_JDK;
	}

	@Override
	protected void setUp() throws Exception {
		super.setUp();
		suppressedNoise = LoggedErrorProcessor.executeWith(new LoggedErrorProcessor() {
			@Override
			public Set<Action> processError(String category, String message, String[] details, Throwable t) {
				return isKnownDistroNoise(message, t) ? Action.NONE : super.processError(category, message, details, t);
			}
		});
		myFixture.addClass("package com.etk2000.jia; import java.lang.annotation.*; "
				+ "@Target(ElementType.TYPE) @Retention(RetentionPolicy.SOURCE) @Repeatable(Imports.class) "
				+ "public @interface Import { Class<?> type(); String as(); }");
		myFixture.addClass("package com.etk2000.jia; import java.lang.annotation.*; "
				+ "@Target(ElementType.TYPE) @Retention(RetentionPolicy.SOURCE) "
				+ "public @interface Imports { Import[] value(); }");
		myFixture.addClass("package lib; public class Target { "
				+ "public Target() {} public Target(long t) {} public long tick() { return 0; } }");
		myFixture.addClass("package lib; public class Other { "
				+ "public Other() {} public String name() { return \"\"; } }");
		myFixture.addClass("package lib; public class NoCtor { public long v() { return 0; } }");
	}

	@Override
	protected void tearDown() throws Exception {
		try {
			super.tearDown();
		}
		finally {
			if (suppressedNoise != null) {
				suppressedNoise.finish();
			}
		}
	}

	private static boolean isKnownDistroNoise(String message, Throwable t) {
		if (mentionsNoise(message)) {
			return true;
		}
		for (Throwable cause = t; cause != null; cause = cause.getCause()) {
			if (mentionsNoise(cause.getMessage()) || mentionsNoise(cause.getClass().getName())) {
				return true;
			}
			for (StackTraceElement frame : cause.getStackTrace()) {
				if (mentionsNoise(frame.getClassName())) {
					return true;
				}
			}
		}
		return false;
	}

	private static boolean mentionsNoise(String text) {
		if (text == null) {
			return false;
		}
		return text.contains("vuejs") || text.contains("VueLsp") || text.contains("StaleIndexes")
				|| text.contains("Stubs` index");
	}

	protected static final String DOCUMENTED_ALIAS = "@com.etk2000.jia.Import(type = lib.Documented.class, as = \"DAlias\")\n";

	/** Adds {@code lib.Documented}, whose type and constructor carry the Javadoc the documentation tests assert on. */
	protected void addDocumentedClass() {
		myFixture.addClass("package lib; /** Doc for the target type. */ public class Documented {\n"
				+ "    /** Doc for the target constructor. */ public Documented(long t) {}\n"
				+ "    public long z() { return 0; }\n"
				+ "}");
	}

	/** The stub {@code android.jar} Gradle builds from the {@code androidSdkStub} source set. */
	protected static Path androidSdkStubJar() {
		return stubPath("jia.androidSdkStubJar");
	}

	/** The external annotations for {@link #androidSdkStubJar()}, like the SDK's {@code annotations.zip}. */
	protected static Path androidSdkStubAnnotations() {
		return stubPath("jia.androidSdkStubAnnotations");
	}

	private static Path stubPath(String property) {
		String path = System.getProperty(property);
		assertNotNull(property + " is unset: run the tests through Gradle", path);
		return Path.of(path);
	}

	protected List<PsiMethod> aliasConstructors(String target) {
		PsiClass host = myFixture.addClass("@com.etk2000.jia.Import(type = " + target + ".class, as = \"A\")\n"
				+ "public class CtorHost {}");
		return List.of(host.findInnerClassByName("A", false).getConstructors());
	}

	protected static List<String> annotationNames(PsiAnnotation[] annotations) {
		return Arrays.stream(annotations).map(PsiAnnotation::getQualifiedName).toList();
	}

	protected static LookupElement lookupItem(LookupElement[] items, String lookupString) {
		assertNotNull("completion was auto-inserted instead of showing a lookup", items);
		for (LookupElement item : items) {
			if (lookupString.equals(item.getLookupString())) {
				return item;
			}
		}
		throw new AssertionError("no completion item '" + lookupString + "' among " + List.of(items));
	}

	protected PsiClass addHost(String body) {
		return myFixture.addClass(
				"@com.etk2000.jia.Import(type = lib.Target.class, as = \"TAlias\")\n"
						+ "public class Host {\n" + body + "\n}\n");
	}

	/**
	 * The stock host for the highlighting tests — {@code TAlias} aliasing {@code lib.Target} — wrapped around
	 * {@code body}. It is {@code class Demo} because {@link #highlightErrors} configures the file as Demo.java.
	 */
	protected static String demoSource(String body) {
		return "@com.etk2000.jia.Import(type = lib.Target.class, as = \"TAlias\")\n"
				+ "public class Demo {\n" + body + "\n}\n";
	}

	/** The ERROR-severity descriptions the daemon reports for {@code source}, after every filter has run. */
	protected List<String> highlightErrors(String source) {
		myFixture.configureByText("Demo.java", source);
		return myFixture.doHighlighting(HighlightSeverity.ERROR).stream().map(HighlightInfo::getDescription).toList();
	}

	protected PsiField field(PsiClass host, String name) {
		PsiField f = host.findFieldByName(name, false);
		assertNotNull("missing field " + name, f);
		return f;
	}

	protected PsiType type(PsiClass owner, PsiType... arguments) {
		return JavaPsiFacade.getElementFactory(getProject()).createType(owner, arguments);
	}
}
