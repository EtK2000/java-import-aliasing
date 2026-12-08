package com.etk2000.jia.intellij;

import com.intellij.codeInspection.LocalQuickFix;
import com.intellij.codeInspection.ProblemDescriptor;
import com.intellij.openapi.project.Project;
import com.intellij.psi.PsiAnnotation;
import com.intellij.psi.util.PsiTreeUtil;

import org.jetbrains.annotations.NotNull;

final class RemoveImportFix implements LocalQuickFix {
	@Override
	public @NotNull String getFamilyName() {
		return "Remove @Import";
	}

	@Override
	public void applyFix(@NotNull Project project, @NotNull ProblemDescriptor descriptor) {
		PsiAnnotation annotation = PsiTreeUtil.getParentOfType(descriptor.getPsiElement(), PsiAnnotation.class, false);
		if (annotation != null) {
			ImportAnnotations.removeImport(annotation);
		}
	}
}
