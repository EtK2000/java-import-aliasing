package com.etk2000.jia.intellij;

import com.intellij.codeInsight.daemon.impl.HighlightInfo;
import com.intellij.codeInspection.LocalInspectionEP;
import com.intellij.psi.PsiFile;

import java.util.List;

public class ProtectedAliasConstructorInspectionTest extends ImportAliasInspectionTestBase {

	private static final String PROTECTED =
			"The constructor of 'lib.Prot' is protected, so 'new' can't reach it from another package";

	@Override
	protected void setUp() throws Exception {
		super.setUp();
		myFixture.addClass("package lib; public class Prot { protected Prot() {} }");
	}

	public void testPlainNewFromOtherPackageIsFlagged() {
		List<HighlightInfo> infos = highlight(host("Object m() { return new P(); }"), new ProtectedAliasConstructorInspection());
		assertProblem(infos, PROTECTED, "P");
	}

	public void testAnonymousSubclassIsNotFlagged() {
		List<HighlightInfo> infos = highlight(host("Object m() { return new P() {}; }"), new ProtectedAliasConstructorInspection());
		assertFalse(hasAnywhere(infos, PROTECTED));
	}

	public void testSuperCallIsNotFlagged() {
		List<HighlightInfo> infos = highlight(host("static class S extends P { S() { super(); } }"),
				new ProtectedAliasConstructorInspection());
		assertFalse(hasAnywhere(infos, PROTECTED));
	}

	public void testPublicConstructorIsNotFlagged() {
		List<HighlightInfo> infos = highlight("@com.etk2000.jia.Import(type = lib.Target.class, as = \"T\")\n"
				+ "class H { Object m() { return new T(); } }\n", new ProtectedAliasConstructorInspection());
		assertFalse(hasAnywhere(infos, "is protected"));
	}

	public void testPlainNewFromSamePackageIsNotFlagged() {
		PsiFile file = myFixture.addFileToProject("lib/H.java", "package lib;\n" + host("Object m() { return new P(); }"));
		myFixture.configureFromExistingVirtualFile(file.getVirtualFile());
		myFixture.enableInspections(new ProtectedAliasConstructorInspection());
		assertFalse(hasAnywhere(myFixture.doHighlighting(), PROTECTED));
	}

	public void testRegisteredAtErrorByDefault() {
		LocalInspectionEP ep = registration("com.etk2000.jia.intellij.ProtectedAliasConstructorInspection");
		assertNotNull("not registered in plugin.xml", ep);
		assertTrue("must be on by default", ep.enabledByDefault);
		assertEquals("ERROR", ep.level);
	}

	private static String host(String body) {
		return "@com.etk2000.jia.Import(type = lib.Prot.class, as = \"P\")\nclass H { " + body + " }\n";
	}
}
