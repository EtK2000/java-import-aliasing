package com.etk2000.jia.intellij;

import com.intellij.codeInsight.ExpectedTypeInfo;
import com.intellij.codeInsight.ExpectedTypesProvider;
import com.intellij.codeInsight.daemon.impl.HighlightInfo;
import com.intellij.codeInsight.daemon.impl.HighlightInfoFilter;
import com.intellij.lang.annotation.HighlightSeverity;
import com.intellij.psi.CommonClassNames;
import com.intellij.psi.JavaPsiFacade;
import com.intellij.psi.JavaResolveResult;
import com.intellij.psi.LambdaUtil;
import com.intellij.psi.PsiArrayType;
import com.intellij.psi.PsiCall;
import com.intellij.psi.PsiClass;
import com.intellij.psi.PsiClassObjectAccessExpression;
import com.intellij.psi.PsiClassType;
import com.intellij.psi.PsiDeconstructionPattern;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiExpression;
import com.intellij.psi.PsiExpressionList;
import com.intellij.psi.PsiFile;
import com.intellij.psi.PsiInstanceOfExpression;
import com.intellij.psi.PsiJavaCodeReferenceElement;
import com.intellij.psi.PsiJavaFile;
import com.intellij.psi.PsiMethod;
import com.intellij.psi.PsiMethodCallExpression;
import com.intellij.psi.PsiMethodReferenceExpression;
import com.intellij.psi.PsiModifier;
import com.intellij.psi.PsiParameter;
import com.intellij.psi.PsiPrimaryPattern;
import com.intellij.psi.PsiReferenceExpression;
import com.intellij.psi.PsiReferenceList;
import com.intellij.psi.PsiSubstitutor;
import com.intellij.psi.PsiType;
import com.intellij.psi.PsiTypeElement;
import com.intellij.psi.PsiTypeTestPattern;
import com.intellij.psi.util.JavaPsiPatternUtil;
import com.intellij.psi.util.PsiTreeUtil;
import com.intellij.psi.util.PsiUtil;
import com.intellij.psi.util.TypeConversionUtil;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.VisibleForTesting;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Drops the false errors and warnings the alias-as-subclass model produces, keeping genuine ones. */
final class AliasHighlightInfoFilter implements HighlightInfoFilter {

	private static final Set<String> METHOD_LOOKUPS = Set.of("getMethod", "getDeclaredMethod");
	private static final Set<String> CONSTRUCTOR_LOOKUPS = Set.of("getConstructor", "getDeclaredConstructor");

	private static final JavaErrorTemplate INCOMPATIBLE_TYPES =
			new JavaErrorTemplate("type.incompatible", JavaErrorTemplate.ANY, JavaErrorTemplate.ANY);
	private static final JavaErrorTemplate WRONG_ARGUMENTS = new JavaErrorTemplate("call.wrong.arguments",
			JavaErrorTemplate.ANY, JavaErrorTemplate.ANY, JavaErrorTemplate.ANY);
	private static final JavaErrorTemplate METHOD_REFERENCE_STATIC_CONTEXT =
			new JavaErrorTemplate("method.reference.non.static.method.in.static.context");
	private static final List<JavaErrorTemplate> SEALED_HIERARCHY = List.of(
			new JavaErrorTemplate("class.extends.sealed.not.permitted", JavaErrorTemplate.ANY),
			new JavaErrorTemplate("class.permitted.not.direct.subclass", JavaErrorTemplate.ANY, 1, JavaErrorTemplate.ANY),
			new JavaErrorTemplate("class.permitted.not.direct.subclass", JavaErrorTemplate.ANY, 2, JavaErrorTemplate.ANY));

	@Override
	public boolean accept(@NotNull HighlightInfo info, @Nullable PsiFile file) {
		if (!(file instanceof PsiJavaFile)) {
			return true;
		}
		HighlightSeverity severity = info.getSeverity();
		boolean error = severity == HighlightSeverity.ERROR;
		if (!error && severity != HighlightSeverity.WARNING && severity != HighlightSeverity.WEAK_WARNING) {
			return true;
		}
		PsiElement leaf = file.findElementAt(info.getStartOffset());
		if (leaf == null) {
			return true;
		}
		if (error) {
			return !isErrorFalsePositive(info.getDescription(), leaf);
		}
		if (isRecordPatternConstantConditionFalsePositive(leaf)) {
			return false;
		}
		PsiMethodCallExpression call = PsiTreeUtil.getParentOfType(leaf, PsiMethodCallExpression.class, false);
		return call == null || !isReflectiveAliasFalsePositive(call);
	}

	/** Each predicate is consulted only for the error message it exists to explain, so every other error stays. */
	@VisibleForTesting
	static boolean isErrorFalsePositive(@Nullable String description, @NotNull PsiElement leaf) {
		if (INCOMPATIBLE_TYPES.matches(description)) {
			return isAssignmentFalsePositive(leaf) || isRecordPatternFalsePositive(leaf)
					|| isMethodReferenceFalsePositive(leaf);
		}
		if (WRONG_ARGUMENTS.matches(description)) {
			return isCallArgumentFalsePositive(leaf);
		}
		if (METHOD_REFERENCE_STATIC_CONTEXT.matches(description)) {
			return isMethodReferenceFalsePositive(leaf);
		}
		for (JavaErrorTemplate sealed : SEALED_HIERARCHY) {
			if (sealed.matches(description)) {
				return isSealedHierarchyFalsePositive(leaf);
			}
		}
		return false;
	}

	@VisibleForTesting
	static boolean isRecordPatternConstantConditionFalsePositive(@NotNull PsiElement leaf) {
		PsiInstanceOfExpression instanceOf = PsiTreeUtil.getParentOfType(leaf, PsiInstanceOfExpression.class, false);
		if (instanceOf == null) {
			return false;
		}
		PsiType checkedType = checkedType(instanceOf);
		if (!(PsiUtil.resolveClassInClassTypeOnly(checkedType) instanceof AliasedElement alias)
				|| !((PsiClass) alias).isRecord()) {
			return false;
		}
		PsiExpression operand = instanceOf.getOperand();
		PsiType operandType = operand == null ? null : operand.getType();
		return operandType != null && TypeConversionUtil.areTypesConvertible(operandType, unwrapAliases(checkedType));
	}

	private static @Nullable PsiType checkedType(@NotNull PsiInstanceOfExpression instanceOf) {
		PsiPrimaryPattern pattern = instanceOf.getPattern();
		if (pattern instanceof PsiDeconstructionPattern deconstruction && deconstruction.getTypeElement() != null) {
			return deconstruction.getTypeElement().getType();
		}
		if (pattern instanceof PsiTypeTestPattern typeTest && typeTest.getCheckType() != null) {
			return typeTest.getCheckType().getType();
		}
		PsiTypeElement checkType = instanceOf.getCheckType();
		return checkType == null ? null : checkType.getType();
	}

	private static boolean isRecordPatternFalsePositive(@NotNull PsiElement leaf) {
		PsiDeconstructionPattern pattern = PsiTreeUtil.getParentOfType(leaf, PsiDeconstructionPattern.class, false);
		if (pattern == null) {
			return false;
		}
		PsiTypeElement typeElement = pattern.getTypeElement();
		PsiType required = JavaPsiPatternUtil.getContextType(pattern);
		return typeElement != null && required != null
				&& isFalsePositiveUnderAliases(required, typeElement.getType());
	}

	/**
	 * An unbound reference {@code Alias::method} passes the receiver as the functional interface's first
	 * argument, so under the subclass model the receiver is narrower than that argument and the platform
	 * rejects it — reporting it, confusingly, as a static-context error. Suppress only once the reference is
	 * shown to hold with the alias replaced by its target, so a genuinely wrong receiver or method stays.
	 */
	private static boolean isMethodReferenceFalsePositive(@NotNull PsiElement leaf) {
		PsiMethodReferenceExpression reference =
				PsiTreeUtil.getParentOfType(leaf, PsiMethodReferenceExpression.class, false);
		if (reference == null) {
			return false;
		}
		PsiClass target = AliasedElement.targetClass(qualifierClass(reference));
		if (target == null) {
			return false;
		}
		PsiType functional = reference.getFunctionalInterfaceType();
		PsiMethod functionalMethod = functional == null ? null : LambdaUtil.getFunctionalInterfaceMethod(functional);
		if (functionalMethod == null) {
			return false;
		}
		PsiParameter[] parameters = functionalMethod.getParameterList().getParameters();
		if (parameters.length == 0) {
			return false;
		}
		PsiSubstitutor substitutor =
				LambdaUtil.getSubstitutor(functionalMethod, PsiUtil.resolveGenericsClassInType(functional));
		PsiType receiver = substitutor.substitute(parameters[0].getType());
		if (receiver == null || !targetType(target).isAssignableFrom(unwrapAliases(receiver))) {
			return false;
		}
		return hasInstanceMethod(target, reference.getReferenceName(), parameters.length - 1);
	}

	private static boolean hasInstanceMethod(@NotNull PsiClass target, @Nullable String name, int arity) {
		if (name == null) {
			return false;
		}
		for (PsiMethod candidate : target.findMethodsByName(name, true)) {
			if (!candidate.hasModifierProperty(PsiModifier.STATIC)
					&& candidate.getParameterList().getParametersCount() == arity) {
				return true;
			}
		}
		return false;
	}

	private static @Nullable PsiClass qualifierClass(@NotNull PsiMethodReferenceExpression reference) {
		PsiTypeElement qualifierType = reference.getQualifierType();
		if (qualifierType != null) {
			return PsiUtil.resolveClassInClassTypeOnly(qualifierType.getType());
		}
		return reference.getQualifierExpression() instanceof PsiReferenceExpression qualifier
				&& qualifier.resolve() instanceof PsiClass resolved ? resolved : null;
	}

	/**
	 * A sealed hierarchy named through an alias: {@code permits Alias} is really {@code permits Target}, but
	 * the subclass model makes the alias a subclass of the permitted type rather than the type itself, so the
	 * platform sees neither a direct subclass nor a listed one.
	 */
	private static boolean isSealedHierarchyFalsePositive(@NotNull PsiElement leaf) {
		PsiJavaCodeReferenceElement reference =
				PsiTreeUtil.getParentOfType(leaf, PsiJavaCodeReferenceElement.class, false);
		if (reference == null || !(reference.getParent() instanceof PsiReferenceList list)
				|| !(list.getParent() instanceof PsiClass owner)) {
			return false;
		}
		if (list.getRole() == PsiReferenceList.Role.PERMITS_LIST) {
			PsiClass permitted = AliasedElement.targetClass(resolveClass(reference));
			return permitted != null && permitted.isInheritor(owner, false);
		}
		if (list.getRole() == PsiReferenceList.Role.EXTENDS_LIST
				|| list.getRole() == PsiReferenceList.Role.IMPLEMENTS_LIST) {
			return isPermittedThroughAlias(owner, resolveClass(reference));
		}
		return false;
	}

	private static boolean isPermittedThroughAlias(@NotNull PsiClass subclass, @Nullable PsiClass sealed) {
		PsiReferenceList permits = sealed == null ? null : sealed.getPermitsList();
		if (permits == null) {
			return false;
		}
		for (PsiJavaCodeReferenceElement permitted : permits.getReferenceElements()) {
			if (subclass.equals(AliasedElement.targetClass(resolveClass(permitted)))) {
				return true;
			}
		}
		return false;
	}

	private static @Nullable PsiClass resolveClass(@NotNull PsiJavaCodeReferenceElement reference) {
		return reference.resolve() instanceof PsiClass resolved ? resolved : null;
	}

	private static @NotNull PsiType targetType(@NotNull PsiClass target) {
		return JavaPsiFacade.getElementFactory(target.getProject()).createType(target);
	}

	/** A target passed where an alias is declared: inapplicable under the subclass model, applicable once unwrapped. */
	private static boolean isCallArgumentFalsePositive(@NotNull PsiElement leaf) {
		PsiCall call = PsiTreeUtil.getParentOfType(leaf, PsiCall.class, false);
		PsiExpressionList argumentList = call == null ? null : call.getArgumentList();
		if (argumentList == null) {
			return false;
		}
		PsiType[] arguments = argumentList.getExpressionTypes();
		JavaResolveResult[] candidates = call instanceof PsiMethodCallExpression methodCall
				? methodCall.getMethodExpression().multiResolve(false)
				: new JavaResolveResult[]{call.resolveMethodGenerics()};
		for (JavaResolveResult candidate : candidates) {
			if (candidate.getElement() instanceof PsiMethod method
					&& isApplicableUnderAliases(method, candidate.getSubstitutor(), arguments)) {
				return true;
			}
		}
		return false;
	}

	private static boolean isApplicableUnderAliases(@NotNull PsiMethod method, @NotNull PsiSubstitutor substitutor,
			@NotNull PsiType[] arguments) {
		PsiParameter[] parameters = method.getParameterList().getParameters();
		if (method.isVarArgs() || parameters.length != arguments.length) {
			return false;
		}
		boolean aliasInvolved = false;
		for (int i = 0; i < parameters.length; i++) {
			PsiType parameter = substitutor.substitute(parameters[i].getType());
			if (parameter == null || arguments[i] == null) {
				return false;
			}
			PsiType unwrappedParameter = unwrapAliases(parameter);
			PsiType unwrappedArgument = unwrapAliases(arguments[i]);
			aliasInvolved |= unwrappedParameter != parameter || unwrappedArgument != arguments[i];
			if (!unwrappedParameter.isAssignableFrom(unwrappedArgument)) {
				return false;
			}
		}
		return aliasInvolved;
	}

	private static boolean isAssignmentFalsePositive(@NotNull PsiElement leaf) {
		PsiExpression expr = PsiTreeUtil.getParentOfType(leaf, PsiExpression.class, false);
		if (expr == null) {
			return false;
		}
		PsiType provided = expr.getType();
		if (provided == null) {
			return false;
		}
		for (ExpectedTypeInfo expected : ExpectedTypesProvider.getExpectedTypes(expr, false)) {
			if (isFalsePositiveUnderAliases(expected.getType(), provided)) {
				return true;
			}
		}
		return false;
	}

	@VisibleForTesting
	static boolean isReflectiveAliasFalsePositive(@NotNull PsiMethodCallExpression call) {
		String lookup = call.getMethodExpression().getReferenceName();
		boolean methodLookup = METHOD_LOOKUPS.contains(lookup);
		if (!methodLookup && !CONSTRUCTOR_LOOKUPS.contains(lookup)) {
			return false;
		}
		PsiClass owner = reflectiveOwner(call);
		if (owner == null) {
			return false;
		}
		PsiExpression[] args = call.getArgumentList().getExpressions();
		if (methodLookup && args.length == 0) {
			return false;
		}
		List<PsiType> argErasures = classLiteralErasures(args, methodLookup ? 1 : 0);
		if (argErasures == null) {
			return false;
		}
		PsiMethod[] candidates;
		if (methodLookup) {
			String name = ImportAnnotations.stringConstant(args[0]);
			if (name == null) {
				return false;
			}
			candidates = owner.findMethodsByName(name, "getMethod".equals(lookup));
		}
		else {
			candidates = owner.getConstructors();
		}
		for (PsiMethod candidate : candidates) {
			if (matchesUnderAliases(candidate, argErasures)) {
				return true;
			}
		}
		return false;
	}

	private static boolean matchesUnderAliases(@NotNull PsiMethod candidate, @NotNull List<PsiType> argErasures) {
		PsiParameter[] parameters = candidate.getParameterList().getParameters();
		if (parameters.length != argErasures.size()) {
			return false;
		}
		boolean aliasInvolved = false;
		for (int i = 0; i < parameters.length; i++) {
			PsiType erased = TypeConversionUtil.erasure(parameters[i].getType());
			if (erased == null) {
				return false;
			}
			PsiType unwrapped = unwrapAliases(erased);
			if (unwrapped != erased) {
				aliasInvolved = true;
			}
			if (!unwrapped.equals(argErasures.get(i))) {
				return false;
			}
		}
		return aliasInvolved;
	}

	private static @Nullable PsiClass reflectiveOwner(@NotNull PsiMethodCallExpression call) {
		PsiExpression qualifier = call.getMethodExpression().getQualifierExpression();
		if (qualifier == null || !(qualifier.getType() instanceof PsiClassType classType)) {
			return null;
		}
		PsiClass classClass = classType.resolve();
		if (classClass == null || !CommonClassNames.JAVA_LANG_CLASS.equals(classClass.getQualifiedName())) {
			return null;
		}
		PsiType[] parameters = classType.getParameters();
		return parameters.length == 1 ? PsiUtil.resolveClassInClassTypeOnly(parameters[0]) : null;
	}

	private static @Nullable List<PsiType> classLiteralErasures(@NotNull PsiExpression[] args, int from) {
		List<PsiType> types = new ArrayList<>();
		for (int i = from; i < args.length; i++) {
			if (!(PsiUtil.skipParenthesizedExprDown(args[i]) instanceof PsiClassObjectAccessExpression literal)) {
				return null;
			}
			types.add(TypeConversionUtil.erasure(literal.getOperand().getType()));
		}
		return types;
	}

	@VisibleForTesting
	static boolean isFalsePositiveUnderAliases(@Nullable PsiType expected, @NotNull PsiType provided) {
		if (expected == null) {
			return false;
		}
		PsiType unwrappedExpected = unwrapAliases(expected);
		PsiType unwrappedProvided = unwrapAliases(provided);
		if (unwrappedExpected == expected && unwrappedProvided == provided) {
			return false;
		}
		return unwrappedExpected.isAssignableFrom(unwrappedProvided);
	}

	@VisibleForTesting
	static @NotNull PsiType unwrapAliases(@NotNull PsiType type) {
		if (type instanceof PsiArrayType array) {
			PsiType component = array.getComponentType();
			PsiType unwrapped = unwrapAliases(component);
			return unwrapped == component ? type : unwrapped.createArrayType();
		}
		if (type instanceof PsiClassType classType) {
			PsiClass resolved = classType.resolve();
			if (resolved == null) {
				return type;
			}
			if (resolved instanceof AliasedElement) {
				PsiClass target = AliasedElement.targetClass(resolved);
				if (target == null) {
					return type;
				}
				// The alias mirrors its target's type parameters one for one, so this use's arguments carry across.
				PsiType[] arguments = classType.getParameters();
				return unwrapAliases(arguments.length == target.getTypeParameters().length
						? JavaPsiFacade.getElementFactory(target.getProject()).createType(target, arguments)
						: targetType(target));
			}
			PsiType[] arguments = classType.getParameters();
			if (arguments.length == 0) {
				return type;
			}
			PsiType[] unwrapped = new PsiType[arguments.length];
			boolean changed = false;
			for (int i = 0; i < arguments.length; i++) {
				unwrapped[i] = arguments[i] == null ? null : unwrapAliases(arguments[i]);
				changed |= unwrapped[i] != arguments[i];
			}
			return changed
					? JavaPsiFacade.getElementFactory(resolved.getProject()).createType(resolved, unwrapped)
					: type;
		}
		return type;
	}
}
