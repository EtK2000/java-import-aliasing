package com.etk2000.jia.intellij;

import com.intellij.openapi.util.text.StringUtil;
import com.intellij.psi.JavaPsiFacade;
import com.intellij.psi.PsiAnnotation;
import com.intellij.psi.PsiAnnotationMemberValue;
import com.intellij.psi.PsiArrayInitializerMemberValue;
import com.intellij.psi.PsiClass;
import com.intellij.psi.PsiClassObjectAccessExpression;
import com.intellij.psi.PsiClassType;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.psi.PsiImportList;
import com.intellij.psi.PsiImportStatement;
import com.intellij.psi.PsiJavaCodeReferenceElement;
import com.intellij.psi.PsiJavaFile;
import com.intellij.psi.PsiManager;
import com.intellij.psi.PsiModifierList;
import com.intellij.psi.PsiTypeElement;
import com.intellij.psi.util.PsiTreeUtil;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

final class ImportAnnotations {
	static final String IMPORT_FQN = "com.etk2000.jia.Import";
	static final String IMPORTS_FQN = "com.etk2000.jia.Imports";

	private ImportAnnotations() {
	}

	static boolean isImport(@NotNull PsiAnnotation annotation) {
		return IMPORT_FQN.equals(annotation.getQualifiedName());
	}

	static @Nullable PsiAnnotationMemberValue aliasValue(@NotNull PsiAnnotation annotation) {
		return annotation.findDeclaredAttributeValue("as");
	}

	static @Nullable String aliasName(@NotNull PsiAnnotation annotation) {
		PsiAnnotationMemberValue value = aliasValue(annotation);
		return value == null ? null : stringConstant(value);
	}

	static @Nullable String stringConstant(@NotNull PsiElement expression) {
		Object constant = JavaPsiFacade.getInstance(expression.getProject())
				.getConstantEvaluationHelper()
				.computeConstantExpression(expression);
		return constant instanceof String text ? text : null;
	}

	static @Nullable PsiClass targetClass(@NotNull PsiAnnotation annotation) {
		PsiClassType type = targetType(annotation);
		return type == null ? null : type.resolve();
	}

	static @Nullable PsiClassType targetType(@NotNull PsiAnnotation annotation) {
		PsiTypeElement reference = typeReference(annotation);
		return reference != null && reference.getType() instanceof PsiClassType classType ? classType : null;
	}

	static @Nullable PsiTypeElement typeReference(@NotNull PsiAnnotation annotation) {
		PsiAnnotationMemberValue value = annotation.findDeclaredAttributeValue("type");
		return value instanceof PsiClassObjectAccessExpression literal ? literal.getOperand() : null;
	}

	static @Nullable PsiClass hostClass(@NotNull PsiAnnotation annotation) {
		return PsiTreeUtil.getParentOfType(annotation, PsiClass.class);
	}

	static @NotNull List<PsiAnnotation> importsOn(@NotNull PsiClass host) {
		PsiModifierList modifiers = host.getModifierList();
		if (modifiers == null) {
			return List.of();
		}
		List<PsiAnnotation> result = new ArrayList<>();
		for (PsiAnnotation annotation : modifiers.getAnnotations()) {
			String qualifiedName = annotation.getQualifiedName();
			if (IMPORT_FQN.equals(qualifiedName)) {
				result.add(annotation);
			}
			else if (IMPORTS_FQN.equals(qualifiedName)) {
				PsiAnnotationMemberValue value = annotation.findAttributeValue("value");
				if (value instanceof PsiArrayInitializerMemberValue array) {
					for (PsiAnnotationMemberValue member : array.getInitializers()) {
						if (member instanceof PsiAnnotation nested && IMPORT_FQN.equals(nested.getQualifiedName())) {
							result.add(nested);
						}
					}
				}
				else if (value instanceof PsiAnnotation nested && IMPORT_FQN.equals(nested.getQualifiedName())) {
					result.add(nested);
				}
			}
		}
		return result;
	}

	static @Nullable String conflictingImport(@NotNull PsiAnnotation annotation, @NotNull String alias,
			@NotNull PsiClass target) {
		String targetName = target.getQualifiedName();
		if (targetName == null) {
			return null;
		}
		PsiFile file = annotation.getContainingFile();
		if (!(file instanceof PsiJavaFile javaFile)) {
			return null;
		}
		PsiImportList imports = javaFile.getImportList();
		if (imports == null) {
			return null;
		}
		for (PsiImportStatement statement : imports.getImportStatements()) {
			if (statement.isOnDemand()) {
				continue;
			}
			String qualifiedName = statement.getQualifiedName();
			if (qualifiedName == null) {
				continue;
			}
			if (StringUtil.getShortName(qualifiedName).equals(alias) && !qualifiedName.equals(targetName)) {
				return qualifiedName;
			}
		}
		return null;
	}

	static @NotNull List<PsiJavaCodeReferenceElement> aliasUsages(@NotNull PsiClass host, @NotNull String alias) {
		PsiClass synthetic = host.findInnerClassByName(alias, false);
		if (synthetic == null) {
			return List.of();
		}
		PsiManager manager = host.getManager();
		List<PsiJavaCodeReferenceElement> usages = new ArrayList<>();
		for (PsiJavaCodeReferenceElement reference :
				PsiTreeUtil.findChildrenOfType(host, PsiJavaCodeReferenceElement.class)) {
			if (alias.equals(reference.getReferenceName())
					&& manager.areElementsEquivalent(reference.resolve(), synthetic)) {
				usages.add(reference);
			}
		}
		return usages;
	}

	static void removeImport(@NotNull PsiAnnotation annotation) {
		PsiAnnotation container = PsiTreeUtil.getParentOfType(annotation, PsiAnnotation.class, true);
		if (container == null) {
			annotation.delete();
			return;
		}
		PsiElement parent = annotation.getParent();
		int siblings = parent instanceof PsiArrayInitializerMemberValue array ? array.getInitializers().length : 1;
		if (siblings <= 1) {
			container.delete();
		}
		else {
			annotation.delete();
		}
	}
}
