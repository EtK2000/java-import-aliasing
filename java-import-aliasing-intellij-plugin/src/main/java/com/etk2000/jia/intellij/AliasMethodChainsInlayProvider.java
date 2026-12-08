package com.etk2000.jia.intellij;

import com.intellij.codeInsight.hints.JavaMethodChainsDeclarativeInlayProvider;
import com.intellij.codeInsight.hints.declarative.InlayHintsProvider;

import org.jetbrains.annotations.NotNull;

public final class AliasMethodChainsInlayProvider extends AliasInlayProviderBase {

	private final InlayHintsProvider delegate = new JavaMethodChainsDeclarativeInlayProvider();

	@Override
	protected @NotNull InlayHintsProvider platformDelegate() {
		return delegate;
	}
}
