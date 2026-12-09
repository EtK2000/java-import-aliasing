package com.etk2000.jia.intellij;

import com.intellij.codeInsight.TargetElementUtil;
import com.intellij.lang.documentation.AbstractDocumentationProvider;
import com.intellij.lang.java.JavaDocumentationProvider;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.editor.colors.EditorColorsManager;
import com.intellij.openapi.project.DumbService;
import com.intellij.psi.PsiClass;
import com.intellij.ui.ColorUtil;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.psi.PsiManager;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Shows an alias's Quick Documentation and rendered signature as its target type. */
final class AliasDocumentationProvider extends AbstractDocumentationProvider {
	private final JavaDocumentationProvider delegate = new JavaDocumentationProvider();

	private static final Pattern DEFINITION_BLOCK = Pattern.compile("<div class='definition'>.*?</div>", Pattern.DOTALL);

	@Override
	public @Nullable String getQuickNavigateInfo(PsiElement element, PsiElement originalElement) {
		PsiElement target = aliasTarget(element);
		if (target != null) {
			return delegate.getQuickNavigateInfo(target, originalElement);
		}
		return rewriteQuickNavigate(delegate.getQuickNavigateInfo(element, originalElement), element);
	}

	@Override
	public @Nullable String generateDoc(PsiElement element, PsiElement originalElement) {
		PsiElement target = aliasTarget(element);
		if (target != null) {
			return delegate.generateDoc(target, originalElement);
		}
		return rewriteDefinition(delegate.generateDoc(element, originalElement), element);
	}

	@Override
	public @Nullable String generateHoverDoc(PsiElement element, PsiElement originalElement) {
		PsiElement target = aliasTarget(element);
		if (target != null) {
			return delegate.generateHoverDoc(target, originalElement);
		}
		return rewriteDefinition(delegate.generateHoverDoc(element, originalElement), element);
	}

	/**
	 * Swaps an alias under the caret for its target before any documentation target is built, so a provider that
	 * claims the target's elements, like Android Studio's for SDK classes, documents the target rather than the alias.
	 */
	@Override
	public @Nullable PsiElement getCustomDocumentationElement(
			@NotNull Editor editor,
			@NotNull PsiFile file,
			@Nullable PsiElement contextElement,
			int targetOffset
	) {
		if (DumbService.isDumb(file.getProject())) {
			return null;
		}
		TargetElementUtil util = TargetElementUtil.getInstance();
		// An open completion popup's selected item goes through getDocumentationElementForLookupItem instead.
		int flags = util.getAllAccepted() & ~TargetElementUtil.LOOKUP_ITEM_ACCEPTED;
		return aliasTarget(util.findTargetElement(editor, flags, targetOffset));
	}

	@Override
	public @Nullable PsiElement getDocumentationElementForLookupItem(PsiManager psiManager, Object object, PsiElement element) {
		return aliasTarget(object instanceof PsiElement lookedUp ? lookedUp : null);
	}

	private static @Nullable PsiElement aliasTarget(@Nullable PsiElement element) {
		return element instanceof AliasedElement aliased ? aliased.getAliasTarget() : null;
	}

	private static @Nullable String rewriteQuickNavigate(@Nullable String info, PsiElement element) {
		return AliasRewrite.rewrittenOrNull(info, AliasScope.inScopeAliasNames(element));
	}

	private static @Nullable String rewriteDefinition(@Nullable String doc, PsiElement element) {
		if (doc == null) {
			return null;
		}
		Map<String, PsiClass> aliases = AliasScope.inScopeAliases(element);
		if (aliases.isEmpty()) {
			return null;
		}
		Matcher definition = DEFINITION_BLOCK.matcher(doc);
		if (!definition.find()) {
			return null;
		}
		String original = definition.group();
		String rewritten = original;
		String foreground = ColorUtil.toHtmlColor(EditorColorsManager.getInstance().getGlobalScheme().getDefaultForeground());
		Map<String, String> labels = new HashMap<>();
		for (Map.Entry<String, PsiClass> alias : aliases.entrySet()) {
			rewritten = linkifyAlias(rewritten, alias.getKey(), alias.getValue(), foreground);
			if (alias.getValue().getQualifiedName() != null && alias.getValue().getName() != null) {
				labels.put(alias.getKey(), alias.getValue().getName());
			}
		}
		// Whatever mention is left is plain text; one pass, so a target named like another alias isn't rewritten twice.
		rewritten = AliasRewrite.of(rewritten, labels).text();
		return rewritten.equals(original)
				? null
				: doc.substring(0, definition.start()) + rewritten + doc.substring(definition.end());
	}

	private static String linkifyAlias(String definition, String name, PsiClass target, String foreground) {
		String fqn = target.getQualifiedName();
		String label = target.getName();
		if (fqn == null || label == null) {
			return definition;
		}
		String link = "<a href=\"psi_element://" + fqn + "\"><code><span style=\"color:" + foreground + ";\">"
				+ label + "</span></code></a>";
		String linked = definition.replaceAll(
				"<a href=\"psi_element://" + Pattern.quote(name) + "\">.*?</a>", Matcher.quoteReplacement(link));
		return linked.replaceAll(
				"<span style=\"[^\"]*\">" + Pattern.quote(name) + "</span>", Matcher.quoteReplacement(link));
	}
}
