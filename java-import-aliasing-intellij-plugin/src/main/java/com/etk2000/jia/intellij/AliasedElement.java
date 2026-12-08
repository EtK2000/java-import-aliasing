package com.etk2000.jia.intellij;

import com.intellij.psi.PsiClass;
import com.intellij.psi.PsiElement;

import org.jetbrains.annotations.Nullable;

interface AliasedElement {
	@Nullable PsiElement getAliasTarget();

	static @Nullable PsiClass targetClass(@Nullable PsiElement element) {
		return element instanceof AliasedElement aliased && aliased.getAliasTarget() instanceof PsiClass target
				? target
				: null;
	}
}
