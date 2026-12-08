package com.etk2000.jia.intellij;

import com.intellij.codeInsight.hints.JavaImplicitTypeDeclarativeInlayHintsProvider;
import com.intellij.codeInsight.hints.declarative.InlayHintsProvider;

import org.jetbrains.annotations.NotNull;

public final class AliasImplicitTypeInlayProvider extends AliasInlayProviderBase {

	private final InlayHintsProvider delegate = new JavaImplicitTypeDeclarativeInlayHintsProvider();

	@Override
	protected @NotNull InlayHintsProvider platformDelegate() {
		return delegate;
	}
}
