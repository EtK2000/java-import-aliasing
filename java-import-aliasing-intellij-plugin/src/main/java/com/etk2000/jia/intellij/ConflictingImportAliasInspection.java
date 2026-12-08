package com.etk2000.jia.intellij;

import com.intellij.codeInspection.AbstractBaseJavaLocalInspectionTool;
import com.intellij.codeInspection.ProblemHighlightType;
import com.intellij.codeInspection.ProblemsHolder;
import com.intellij.psi.JavaElementVisitor;
import com.intellij.psi.PsiAnnotation;
import com.intellij.psi.PsiClass;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiElementVisitor;

import org.jetbrains.annotations.NotNull;

public final class ConflictingImportAliasInspection extends AbstractBaseJavaLocalInspectionTool {

	@Override
	public @NotNull PsiElementVisitor buildVisitor(@NotNull ProblemsHolder holder, boolean isOnTheFly) {
		return new JavaElementVisitor() {
			@Override
			public void visitAnnotation(@NotNull PsiAnnotation annotation) {
				if (!ImportAnnotations.isImport(annotation)) {
					return;
				}
				String alias = ImportAnnotations.aliasName(annotation);
				PsiElement anchor = ImportAnnotations.typeReference(annotation);
				PsiClass target = ImportAnnotations.targetClass(annotation);
				if (alias == null || anchor == null || target == null) {
					return;
				}
				String imported = ImportAnnotations.conflictingImport(annotation, alias, target);
				if (imported == null) {
					return;
				}
				holder.registerProblem(anchor,
						"Alias '" + alias + "' clashes with the single-type import of '" + imported + "'",
						ProblemHighlightType.GENERIC_ERROR, new RemoveImportFix());
			}
		};
	}
}
