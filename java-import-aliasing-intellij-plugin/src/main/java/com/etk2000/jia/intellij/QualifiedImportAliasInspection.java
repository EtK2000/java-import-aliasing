package com.etk2000.jia.intellij;

import com.intellij.codeInspection.AbstractBaseJavaLocalInspectionTool;
import com.intellij.codeInspection.LocalQuickFix;
import com.intellij.codeInspection.ProblemDescriptor;
import com.intellij.codeInspection.ProblemHighlightType;
import com.intellij.codeInspection.ProblemsHolder;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.TextRange;
import com.intellij.psi.JavaElementVisitor;
import com.intellij.psi.JavaPsiFacade;
import com.intellij.psi.PsiClass;
import com.intellij.psi.PsiElementVisitor;
import com.intellij.psi.PsiJavaCodeReferenceElement;
import com.intellij.psi.PsiReferenceExpression;

import org.jetbrains.annotations.NotNull;

/**
 * The IDE models an alias as a nested class, so {@code Host.Alias} resolves here; javac only ever rewrites the bare
 * name, and never sees another file's aliases at all.
 */
public final class QualifiedImportAliasInspection extends AbstractBaseJavaLocalInspectionTool {

	@Override
	public @NotNull PsiElementVisitor buildVisitor(@NotNull ProblemsHolder holder, boolean isOnTheFly) {
		return new JavaElementVisitor() {
			@Override
			public void visitReferenceElement(@NotNull PsiJavaCodeReferenceElement reference) {
				check(holder, reference);
			}

			@Override
			public void visitReferenceExpression(@NotNull PsiReferenceExpression expression) {
				check(holder, expression);
			}
		};
	}

	private static void check(@NotNull ProblemsHolder holder, @NotNull PsiJavaCodeReferenceElement reference) {
		if (reference.getQualifier() == null || !(reference.resolve() instanceof PsiClass alias)
				|| !(alias instanceof AliasedElement) || alias.getName() == null) {
			return;
		}
		PsiClass bare = JavaPsiFacade.getInstance(reference.getProject()).getResolveHelper()
				.resolveReferencedClass(alias.getName(), reference);
		String message = "Alias '" + alias.getName() + "' can only be referenced by its simple name";
		TextRange whole = TextRange.from(0, reference.getTextLength());
		LocalQuickFix[] fixes = reference.getManager().areElementsEquivalent(bare, alias)
				? new LocalQuickFix[]{new UseSimpleNameFix()}
				: LocalQuickFix.EMPTY_ARRAY;
		holder.registerProblem(reference, message, ProblemHighlightType.GENERIC_ERROR, whole, fixes);
	}

	private static final class UseSimpleNameFix implements LocalQuickFix {
		@Override
		public @NotNull String getFamilyName() {
			return "Use the alias's simple name";
		}

		@Override
		public void applyFix(@NotNull Project project, @NotNull ProblemDescriptor descriptor) {
			if (descriptor.getPsiElement() instanceof PsiJavaCodeReferenceElement reference
					&& reference.getQualifier() != null) {
				reference.getQualifier().delete();
			}
		}
	}
}
