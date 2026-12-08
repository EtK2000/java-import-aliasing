package com.etk2000.jia.intellij;

import com.intellij.codeInsight.hints.declarative.CollapsiblePresentationTreeBuilder;
import com.intellij.codeInsight.hints.declarative.CollapseState;
import com.intellij.codeInsight.hints.declarative.HintFormat;
import com.intellij.codeInsight.hints.declarative.InlayActionData;
import com.intellij.codeInsight.hints.declarative.InlayHintsCollector;
import com.intellij.codeInsight.hints.declarative.InlayHintsProvider;
import com.intellij.codeInsight.hints.declarative.InlayPayload;
import com.intellij.codeInsight.hints.declarative.InlayPosition;
import com.intellij.codeInsight.hints.declarative.InlayTreeSink;
import com.intellij.codeInsight.hints.declarative.PresentationTreeBuilder;
import com.intellij.codeInsight.hints.declarative.SharedBypassCollector;
import com.intellij.openapi.editor.Editor;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;

import kotlin.Unit;
import kotlin.jvm.functions.Function0;
import kotlin.jvm.functions.Function1;

abstract class AliasInlayProviderBase implements InlayHintsProvider {

	protected abstract @NotNull InlayHintsProvider platformDelegate();

	@Override
	public @Nullable InlayHintsCollector createCollector(@NotNull PsiFile file, @NotNull Editor editor) {
		AliasInlayDuplicationNotifier.checkAndNotify(file.getProject());
		InlayHintsCollector inner = platformDelegate().createCollector(file, editor);
		return inner instanceof SharedBypassCollector shared ? new RewritingCollector(shared) : inner;
	}

	private static String rewrite(String text, Map<String, String> aliases) {
		return text == null ? null : AliasRewrite.of(text, aliases).text();
	}

	private static Function1<PresentationTreeBuilder, Unit> wrapPlain(
			Function1<? super PresentationTreeBuilder, Unit> original, Map<String, String> aliases) {
		return builder -> {
			original.invoke(new RewritingTreeBuilder(builder, aliases));
			return Unit.INSTANCE;
		};
	}

	private static Function1<CollapsiblePresentationTreeBuilder, Unit> wrapCollapsible(
			Function1<? super CollapsiblePresentationTreeBuilder, Unit> original, Map<String, String> aliases) {
		return builder -> {
			original.invoke(new RewritingCollapsibleTreeBuilder(builder, aliases));
			return Unit.INSTANCE;
		};
	}

	private static final class RewritingCollector implements SharedBypassCollector {
		private final SharedBypassCollector delegate;

		RewritingCollector(SharedBypassCollector delegate) {
			this.delegate = delegate;
		}

		@Override
		public void collectFromElement(@NotNull PsiElement element, @NotNull InlayTreeSink sink) {
			delegate.collectFromElement(element, new RewritingSink(sink, element));
		}

		@Override
		public void collectFromElementForActions(@NotNull PsiElement element, @NotNull InlayTreeSink sink) {
			delegate.collectFromElementForActions(element, new RewritingSink(sink, element));
		}
	}

	private static final class RewritingSink implements InlayTreeSink {
		private final InlayTreeSink delegate;
		private final PsiElement element;
		private Map<String, String> aliases;

		RewritingSink(InlayTreeSink delegate, PsiElement element) {
			this.delegate = delegate;
			this.element = element;
		}

		private Map<String, String> aliases() {
			if (aliases == null) {
				aliases = AliasScope.inScopeAliasNames(element);
			}
			return aliases;
		}

		@Override
		public void addPresentation(@NotNull InlayPosition position, @Nullable List<InlayPayload> payloads,
				@Nullable String tooltip, @NotNull HintFormat hintFormat,
				@NotNull Function1<? super PresentationTreeBuilder, Unit> builder) {
			delegate.addPresentation(position, payloads, tooltip, hintFormat, wrap(builder));
		}

		@Override
		public void whenOptionEnabled(@NotNull String optionId, @NotNull Function0<Unit> block) {
			delegate.whenOptionEnabled(optionId, block);
		}

		private Function1<? super PresentationTreeBuilder, Unit> wrap(
				Function1<? super PresentationTreeBuilder, Unit> builder) {
			Map<String, String> inScope = aliases();
			return inScope.isEmpty() ? builder : wrapPlain(builder, inScope);
		}
	}

	private static class RewritingTreeBuilder implements PresentationTreeBuilder {
		private final PresentationTreeBuilder delegate;
		protected final Map<String, String> aliases;

		RewritingTreeBuilder(PresentationTreeBuilder delegate, Map<String, String> aliases) {
			this.delegate = delegate;
			this.aliases = aliases;
		}

		@Override
		public void text(@NotNull String text, @Nullable InlayActionData actionData) {
			delegate.text(rewrite(text, aliases), actionData);
		}

		@Override
		public void list(@NotNull Function1<? super PresentationTreeBuilder, Unit> builder) {
			delegate.list(wrapPlain(builder, aliases));
		}

		@Override
		public void collapsibleList(@NotNull CollapseState state,
				@NotNull Function1<? super CollapsiblePresentationTreeBuilder, Unit> expanded,
				@NotNull Function1<? super CollapsiblePresentationTreeBuilder, Unit> collapsed) {
			delegate.collapsibleList(state, wrapCollapsible(expanded, aliases), wrapCollapsible(collapsed, aliases));
		}

		@Override
		public void clickHandlerScope(@NotNull InlayActionData actionData,
				@NotNull Function1<? super PresentationTreeBuilder, Unit> builder) {
			delegate.clickHandlerScope(actionData, wrapPlain(builder, aliases));
		}
	}

	private static final class RewritingCollapsibleTreeBuilder extends RewritingTreeBuilder
			implements CollapsiblePresentationTreeBuilder {
		private final CollapsiblePresentationTreeBuilder delegate;

		RewritingCollapsibleTreeBuilder(CollapsiblePresentationTreeBuilder delegate, Map<String, String> aliases) {
			super(delegate, aliases);
			this.delegate = delegate;
		}

		@Override
		public void toggleButton(@NotNull Function1<? super PresentationTreeBuilder, Unit> builder) {
			delegate.toggleButton(wrapPlain(builder, aliases));
		}
	}
}
