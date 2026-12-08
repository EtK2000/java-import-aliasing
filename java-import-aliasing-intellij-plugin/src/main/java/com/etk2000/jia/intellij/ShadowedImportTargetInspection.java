package com.etk2000.jia.intellij;

import com.intellij.codeInspection.AbstractBaseJavaLocalInspectionTool;
import com.intellij.codeInspection.LocalQuickFixOnPsiElement;
import com.intellij.codeInspection.ProblemHighlightType;
import com.intellij.codeInspection.ProblemsHolder;
import com.intellij.openapi.editor.Document;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.TextRange;
import com.intellij.psi.JavaElementVisitor;
import com.intellij.psi.JavaPsiFacade;
import com.intellij.psi.PsiAnnotation;
import com.intellij.psi.PsiClass;
import com.intellij.psi.PsiDocumentManager;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiElementVisitor;
import com.intellij.psi.PsiFile;
import com.intellij.psi.PsiJavaCodeReferenceElement;
import com.intellij.psi.PsiReferenceExpression;
import com.intellij.psi.PsiResolveHelper;
import com.intellij.psi.PsiTypeElement;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;

/**
 * The javac plugin pastes a target's text in place of each alias, where its leading name is read again. Reports an
 * {@code @Import} whose target would then mean another type: its leading name is an alias on the same class, or a
 * nearer declaration hides it where the alias is used.
 */
public final class ShadowedImportTargetInspection extends AbstractBaseJavaLocalInspectionTool {

	@Override
	public @NotNull PsiElementVisitor buildVisitor(@NotNull ProblemsHolder holder, boolean isOnTheFly) {
		return new JavaElementVisitor() {
			@Override
			public void visitAnnotation(@NotNull PsiAnnotation annotation) {
				if (ImportAnnotations.isImport(annotation)) {
					check(holder, annotation);
				}
			}
		};
	}

	private static void check(@NotNull ProblemsHolder holder, @NotNull PsiAnnotation annotation) {
		String alias = ImportAnnotations.aliasName(annotation);
		PsiTypeElement operand = ImportAnnotations.typeReference(annotation);
		PsiJavaCodeReferenceElement leading = leadingReference(operand);
		PsiClass host = ImportAnnotations.hostClass(annotation);
		String leadingName = leading == null ? null : leading.getReferenceName();
		if (alias == null || leadingName == null || host == null) {
			return;
		}
		String problem = null;
		boolean qualified = leading != operand.getInnermostComponentReferenceElement();
		if (aliasesOn(host).contains(leadingName) && (qualified || !alias.equals(leadingName))) {
			problem = "is an alias declared on this class";
		}
		else if (isCapturedAtAnyUse(host, alias, leading, leadingName)) {
			problem = "is hidden by a nearer declaration where alias '" + alias + "' is used";
		}
		if (problem != null) {
			holder.registerProblem(operand, "@Import target '" + operand.getText() + "': '" + leadingName
							+ "' " + problem + "; write the target fully qualified",
					ProblemHighlightType.GENERIC_ERROR, new FullyQualifyTargetFix(annotation));
		}
	}

	private static boolean isCapturedAtAnyUse(@NotNull PsiClass host, @NotNull String alias,
			@NotNull PsiJavaCodeReferenceElement leading, @NotNull String leadingName) {
		PsiElement meant = leading.resolve();
		PsiResolveHelper resolver = JavaPsiFacade.getInstance(host.getProject()).getResolveHelper();
		for (PsiJavaCodeReferenceElement use : ImportAnnotations.aliasUsages(host, alias)) {
			// Before a `.`, Java reads the name as a variable first.
			if (use instanceof PsiReferenceExpression && resolver.resolveReferencedVariable(leadingName, use) != null) {
				return true;
			}
			PsiClass here = resolver.resolveReferencedClass(leadingName, use);
			// Another alias is no capture: javac never sees aliases, only the text it pasted in.
			if (here != null && !(here instanceof AliasedElement) && !host.getManager().areElementsEquivalent(here, meant)) {
				return true;
			}
		}
		return false;
	}

	private static @Nullable PsiJavaCodeReferenceElement leadingReference(@Nullable PsiTypeElement operand) {
		PsiJavaCodeReferenceElement reference = operand == null ? null : operand.getInnermostComponentReferenceElement();
		while (reference != null && reference.getQualifier() instanceof PsiJavaCodeReferenceElement qualifier) {
			reference = qualifier;
		}
		return reference;
	}

	private static @NotNull Set<String> aliasesOn(@NotNull PsiClass host) {
		Set<String> names = new HashSet<>();
		for (PsiAnnotation annotation : ImportAnnotations.importsOn(host)) {
			String name = ImportAnnotations.aliasName(annotation);
			if (name != null) {
				names.add(name);
			}
		}
		return names;
	}


	private static final class FullyQualifyTargetFix extends LocalQuickFixOnPsiElement {
		FullyQualifyTargetFix(@NotNull PsiAnnotation annotation) {
			super(annotation);
		}

		@Override
		public @NotNull String getFamilyName() {
			return "Write the @Import target fully qualified";
		}

		@Override
		public @NotNull String getText() {
			return getFamilyName();
		}

		@Override
		public void invoke(@NotNull Project project, @NotNull PsiFile file, @NotNull PsiElement startElement,
				@NotNull PsiElement endElement) {
			PsiClass target = ImportAnnotations.targetClass((PsiAnnotation) startElement);
			PsiTypeElement operand = ImportAnnotations.typeReference((PsiAnnotation) startElement);
			if (target == null || target.getQualifiedName() == null || operand == null) {
				return;
			}
			// Edits the text, not the PSI: a PSI replace shortens the name back wherever its simple form resolves.
			Document document = PsiDocumentManager.getInstance(project).getDocument(file);
			if (document == null) {
				return;
			}
			TextRange range = operand.getTextRange();
			document.replaceString(range.getStartOffset(), range.getEndOffset(), target.getQualifiedName());
			PsiDocumentManager.getInstance(project).commitDocument(document);
		}
	}
}
