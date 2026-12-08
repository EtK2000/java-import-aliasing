package com.etk2000.jia.intellij;

import com.intellij.lang.parameterInfo.ParameterInfoUIContext;
import com.intellij.lang.parameterInfo.ParameterInfoUIContext.ParameterHtmlPresentation;
import com.intellij.psi.PsiElement;

import org.jetbrains.annotations.NotNull;

import java.awt.Color;
import java.util.List;
import java.util.Map;

final class RewritingUIContext implements ParameterInfoUIContext {
	private final ParameterInfoUIContext delegate;
	private final Map<String, String> aliases;

	public RewritingUIContext(@NotNull ParameterInfoUIContext delegate, @NotNull Map<String, String> aliases) {
		this.delegate = delegate;
		this.aliases = aliases;
	}

	@Override
	public String setupUIComponentPresentation(String text, int highlightStartOffset, int highlightEndOffset,
			boolean isDisabled, boolean strikeout, boolean isDisabledBeforeHighlight, Color background) {
		AliasRewrite rewrite = AliasRewrite.of(text, aliases);
		return delegate.setupUIComponentPresentation(rewrite.text(), rewrite.mapOffset(highlightStartOffset),
				rewrite.mapOffset(highlightEndOffset), isDisabled, strikeout, isDisabledBeforeHighlight, background);
	}

	@Override
	public void setupRawUIComponentPresentation(String htmlText) {
		delegate.setupRawUIComponentPresentation(AliasRewrite.of(htmlText, aliases).text());
	}

	@Override
	public void setupSignatureHtmlPresentation(List<ParameterHtmlPresentation> parameters, int currentParameterIndex,
			String delimiter, boolean isDeprecated) {
		delegate.setupSignatureHtmlPresentation(parameters, currentParameterIndex, delimiter, isDeprecated);
	}

	@Override
	public boolean isUIComponentEnabled() {
		return delegate.isUIComponentEnabled();
	}

	@Override
	public void setUIComponentEnabled(boolean enabled) {
		delegate.setUIComponentEnabled(enabled);
	}

	@Override
	public void setUIComponentVisible(boolean visible) {
		delegate.setUIComponentVisible(visible);
	}

	@Override
	public boolean isUIComponentVisible() {
		return delegate.isUIComponentVisible();
	}

	@Override
	public int getCurrentParameterIndex() {
		return delegate.getCurrentParameterIndex();
	}

	@Override
	public PsiElement getParameterOwner() {
		return delegate.getParameterOwner();
	}

	@Override
	public boolean isSingleOverload() {
		return delegate.isSingleOverload();
	}

	@Override
	public boolean isSingleParameterInfo() {
		return delegate.isSingleParameterInfo();
	}

	@Override
	public Color getDefaultParameterColor() {
		return delegate.getDefaultParameterColor();
	}
}
