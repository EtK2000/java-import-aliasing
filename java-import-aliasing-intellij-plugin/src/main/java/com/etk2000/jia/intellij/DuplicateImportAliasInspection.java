package com.etk2000.jia.intellij;

import com.intellij.codeInspection.AbstractBaseJavaLocalInspectionTool;
import com.intellij.codeInspection.ProblemHighlightType;
import com.intellij.codeInspection.ProblemsHolder;
import com.intellij.psi.JavaElementVisitor;
import com.intellij.psi.PsiAnnotation;
import com.intellij.psi.PsiClass;
import com.intellij.psi.PsiElementVisitor;

import org.jetbrains.annotations.NotNull;

public final class DuplicateImportAliasInspection extends AbstractBaseJavaLocalInspectionTool {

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
				if (alias == null || host == null) {
					return;
				}
				int declarations = 0;
				for (PsiAnnotation other : ImportAnnotations.importsOn(host)) {
					if (alias.equals(ImportAnnotations.aliasName(other))) {
						declarations++;
					}
				}
				if (declarations < 2) {
					return;
				}
				holder.registerProblem(annotation,
						"Duplicate alias '" + alias + "': more than one @Import on this class declares it",
						ProblemHighlightType.GENERIC_ERROR, new RemoveImportFix());
			}
		};
	}
}
