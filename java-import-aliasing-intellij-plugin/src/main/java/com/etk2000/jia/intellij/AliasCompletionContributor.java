package com.etk2000.jia.intellij;

import com.intellij.codeInsight.completion.CompletionContributor;
import com.intellij.codeInsight.completion.CompletionParameters;
import com.intellij.codeInsight.completion.CompletionResultSet;
import com.intellij.codeInsight.lookup.LookupElement;
import com.intellij.codeInsight.lookup.LookupElementDecorator;
import com.intellij.codeInsight.lookup.LookupElementPresentation;
import com.intellij.codeInsight.lookup.LookupElementPresentation.TextFragment;
import com.intellij.codeInsight.lookup.LookupElementRenderer;
import com.intellij.psi.PsiClass;
import com.intellij.psi.PsiMember;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.VisibleForTesting;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Shows an aliased member's type and tail text in the completion popup as the target type. */
final class AliasCompletionContributor extends CompletionContributor {

	@Override
	public void fillCompletionVariants(@NotNull CompletionParameters parameters, @NotNull CompletionResultSet result) {
		Map<PsiClass, Map<String, String>> aliasesByClass = new HashMap<>();
		result.runRemainingContributors(parameters, completionResult -> {
			LookupElement element = completionResult.getLookupElement();
			Map<String, String> aliases = aliasesFor(element, aliasesByClass);
			result.passResult(aliases.isEmpty()
					? completionResult
					: completionResult.withLookupElement(rewritingDecorator(element, aliases)));
		});
	}

	private static @NotNull Map<String, String> aliasesFor(
			@NotNull LookupElement element,
			@NotNull Map<PsiClass, Map<String, String>> cache
	) {
		if (!(element.getPsiElement() instanceof PsiMember member)) {
			return Map.of();
		}
		PsiClass declaring = member.getContainingClass();
		if (declaring == null) {
			return Map.of();
		}
		return cache.computeIfAbsent(declaring, AliasScope::inScopeAliasNames);
	}

	private static @NotNull LookupElement rewritingDecorator(
			@NotNull LookupElement element,
			@NotNull Map<String, String> aliases
	) {
		return LookupElementDecorator.withRenderer(element, new LookupElementRenderer<>() {
			@Override
			public void renderElement(LookupElementDecorator<LookupElement> decorator, LookupElementPresentation presentation) {
				decorator.getDelegate().renderElement(presentation);
				rewritePresentation(presentation, aliases);
			}
		});
	}

	@VisibleForTesting
	static void rewritePresentation(@NotNull LookupElementPresentation presentation, @NotNull Map<String, String> aliases) {
		String type = rewrite(presentation.getTypeText(), aliases);
		if (type != null) {
			boolean grayed = presentation.isTypeGrayed();
			presentation.setTypeText(type, presentation.getTypeIcon());
			presentation.setTypeGrayed(grayed);
		}
		rewriteTail(presentation, aliases);
	}

	private static void rewriteTail(@NotNull LookupElementPresentation presentation, @NotNull Map<String, String> aliases) {
		List<TextFragment> fragments = presentation.getTailFragments();
		if (fragments.isEmpty()) {
			return;
		}
		int count = fragments.size();
		String[] texts = new String[count];
		boolean[] grayed = new boolean[count];
		boolean[] italic = new boolean[count];
		boolean changed = false;
		for (int i = 0; i < count; i++) {
			TextFragment fragment = fragments.get(i);
			String rewritten = rewrite(fragment.text, aliases);
			changed |= rewritten != null;
			texts[i] = rewritten != null ? rewritten : fragment.text;
			grayed[i] = fragment.isGrayed();
			italic[i] = fragment.isItalic();
		}
		if (!changed) {
			return;
		}
		presentation.clearTail();
		for (int i = 0; i < count; i++) {
			if (italic[i]) {
				presentation.appendTailTextItalic(texts[i], grayed[i]);
			}
			else {
				presentation.appendTailText(texts[i], grayed[i]);
			}
		}
	}

	@VisibleForTesting
	static @Nullable String rewrite(@Nullable String text, @NotNull Map<String, String> aliases) {
		return AliasRewrite.rewrittenOrNull(text, aliases);
	}
}
