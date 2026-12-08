package com.etk2000.jia.intellij;

import com.intellij.codeInspection.AbstractBaseJavaLocalInspectionTool;
import com.intellij.codeInspection.LocalQuickFix;
import com.intellij.codeInspection.ProblemDescriptor;
import com.intellij.codeInspection.ProblemsHolder;
import com.intellij.openapi.project.Project;
import com.intellij.psi.JavaElementVisitor;
import com.intellij.psi.JavaPsiFacade;
import com.intellij.psi.PsiAnnotation;
import com.intellij.psi.PsiAnnotationMemberValue;
import com.intellij.psi.PsiClass;
import com.intellij.psi.PsiElementFactory;
import com.intellij.psi.PsiElementVisitor;
import com.intellij.psi.PsiFile;
import com.intellij.psi.PsiImportList;
import com.intellij.psi.PsiImportStatement;
import com.intellij.psi.PsiJavaCodeReferenceElement;
import com.intellij.psi.PsiJavaFile;
import com.intellij.psi.search.GlobalSearchScope;
import com.intellij.psi.util.PsiTreeUtil;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public final class MisleadingImportAliasInspection extends AbstractBaseJavaLocalInspectionTool {

	@Override
	public @NotNull PsiElementVisitor buildVisitor(@NotNull ProblemsHolder holder, boolean isOnTheFly) {
		return new JavaElementVisitor() {
			@Override
			public void visitAnnotation(@NotNull PsiAnnotation annotation) {
				if (!ImportAnnotations.isImport(annotation)) {
					return;
				}
				String alias = ImportAnnotations.aliasName(annotation);
				PsiAnnotationMemberValue anchor = ImportAnnotations.aliasValue(annotation);
				PsiClass target = ImportAnnotations.targetClass(annotation);
				if (alias == null || anchor == null || target == null || alias.equals(target.getName())) {
					return;
				}
				PsiClass shadowed = shadowedType(annotation, alias);
				if (shadowed == null) {
					return;
				}
				holder.registerProblem(anchor,
						"Alias '" + alias + "' reads like '" + shadowed.getQualifiedName() + "' but stands for '"
								+ target.getQualifiedName() + "'",
						new RenameAliasToTargetFix(target.getName()));
			}
		};
	}

	private static @Nullable PsiClass shadowedType(@NotNull PsiAnnotation annotation, @NotNull String alias) {
		PsiFile file = annotation.getContainingFile();
		if (!(file instanceof PsiJavaFile javaFile)) {
			return null;
		}
		JavaPsiFacade facade = JavaPsiFacade.getInstance(annotation.getProject());
		GlobalSearchScope scope = annotation.getResolveScope();
		for (String candidate : candidateNames(javaFile, alias)) {
			PsiClass found = facade.findClass(candidate, scope);
			if (found != null && !(found instanceof AliasedElement) && alias.equals(found.getName())) {
				return found;
			}
		}
		return null;
	}

	private static @NotNull List<String> candidateNames(@NotNull PsiJavaFile file, @NotNull String alias) {
		List<String> candidates = new ArrayList<>();
		PsiImportList imports = file.getImportList();
		if (imports != null) {
			for (PsiImportStatement statement : imports.getImportStatements()) {
				String qualifiedName = statement.getQualifiedName();
				if (qualifiedName != null && statement.isOnDemand()) {
					candidates.add(qualifiedName + '.' + alias);
				}
			}
		}
		String pkg = file.getPackageName();
		candidates.add(pkg.isEmpty() ? alias : pkg + '.' + alias);
		candidates.add("java.lang." + alias);
		return candidates;
	}

	private static final class RenameAliasToTargetFix implements LocalQuickFix {
		private final @Nullable String targetName;

		RenameAliasToTargetFix(@Nullable String targetName) {
			this.targetName = targetName;
		}

		@Override
		public @NotNull String getName() {
			return targetName == null ? getFamilyName() : "Rename alias to '" + targetName + '\'';
		}

		@Override
		public @NotNull String getFamilyName() {
			return "Rename @Import alias to its target type";
		}

		@Override
		public void applyFix(@NotNull Project project, @NotNull ProblemDescriptor descriptor) {
			PsiAnnotation annotation = PsiTreeUtil.getParentOfType(descriptor.getPsiElement(), PsiAnnotation.class);
			if (annotation == null) {
				return;
			}
			String alias = ImportAnnotations.aliasName(annotation);
			PsiClass target = ImportAnnotations.targetClass(annotation);
			PsiAnnotationMemberValue asValue = ImportAnnotations.aliasValue(annotation);
			PsiClass host = ImportAnnotations.hostClass(annotation);
			if (alias == null || asValue == null || host == null || target == null || target.getName() == null
					|| target.getName().equals(alias)) {
				return;
			}
			String newName = target.getName();
			List<PsiJavaCodeReferenceElement> usages = ImportAnnotations.aliasUsages(host, alias);
			PsiElementFactory factory = JavaPsiFacade.getElementFactory(project);
			asValue.replace(factory.createExpressionFromText('"' + newName + '"', annotation));
			for (PsiJavaCodeReferenceElement usage : usages) {
				usage.handleElementRename(newName);
			}
		}
	}
}
