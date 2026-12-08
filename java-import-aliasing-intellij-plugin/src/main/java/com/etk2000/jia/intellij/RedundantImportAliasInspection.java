package com.etk2000.jia.intellij;

import com.intellij.codeInspection.AbstractBaseJavaLocalInspectionTool;
import com.intellij.codeInspection.LocalQuickFix;
import com.intellij.codeInspection.ProblemDescriptor;
import com.intellij.codeInspection.ProblemsHolder;
import com.intellij.openapi.project.Project;
import com.intellij.psi.JavaElementVisitor;
import com.intellij.psi.PsiAnnotation;
import com.intellij.psi.PsiClass;
import com.intellij.psi.PsiElementVisitor;
import com.intellij.psi.PsiJavaFile;
import com.intellij.psi.codeStyle.JavaCodeStyleManager;
import com.intellij.psi.util.PsiTreeUtil;

import org.jetbrains.annotations.NotNull;

public final class RedundantImportAliasInspection extends AbstractBaseJavaLocalInspectionTool {

	@Override
	public @NotNull PsiElementVisitor buildVisitor(@NotNull ProblemsHolder holder, boolean isOnTheFly) {
		return new JavaElementVisitor() {
			@Override
			public void visitAnnotation(@NotNull PsiAnnotation annotation) {
				if (!ImportAnnotations.isImport(annotation)) {
					return;
				}
				String alias = ImportAnnotations.aliasName(annotation);
				PsiClass target = ImportAnnotations.targetClass(annotation);
				if (alias == null || target == null || !alias.equals(target.getName())
						|| ImportAnnotations.conflictingImport(annotation, alias, target) != null) {
					return;
				}
				holder.registerProblem(annotation,
						"Redundant alias '" + alias + "': it is the target's own name, so a regular import does the same",
						new ReplaceWithImportFix());
			}
		};
	}

	private static final class ReplaceWithImportFix implements LocalQuickFix {
		@Override
		public @NotNull String getFamilyName() {
			return "Replace with a regular import";
		}

		@Override
		public void applyFix(@NotNull Project project, @NotNull ProblemDescriptor descriptor) {
			PsiAnnotation annotation =
					PsiTreeUtil.getParentOfType(descriptor.getPsiElement(), PsiAnnotation.class, false);
			if (annotation == null) {
				return;
			}
			PsiClass target = ImportAnnotations.targetClass(annotation);
			if (target != null && annotation.getContainingFile() instanceof PsiJavaFile file) {
				JavaCodeStyleManager.getInstance(project).addImport(file, target);
			}
			ImportAnnotations.removeImport(annotation);
		}
	}
}
