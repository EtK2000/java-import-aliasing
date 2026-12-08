package com.etk2000.jia.intellij;

import com.intellij.codeInspection.AbstractBaseJavaLocalInspectionTool;
import com.intellij.codeInspection.ProblemHighlightType;
import com.intellij.codeInspection.ProblemsHolder;
import com.intellij.psi.JavaElementVisitor;
import com.intellij.psi.PsiAnnotation;
import com.intellij.psi.PsiClass;
import com.intellij.psi.PsiElementVisitor;
import com.intellij.psi.PsiNameHelper;

import org.jetbrains.annotations.NotNull;

public final class UnusedImportAliasInspection extends AbstractBaseJavaLocalInspectionTool {

	@Override
	public @NotNull PsiElementVisitor buildVisitor(@NotNull ProblemsHolder holder, boolean isOnTheFly) {
		return new JavaElementVisitor() {
			@Override
			public void visitAnnotation(@NotNull PsiAnnotation annotation) {
				if (!ImportAnnotations.isImport(annotation)) {
					return;
				}
				String alias = ImportAnnotations.aliasName(annotation);
				PsiClass host = ImportAnnotations.hostClass(annotation);
				if (alias == null || host == null
						|| !PsiNameHelper.getInstance(host.getProject()).isIdentifier(alias)) {
					return;
				}
				if (host.findInnerClassByName(alias, false) == null
						|| !ImportAnnotations.aliasUsages(host, alias).isEmpty()) {
					return;
				}
				holder.registerProblem(annotation, "Alias '" + alias + "' is never used",
						ProblemHighlightType.LIKE_UNUSED_SYMBOL, new RemoveImportFix());
			}
		};
	}
}
