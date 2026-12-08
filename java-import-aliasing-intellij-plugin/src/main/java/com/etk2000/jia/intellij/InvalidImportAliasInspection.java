package com.etk2000.jia.intellij;

import com.intellij.codeInspection.AbstractBaseJavaLocalInspectionTool;
import com.intellij.codeInspection.ProblemHighlightType;
import com.intellij.codeInspection.ProblemsHolder;
import com.intellij.psi.JavaElementVisitor;
import com.intellij.psi.JavaTokenType;
import com.intellij.psi.PsiAnnotation;
import com.intellij.psi.PsiAnnotationMemberValue;
import com.intellij.psi.PsiClassType;
import com.intellij.psi.PsiElementVisitor;
import com.intellij.psi.PsiExpression;
import com.intellij.psi.PsiLiteralExpression;
import com.intellij.psi.PsiNameHelper;
import com.intellij.psi.PsiPolyadicExpression;
import com.intellij.psi.PsiTypeElement;

import org.jetbrains.annotations.NotNull;

/** The {@code @Import} arguments javac rejects: {@code as} is read off the parse tree, before constants exist. */
public final class InvalidImportAliasInspection extends AbstractBaseJavaLocalInspectionTool {

	@Override
	public @NotNull PsiElementVisitor buildVisitor(@NotNull ProblemsHolder holder, boolean isOnTheFly) {
		return new JavaElementVisitor() {
			@Override
			public void visitAnnotation(@NotNull PsiAnnotation annotation) {
				if (ImportAnnotations.isImport(annotation)) {
					checkType(holder, annotation);
					checkAlias(holder, annotation);
				}
			}
		};
	}

	private static void checkType(@NotNull ProblemsHolder holder, @NotNull PsiAnnotation annotation) {
		PsiTypeElement type = ImportAnnotations.typeReference(annotation);
		if (type != null && !(type.getType() instanceof PsiClassType)) {
			holder.registerProblem(type, "@Import 'type' must be a class, interface, enum, record or annotation, not '"
					+ type.getText() + "'", ProblemHighlightType.GENERIC_ERROR);
		}
	}

	private static void checkAlias(@NotNull ProblemsHolder holder, @NotNull PsiAnnotation annotation) {
		PsiAnnotationMemberValue value = ImportAnnotations.aliasValue(annotation);
		if (value == null) {
			return;
		}
		if (!isStringLiteral(value)) {
			holder.registerProblem(value, "@Import 'as' must be a string literal; constants aren't supported, "
					+ "because aliases are applied before constants are evaluated", ProblemHighlightType.GENERIC_ERROR);
			return;
		}
		String alias = ImportAnnotations.aliasName(annotation);
		if (alias != null && !PsiNameHelper.getInstance(annotation.getProject()).isIdentifier(alias)) {
			holder.registerProblem(value, "@Import 'as' must be a valid Java identifier, not '" + alias + "'",
					ProblemHighlightType.GENERIC_ERROR);
		}
	}

	/** A literal, or literals joined with {@code +}, which javac's parser folds into one literal. */
	private static boolean isStringLiteral(@NotNull PsiAnnotationMemberValue value) {
		if (value instanceof PsiLiteralExpression literal) {
			return literal.getValue() instanceof String;
		}
		if (!(value instanceof PsiPolyadicExpression concatenation)
				|| concatenation.getOperationTokenType() != JavaTokenType.PLUS) {
			return false;
		}
		for (PsiExpression operand : concatenation.getOperands()) {
			if (!(operand instanceof PsiLiteralExpression literal) || !(literal.getValue() instanceof String)) {
				return false;
			}
		}
		return true;
	}
}
