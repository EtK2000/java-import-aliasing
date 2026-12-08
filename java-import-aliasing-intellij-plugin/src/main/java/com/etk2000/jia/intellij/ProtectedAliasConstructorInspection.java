package com.etk2000.jia.intellij;

import com.intellij.codeInspection.AbstractBaseJavaLocalInspectionTool;
import com.intellij.codeInspection.ProblemHighlightType;
import com.intellij.codeInspection.ProblemsHolder;
import com.intellij.psi.JavaElementVisitor;
import com.intellij.psi.JavaPsiFacade;
import com.intellij.psi.PsiClass;
import com.intellij.psi.PsiElementVisitor;
import com.intellij.psi.PsiJavaCodeReferenceElement;
import com.intellij.psi.PsiMethod;
import com.intellij.psi.PsiModifier;
import com.intellij.psi.PsiNewExpression;

import org.jetbrains.annotations.NotNull;

/**
 * An alias's mirrored constructor lives in the host's package, so the platform lets a plain {@code new} reach a
 * protected target constructor that javac, which sees the target itself, rejects from another package.
 */
public final class ProtectedAliasConstructorInspection extends AbstractBaseJavaLocalInspectionTool {

	@Override
	public @NotNull PsiElementVisitor buildVisitor(@NotNull ProblemsHolder holder, boolean isOnTheFly) {
		return new JavaElementVisitor() {
			@Override
			public void visitNewExpression(@NotNull PsiNewExpression expression) {
				if (expression.getAnonymousClass() != null
						|| !(expression.resolveConstructor() instanceof PsiMethod constructor)
						|| !(constructor instanceof AliasedElement aliased)
						|| !constructor.hasModifierProperty(PsiModifier.PROTECTED)
						|| !(aliased.getAliasTarget() instanceof PsiMethod target)
						|| JavaPsiFacade.getInstance(expression.getProject()).arePackagesTheSame(expression, target)) {
					return;
				}
				PsiClass targetClass = target.getContainingClass();
				PsiJavaCodeReferenceElement reference = expression.getClassReference();
				holder.registerProblem(reference != null ? reference : expression,
						"The constructor of '" + (targetClass == null ? target.getName() : targetClass.getQualifiedName())
								+ "' is protected, so 'new' can't reach it from another package",
						ProblemHighlightType.GENERIC_ERROR);
			}
		};
	}
}
