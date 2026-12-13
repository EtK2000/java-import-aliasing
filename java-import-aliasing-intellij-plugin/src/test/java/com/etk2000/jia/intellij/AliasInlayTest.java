package com.etk2000.jia.intellij;

import com.intellij.codeInsight.hints.JavaImplicitTypeDeclarativeInlayHintsProvider;
import com.intellij.codeInsight.hints.JavaLambdaParameterTypeHintsProvider;
import com.intellij.codeInsight.hints.declarative.CollapseState;
import com.intellij.codeInsight.hints.declarative.CollapsiblePresentationTreeBuilder;
import com.intellij.codeInsight.hints.declarative.DeclarativeInlayHintsSettings;
import com.intellij.codeInsight.hints.declarative.HintFormat;
import com.intellij.codeInsight.hints.declarative.InlayActionData;
import com.intellij.codeInsight.hints.declarative.InlayHintsCollector;
import com.intellij.codeInsight.hints.declarative.InlayHintsProvider;
import com.intellij.codeInsight.hints.declarative.InlayPayload;
import com.intellij.codeInsight.hints.declarative.InlayPosition;
import com.intellij.codeInsight.hints.declarative.InlayTreeSink;
import com.intellij.codeInsight.hints.declarative.PresentationTreeBuilder;
import com.intellij.codeInsight.hints.declarative.SharedBypassCollector;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiRecursiveElementWalkingVisitor;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import kotlin.Unit;
import kotlin.jvm.functions.Function0;
import kotlin.jvm.functions.Function1;

public class AliasInlayTest extends AliasIdeTestBase {

	private void configureInlayDemo() {
		myFixture.addClass("package lib; public class Date { public Date() {} }");
		myFixture.configureByText("Demo.java",
				"@com.etk2000.jia.Import(type = lib.Date.class, as = \"JDate\")\n"
						+ "class Demo {\n"
						+ "    JDate make() { return null; }\n"
						+ "    java.util.List<JDate> many() { return null; }\n"
						+ "    String plain() { return null; }\n"
						+ "    void t() { var d = make(); var xs = many(); var s = plain(); }\n"
						+ "}\n");
	}

	private List<List<String>> renderInlays(InlayHintsProvider provider) {
		InlayHintsCollector collector = provider.createCollector(myFixture.getFile(), myFixture.getEditor());
		assertTrue("expected a SharedBypassCollector, got " + collector, collector instanceof SharedBypassCollector);
		SharedBypassCollector shared = (SharedBypassCollector) collector;
		CapturingInlaySink sink = new CapturingInlaySink();
		myFixture.getFile().accept(new PsiRecursiveElementWalkingVisitor() {
			@Override
			public void visitElement(PsiElement element) {
				shared.collectFromElement(element, sink);
				super.visitElement(element);
			}
		});
		return sink.presentations;
	}

	public void testInlayHintPlatformBaselineShowsAlias() {
		configureInlayDemo();
		List<List<String>> platform = renderInlays(new JavaImplicitTypeDeclarativeInlayHintsProvider());
		assertFalse("the fixture must trigger at least one implicit-type hint", platform.isEmpty());
		assertTrue("baseline must render the alias as a discrete token, else a rewrite proves nothing: " + platform,
				platform.stream().anyMatch(frags -> frags.contains("JDate")));
	}

	public void testInlayHintRewritesAliasesButOtherwiseMatchesPlatform() {
		configureInlayDemo();
		List<List<String>> platform = renderInlays(new JavaImplicitTypeDeclarativeInlayHintsProvider());
		List<List<String>> ours = renderInlays(new AliasImplicitTypeInlayProvider());
		List<List<String>> expected = platform.stream()
				.map(frags -> frags.stream().map(f -> f.replaceAll("\\bJDate\\b", "Date")).collect(Collectors.toList()))
				.collect(Collectors.toList());
		assertEquals("our provider must render exactly the platform's hints with the alias rewritten to its target",
				expected, ours);
		assertTrue("no rendered fragment may leak the alias: " + ours,
				ours.stream().flatMap(List::stream).noneMatch(f -> f.contains("JDate")));
		assertTrue("the inferred generic (List<JDate>) must be present with its alias arg as a discrete token: " + platform,
				platform.stream().anyMatch(frags -> frags.contains("List") && frags.contains("JDate")));
	}

	public void testInlayHintLeavesAliasFreeFileIdenticalToPlatform() {
		myFixture.configureByText("Plain.java",
				"class Plain {\n"
						+ "    String make() { return null; }\n"
						+ "    void t() { var s = make(); }\n"
						+ "}\n");
		List<List<String>> platform = renderInlays(new JavaImplicitTypeDeclarativeInlayHintsProvider());
		List<List<String>> ours = renderInlays(new AliasImplicitTypeInlayProvider());
		assertFalse("sanity: the plain var still gets a hint", platform.isEmpty());
		assertEquals("with no alias in scope, our provider must be a pure pass-through", platform, ours);
	}

	public void testInlayHintRewritesLambdaParameterAlias() {
		myFixture.addClass("package lib; public class Date { public Date() {} }");
		myFixture.configureByText("Demo.java",
				"@com.etk2000.jia.Import(type = lib.Date.class, as = \"JDate\")\n"
						+ "class Demo {\n"
						+ "    void t(java.util.List<JDate> xs) { xs.forEach(d -> {}); }\n"
						+ "}\n");
		List<List<String>> platform = renderInlays(new JavaLambdaParameterTypeHintsProvider());
		List<List<String>> ours = renderInlays(new AliasLambdaParameterInlayProvider());
		assertTrue("baseline lambda hint must show the alias, else a rewrite proves nothing: " + platform,
				platform.stream().anyMatch(frags -> frags.contains("JDate")));
		List<List<String>> expected = platform.stream()
				.map(frags -> frags.stream().map(f -> f.replaceAll("\\bJDate\\b", "Date")).collect(Collectors.toList()))
				.collect(Collectors.toList());
		assertEquals("the lambda parameter must read as the target", expected, ours);
		assertTrue("no lambda hint fragment may leak the alias: " + ours,
				ours.stream().flatMap(List::stream).noneMatch(f -> f.contains("JDate")));
	}

	public void testInlayHintMethodChainsProviderInstantiatesAndWraps() {
		configureInlayDemo();
		InlayHintsCollector collector =
				new AliasMethodChainsInlayProvider().createCollector(myFixture.getFile(), myFixture.getEditor());
		assertTrue("method-chains wrapper must produce a rewriting collector, got " + collector,
				collector instanceof SharedBypassCollector);
	}

	private static final class CapturingInlaySink implements InlayTreeSink {
		final List<List<String>> presentations = new ArrayList<>();

		@Override
		public void addPresentation(InlayPosition position, List<InlayPayload> payloads, String tooltip,
				HintFormat hintFormat, Function1<? super PresentationTreeBuilder, Unit> builder) {
			List<String> fragments = new ArrayList<>();
			builder.invoke(new CapturingTreeBuilder(fragments));
			presentations.add(fragments);
		}

		@Override
		public void whenOptionEnabled(String optionId, Function0<Unit> block) {
			block.invoke();
		}
	}

	private static final class CapturingTreeBuilder implements CollapsiblePresentationTreeBuilder {
		private final List<String> fragments;

		CapturingTreeBuilder(List<String> fragments) {
			this.fragments = fragments;
		}

		@Override
		public void text(String s, InlayActionData actionData) {
			fragments.add(s);
		}

		@Override
		public void list(Function1<? super PresentationTreeBuilder, Unit> builder) {
			builder.invoke(this);
		}

		@Override
		public void collapsibleList(CollapseState state,
				Function1<? super CollapsiblePresentationTreeBuilder, Unit> expanded,
				Function1<? super CollapsiblePresentationTreeBuilder, Unit> collapsed) {
			expanded.invoke(this);
		}

		@Override
		public void clickHandlerScope(InlayActionData actionData,
				Function1<? super PresentationTreeBuilder, Unit> builder) {
			builder.invoke(this);
		}

		@Override
		public void toggleButton(Function1<? super PresentationTreeBuilder, Unit> builder) {
		}
	}

	public void testDisablingDuplicatesTurnsOffOnlyTheBuiltinProvider() {
		// An open Java editor, so the hints-recompute path runs (it has no observable result to assert on).
		myFixture.configureByText("Open.java", "class Open {}");
		DeclarativeInlayHintsSettings settings = DeclarativeInlayHintsSettings.Companion.getInstance();
		AliasInlayDuplicationNotifier.Surface types = AliasInlayDuplicationNotifier.SURFACES.get(0);
		Boolean builtinBefore = settings.isProviderEnabled(types.builtinProviderId());
		Boolean aliasBefore = settings.isProviderEnabled(types.aliasProviderId());
		settings.setProviderEnabled(types.builtinProviderId(), true);
		try {
			AliasInlayDuplicationNotifier.disableBuiltins(settings, List.of(types));
			assertEquals(Boolean.FALSE, settings.isProviderEnabled(types.builtinProviderId()));
			assertEquals("the alias-aware provider is left alone", aliasBefore,
					settings.isProviderEnabled(types.aliasProviderId()));
		}
		finally {
			// The settings can't be unset, so an unset provider goes back to its default value.
			settings.setProviderEnabled(types.builtinProviderId(),
					builtinBefore != null ? builtinBefore : types.builtinEnabledByDefault());
		}
	}
}
