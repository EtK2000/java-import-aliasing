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
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiMember;
import com.intellij.psi.PsiMethod;
import com.intellij.psi.util.PsiFormatUtil;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.VisibleForTesting;

import java.awt.Color;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

/**
 * Shows an aliased member's type and tail text in the completion popup as the target type, and an alias's own item
 * in its target's package rather than the default package its synthetic class reports.
 */
final class AliasCompletionContributor extends CompletionContributor {

	@Override
	public void fillCompletionVariants(@NotNull CompletionParameters parameters, @NotNull CompletionResultSet result) {
		Map<PsiClass, Map<String, String>> aliasesByClass = new HashMap<>();
		result.runRemainingContributors(parameters, completionResult -> {
			LookupElement element = completionResult.getLookupElement();
			Map<String, String> aliases = aliasesFor(element, aliasesByClass);
			UnaryOperator<String> relocation = relocation(element.getPsiElement());
			result.passResult(aliases.isEmpty() && relocation == null
					? completionResult
					: completionResult.withLookupElement(rewritingDecorator(element, aliases, relocation)));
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

	/**
	 * Swaps an alias item's package label, which ends a tail fragment as {@code " label"} or {@code "(label)"},
	 * for its target's; null when the item isn't an alias with a target.
	 */
	private static @Nullable UnaryOperator<String> relocation(@Nullable PsiElement item) {
		// With constructors shown in completion, an alias's item is one of its constructors.
		PsiClass alias = item instanceof PsiMethod constructor && item instanceof AliasedElement
				? constructor.getContainingClass()
				: item instanceof PsiClass aliasClass ? aliasClass : null;
		PsiClass target = AliasedElement.targetClass(alias);
		if (alias == null || target == null) {
			return null;
		}
		String from = PsiFormatUtil.getPackageDisplayName(alias);
		String to = PsiFormatUtil.getPackageDisplayName(target);
		return text -> {
			int at = text.lastIndexOf(from);
			String after = at < 0 ? null : text.substring(at + from.length());
			return after != null && (after.isEmpty() || after.equals(")")) ? text.substring(0, at) + to + after : null;
		};
	}

	private static @NotNull LookupElement rewritingDecorator(
			@NotNull LookupElement element,
			@NotNull Map<String, String> aliases,
			@Nullable UnaryOperator<String> relocation
	) {
		return LookupElementDecorator.withRenderer(element, new LookupElementRenderer<>() {
			@Override
			public void renderElement(LookupElementDecorator<LookupElement> decorator, LookupElementPresentation presentation) {
				decorator.getDelegate().renderElement(presentation);
				rewritePresentation(presentation, aliases);
				if (relocation != null) {
					replaceTail(presentation, relocation);
				}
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
		replaceTail(presentation, text -> rewrite(text, aliases));
	}

	/** Applies {@code rewrite} to each tail fragment, keeping its styling; a null result leaves the fragment as is. */
	private static void replaceTail(
			@NotNull LookupElementPresentation presentation,
			@NotNull UnaryOperator<@Nullable String> rewrite
	) {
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
			String rewritten = rewrite.apply(fragment.text);
			changed |= rewritten != null;
			texts[i] = rewritten != null ? rewritten : fragment.text;
			grayed[i] = fragment.isGrayed();
			italic[i] = fragment.isItalic();
		}
		if (!changed) {
			return;
		}
		// Only setTailText(String, Color) colors a tail, and it makes that tail a single fragment.
		Color color = fragments.get(0).getForegroundColor();
		if (count == 1 && color != null) {
			presentation.setTailText(texts[0], color);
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
