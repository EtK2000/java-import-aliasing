package com.etk2000.jia.intellij;

import com.intellij.codeInsight.hint.ShowParameterInfoHandler;
import com.intellij.codeInsight.hint.api.impls.MethodParameterInfoHandler;
import com.intellij.lang.java.JavaLanguage;
import com.intellij.lang.parameterInfo.ParameterInfoHandler;
import com.intellij.lang.parameterInfo.ParameterInfoUIContext.ParameterHtmlPresentation;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiExpressionList;
import com.intellij.testFramework.utils.parameterInfo.MockCreateParameterInfoContext;
import com.intellij.testFramework.utils.parameterInfo.MockParameterInfoUIContext;

import java.util.List;
import java.util.Map;

public class AliasParameterInfoTest extends AliasIdeTestBase {

	private void addDateAliasHost() {
		myFixture.addClass("package lib; public class Date { public Date() {} public long tick() { return 0; } }");
		myFixture.addClass(
				"@com.etk2000.jia.Import(type = lib.Date.class, as = \"JDate\")\n"
						+ "public class PHost {\n"
						+ "    PHost make(JDate when, int n) { return this; }\n"
						+ "    void plain(int a, String b) {}\n"
						+ "}\n");
	}

	private MockParameterInfoUIContext<PsiElement> renderFirstCandidate(
			ParameterInfoHandler<PsiExpressionList, Object> handler, int activeParam) {
		MockCreateParameterInfoContext create =
				new MockCreateParameterInfoContext(myFixture.getEditor(), myFixture.getFile());
		PsiExpressionList list = handler.findElementForParameterInfo(create);
		assertNotNull("no argument list at the caret", list);
		Object[] items = create.getItemsToShow();
		assertNotNull("the handler set no candidates", items);
		assertTrue("expected at least one candidate", items.length >= 1);
		MockParameterInfoUIContext<PsiElement> ui = new MockParameterInfoUIContext<>(list);
		ui.setUIComponentEnabled(true);
		ui.setCurrentParameterIndex(activeParam);
		handler.updateUI(items[0], ui);
		return ui;
	}

	public void testSignatureHtmlPresentationRewritesThroughRaw() {
		MockParameterInfoUIContext<PsiElement> downstream = new MockParameterInfoUIContext<>(null);
		new RewritingUIContext(downstream, Map.of("JDate", "Date")).setupSignatureHtmlPresentation(List.of(
				new ParameterHtmlPresentation("JDate a", null, false),
				new ParameterHtmlPresentation("int b", null, false)), 0, ", ", false);
		assertTrue("the signature reaches the delegate as raw HTML: " + downstream.getText(), downstream.isTextRaw());
		assertTrue("the current parameter is bold and reads as the target: " + downstream.getText(),
				downstream.getText().contains("<b>Date a</b>"));
		assertFalse("the alias doesn't leak: " + downstream.getText(), downstream.getText().contains("JDate"));
	}

	private void configureMakeCall() {
		addDateAliasHost();
		myFixture.configureByText("Use.java", "class Use { void t(PHost h) { h.make(<caret>); } }");
	}

	private static String highlighted(MockParameterInfoUIContext<PsiElement> ui) {
		return ui.getText().substring(ui.getHighlightStart(), ui.getHighlightEnd());
	}

	public void testParameterInfoRewritesAliasParamToTarget() {
		configureMakeCall();
		String signature = renderFirstCandidate(new AliasParameterInfoHandler(), 0).getText();
		assertFalse("signature must not leak the alias: " + signature, signature.contains("JDate"));
		assertTrue("signature reads as the target: " + signature, signature.contains("Date when"));
	}

	public void testParameterInfoHighlightBracketsActiveParam() {
		configureMakeCall();
		assertEquals("Date when", highlighted(renderFirstCandidate(new AliasParameterInfoHandler(), 0)));
		assertEquals("int n", highlighted(renderFirstCandidate(new AliasParameterInfoHandler(), 1)));
	}

	public void testParameterInfoLeavesAliasFreeMethodIdenticalToPlatform() {
		addDateAliasHost();
		myFixture.configureByText("Use.java", "class Use { void t(PHost h) { h.plain(<caret>); } }");
		String ours = renderFirstCandidate(new AliasParameterInfoHandler(), 0).getText();
		String platform = renderFirstCandidate(new MethodParameterInfoHandler(), 0).getText();
		assertEquals("an alias-free signature must render exactly as the platform does", platform, ours);
		assertTrue("sanity: the platform rendered the parameters: " + ours,
				ours.contains("int a") && ours.contains("String b"));
	}

	public void testParameterInfoHandlerIsRegisteredBeforePlatform() {
		addDateAliasHost();
		ParameterInfoHandler<?, ?>[] handlers =
				ShowParameterInfoHandler.getHandlers(getProject(), JavaLanguage.INSTANCE);
		int alias = -1;
		int platform = -1;
		for (int i = 0; i < handlers.length; i++) {
			if (handlers[i] instanceof AliasParameterInfoHandler) {
				alias = i;
			}
			else if (handlers[i] instanceof MethodParameterInfoHandler) {
				platform = i;
			}
		}
		StringBuilder order = new StringBuilder();
		for (ParameterInfoHandler<?, ?> h : handlers) {
			order.append("\n  ").append(h.getClass().getName());
		}
		assertTrue("our handler must be registered for JAVA" + order, alias >= 0);
		assertTrue("the platform Java handler must be present (else this test proves nothing)" + order, platform >= 0);
		assertTrue("our handler must precede the platform Java handler so it wins: alias=" + alias
				+ " platform=" + platform + order, alias < platform);
	}

	public void testParameterInfoRewritesSingleOverloadRawPath() {
		configureMakeCall();
		AliasParameterInfoHandler handler = new AliasParameterInfoHandler();
		MockCreateParameterInfoContext create =
				new MockCreateParameterInfoContext(myFixture.getEditor(), myFixture.getFile());
		PsiExpressionList list = handler.findElementForParameterInfo(create);
		assertNotNull(list);
		MockParameterInfoUIContext<PsiElement> ui = new MockParameterInfoUIContext<>(list) {
			@Override
			public boolean isSingleParameterInfo() {
				return true;
			}
		};
		ui.setUIComponentEnabled(true);
		ui.setCurrentParameterIndex(0);
		handler.updateUI(create.getItemsToShow()[0], ui);
		assertTrue("a single overload must render through the raw-HTML sink", ui.isTextRaw());
		assertFalse("raw signature must not leak the alias: " + ui.getText(), ui.getText().contains("JDate"));
		assertTrue("raw signature reads as the target: " + ui.getText(), ui.getText().contains("Date"));
	}

	public void testParameterInfoBindsOurHandlerToTheController() {
		configureMakeCall();
		AliasParameterInfoHandler handler = new AliasParameterInfoHandler();
		ParameterInfoHandler<?, ?>[] bound = new ParameterInfoHandler<?, ?>[1];
		MockCreateParameterInfoContext create =
				new MockCreateParameterInfoContext(myFixture.getEditor(), myFixture.getFile()) {
					@Override
					public void showHint(PsiElement element, int offset, ParameterInfoHandler h) {
						bound[0] = h;
					}
				};
		PsiExpressionList list = handler.findElementForParameterInfo(create);
		assertNotNull(list);
		handler.showParameterInfo(list, create);
		assertTrue("the controller must bind our handler, not the platform's, or updateUI never rewrites: " + bound[0],
				bound[0] instanceof AliasParameterInfoHandler);
	}

	public void testParameterInfoRewritesInferredGenericFromCallSite() {
		myFixture.addClass("package lib; public class Date { public Date() {} }");
		myFixture.configureByText("PHost.java",
				"import java.util.List;\n"
						+ "@com.etk2000.jia.Import(type = lib.Date.class, as = \"JDate\")\n"
						+ "public class PHost {\n"
						+ "  void g() { List.of(new JDate()<caret>); }\n"
						+ "}\n");
		AliasParameterInfoHandler handler = new AliasParameterInfoHandler();
		MockCreateParameterInfoContext create =
				new MockCreateParameterInfoContext(myFixture.getEditor(), myFixture.getFile());
		PsiExpressionList list = handler.findElementForParameterInfo(create);
		assertNotNull(list);
		boolean sawRewrittenInference = false;
		for (Object item : create.getItemsToShow()) {
			MockParameterInfoUIContext<PsiElement> ui = new MockParameterInfoUIContext<>(list);
			ui.setUIComponentEnabled(true);
			handler.updateUI(item, ui);
			assertFalse("no candidate may leak the alias: " + ui.getText(), ui.getText().contains("JDate"));
			sawRewrittenInference |= ui.getText().contains("Date e1");
		}
		assertTrue("expected an inferred JDate→Date candidate (e.g. \"Date e1\")", sawRewrittenInference);
	}

	public void testParameterInfoDoesNotClaimNonCallSite() {
		addDateAliasHost();
		myFixture.configureByText("Use.java", "class Use { int x = <caret>0; }");
		MockCreateParameterInfoContext create =
				new MockCreateParameterInfoContext(myFixture.getEditor(), myFixture.getFile());
		assertNull("must not hijack a caret that is not inside a call",
				new AliasParameterInfoHandler().findElementForParameterInfo(create));
	}
}
