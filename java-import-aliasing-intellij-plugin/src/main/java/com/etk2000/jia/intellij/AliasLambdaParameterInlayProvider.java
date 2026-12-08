package com.etk2000.jia.intellij;

import com.intellij.codeInsight.hints.JavaLambdaParameterTypeHintsProvider;
import com.intellij.codeInsight.hints.declarative.InlayHintsProvider;

import org.jetbrains.annotations.NotNull;

public final class AliasLambdaParameterInlayProvider extends AliasInlayProviderBase {

	private final InlayHintsProvider delegate = new JavaLambdaParameterTypeHintsProvider();

	@Override
	protected @NotNull InlayHintsProvider platformDelegate() {
		return delegate;
	}
}
