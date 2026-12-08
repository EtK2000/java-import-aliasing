package com.etk2000.jia.intellij;

import com.intellij.codeInsight.hint.api.impls.MethodParameterInfoHandler;
import com.intellij.lang.parameterInfo.CreateParameterInfoContext;
import com.intellij.lang.parameterInfo.ParameterInfoHandler;
import com.intellij.lang.parameterInfo.ParameterInfoHandlerWithTabActionSupport;
import com.intellij.lang.parameterInfo.ParameterInfoUIContext;
import com.intellij.lang.parameterInfo.UpdateParameterInfoContext;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.project.DumbAware;
import com.intellij.openapi.project.Project;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiExpression;
import com.intellij.psi.PsiExpressionList;
import com.intellij.psi.PsiFile;
import com.intellij.psi.PsiMethod;
import com.intellij.psi.tree.IElementType;

import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/** Shows an aliased callee's signature in the parameter-info popup (Ctrl-P) as the target type. */
final class AliasParameterInfoHandler
		implements ParameterInfoHandlerWithTabActionSupport<PsiExpressionList, Object, PsiExpression>, DumbAware {

	private final MethodParameterInfoHandler delegate = new MethodParameterInfoHandler();

	@Override
	public void updateUI(Object candidate, ParameterInfoUIContext context) {
		Map<String, String> aliases = aliasesFor(candidate, context);
		delegate.updateUI(candidate, aliases.isEmpty() ? context : new RewritingUIContext(context, aliases));
	}

	private static @NotNull Map<String, String> aliasesFor(Object candidate, @NotNull ParameterInfoUIContext context) {
		Map<String, String> aliases = new HashMap<>();
		PsiElement callSite = context.getParameterOwner();
		if (callSite != null) {
			aliases.putAll(AliasScope.inScopeAliasNames(callSite));
		}
		PsiMethod method = MethodParameterInfoHandler.tryGetMethodFromCandidate(candidate);
		if (method != null && method.getContainingClass() != null) {
			aliases.putAll(AliasScope.inScopeAliasNames(method.getContainingClass()));
		}
		return aliases;
	}

	@Override
	public PsiExpressionList findElementForParameterInfo(CreateParameterInfoContext context) {
		return delegate.findElementForParameterInfo(context);
	}

	@Override
	public void showParameterInfo(PsiExpressionList element, CreateParameterInfoContext context) {
		delegate.showParameterInfo(element, new HandlerBindingContext(context, this));
	}

	@Override
	public PsiExpressionList findElementForUpdatingParameterInfo(UpdateParameterInfoContext context) {
		return delegate.findElementForUpdatingParameterInfo(context);
	}

	@Override
	public void processFoundElementForUpdatingParameterInfo(PsiExpressionList element,
			UpdateParameterInfoContext context) {
		delegate.processFoundElementForUpdatingParameterInfo(element, context);
	}

	@Override
	public void updateParameterInfo(PsiExpressionList element, UpdateParameterInfoContext context) {
		delegate.updateParameterInfo(element, context);
	}

	@Override
	public boolean supportsOverloadSwitching() {
		return delegate.supportsOverloadSwitching();
	}

	@Override
	public void syncUpdateOnCaretMove(UpdateParameterInfoContext context) {
		delegate.syncUpdateOnCaretMove(context);
	}

	@Override
	public PsiExpression[] getActualParameters(PsiExpressionList o) {
		return delegate.getActualParameters(o);
	}

	@Override
	public IElementType getActualParameterDelimiterType() {
		return delegate.getActualParameterDelimiterType();
	}

	@Override
	public IElementType getActualParametersRBraceType() {
		return delegate.getActualParametersRBraceType();
	}

	@Override
	public Set<Class<?>> getArgumentListAllowedParentClasses() {
		return delegate.getArgumentListAllowedParentClasses();
	}

	@Override
	public Set<? extends Class<?>> getArgListStopSearchClasses() {
		return delegate.getArgListStopSearchClasses();
	}

	@Override
	public Class<PsiExpressionList> getArgumentListClass() {
		return delegate.getArgumentListClass();
	}

	private static final class HandlerBindingContext implements CreateParameterInfoContext {
		private final CreateParameterInfoContext delegate;
		private final ParameterInfoHandler<?, ?> boundHandler;

		HandlerBindingContext(CreateParameterInfoContext delegate, ParameterInfoHandler<?, ?> boundHandler) {
			this.delegate = delegate;
			this.boundHandler = boundHandler;
		}

		@Override
		public void showHint(PsiElement element, int offset, ParameterInfoHandler platformHandler) {
			delegate.showHint(element, offset, boundHandler);
		}

		@Override
		public Object[] getItemsToShow() {
			return delegate.getItemsToShow();
		}

		@Override
		public void setItemsToShow(Object[] items) {
			delegate.setItemsToShow(items);
		}

		@Override
		public int getParameterListStart() {
			return delegate.getParameterListStart();
		}

		@Override
		public PsiElement getHighlightedElement() {
			return delegate.getHighlightedElement();
		}

		@Override
		public void setHighlightedElement(PsiElement element) {
			delegate.setHighlightedElement(element);
		}

		@Override
		public Project getProject() {
			return delegate.getProject();
		}

		@Override
		public PsiFile getFile() {
			return delegate.getFile();
		}

		@Override
		public int getOffset() {
			return delegate.getOffset();
		}

		@Override
		public Editor getEditor() {
			return delegate.getEditor();
		}
	}
}
