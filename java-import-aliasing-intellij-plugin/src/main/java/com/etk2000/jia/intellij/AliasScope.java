package com.etk2000.jia.intellij;

import com.intellij.psi.PsiClass;
import com.intellij.psi.PsiElement;
import com.intellij.psi.util.PsiTreeUtil;

import java.util.HashMap;
import java.util.Map;

final class AliasScope {
	private AliasScope() {
	}

	private interface Visitor {
		void alias(String host, String alias, PsiClass target);
	}

	/** Every alias in scope at {@code element}, innermost first, skipping one named like its own target. */
	private static void walk(PsiElement element, Visitor visitor) {
		PsiClass scope = element instanceof PsiClass clazz ? clazz : PsiTreeUtil.getParentOfType(element, PsiClass.class);
		for (PsiClass clazz = scope; clazz != null; clazz = clazz.getContainingClass()) {
			for (PsiClass inner : clazz.getInnerClasses()) {
				PsiClass target = AliasedElement.targetClass(inner);
				String alias = inner.getName();
				if (target != null && alias != null && target.getName() != null && !alias.equals(target.getName())) {
					visitor.alias(clazz.getName(), alias, target);
				}
			}
		}
	}

	static Map<String, PsiClass> inScopeAliases(PsiElement element) {
		Map<String, PsiClass> aliases = new HashMap<>();
		walk(element, (host, alias, target) -> aliases.putIfAbsent(alias, target));
		return aliases;
	}

	static Map<String, String> inScopeAliasNames(PsiElement element) {
		Map<String, String> names = new HashMap<>();
		walk(element, (host, alias, target) -> {
			names.putIfAbsent(alias, target.getName());
			if (host != null) {
				names.putIfAbsent(host + '.' + alias, target.getName());
			}
		});
		return names;
	}
}
