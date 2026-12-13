package com.etk2000.jia.intellij;

import com.intellij.codeInsight.ExternalAnnotationsManager;
import com.intellij.lang.java.JavaLanguage;
import com.intellij.psi.JavaPsiFacade;
import com.intellij.psi.PsiAnnotation;
import com.intellij.psi.PsiClass;
import com.intellij.psi.PsiClassType;
import com.intellij.psi.PsiCompiledElement;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.psi.PsiElementFactory;
import com.intellij.psi.PsiManager;
import com.intellij.psi.PsiMethod;
import com.intellij.psi.PsiModifier;
import com.intellij.psi.PsiModifierListOwner;
import com.intellij.psi.PsiParameter;
import com.intellij.psi.PsiRecordComponent;
import com.intellij.psi.PsiSubstitutor;
import com.intellij.psi.PsiType;
import com.intellij.psi.PsiTypeParameter;
import com.intellij.psi.PsiTypeParameterListOwner;
import com.intellij.psi.augment.PsiAugmentProvider;
import com.intellij.psi.impl.light.LightMethodBuilder;
import com.intellij.psi.impl.light.LightModifierList;
import com.intellij.psi.impl.light.LightParameter;
import com.intellij.psi.impl.light.LightParameterListBuilder;
import com.intellij.psi.impl.light.LightPsiClassBuilder;
import com.intellij.psi.impl.light.LightTypeParameterBuilder;
import com.intellij.psi.util.CachedValueProvider;
import com.intellij.psi.util.CachedValuesManager;
import com.intellij.psi.util.PsiModificationTracker;
import com.intellij.psi.util.PsiUtil;
import com.intellij.util.ArrayUtil;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Injects a synthetic {@code Y extends X} inner class for each {@code @Import}, so the alias resolves in the
 * editor. It is a subclass rather than an identity; {@link AliasHighlightInfoFilter} hides where that shows.
 */
final class AliasAugmentProvider extends PsiAugmentProvider {

	@Override
	protected @NotNull <Psi extends PsiElement> List<Psi> getAugments(
			@NotNull PsiElement element,
			@NotNull Class<Psi> type,
			@Nullable String nameHint
	) {
		// @Import has SOURCE retention, so a compiled class can never declare an alias.
		if (type != PsiClass.class || !(element instanceof PsiClass host) || host instanceof LightPsiClassBuilder
				|| host instanceof PsiCompiledElement) {
			return Collections.emptyList();
		}
		List<Psi> result = new ArrayList<>();
		for (PsiClass alias : cachedAliases(host)) {
			if (nameHint == null || nameHint.equals(alias.getName())) {
				result.add(type.cast(alias));
			}
		}
		return result;
	}

	private @NotNull List<PsiClass> cachedAliases(@NotNull PsiClass host) {
		return CachedValuesManager.getCachedValue(host, () ->
				CachedValueProvider.Result.create(computeAliases(host), PsiModificationTracker.MODIFICATION_COUNT));
	}

	private @NotNull List<PsiClass> computeAliases(@NotNull PsiClass host) {
		List<PsiClass> aliases = new ArrayList<>();
		for (PsiAnnotation annotation : ImportAnnotations.importsOn(host)) {
			String alias = ImportAnnotations.aliasName(annotation);
			PsiClassType target = ImportAnnotations.targetType(annotation);
			if (alias != null && !alias.isEmpty() && target != null) {
				aliases.add(buildAlias(host, alias, target));
			}
		}
		return aliases;
	}

	private @NotNull PsiClass buildAlias(
			@NotNull PsiClass host,
			@NotNull String alias,
			@NotNull PsiClassType target
	) {
		PsiClass targetClass = target.resolve();
		AliasClass synthetic = new AliasClass(host, alias, targetClass);
		synthetic.setContainingClass(host);
		synthetic.setScope(host);
		synthetic.setOriginInfo("import-alias");
		synthetic.getModifierList().addModifier(PsiModifier.PUBLIC);
		synthetic.getModifierList().addModifier(PsiModifier.STATIC);
		PsiSubstitutor toAlias = mirrorTypeParametersAndExtends(synthetic, target, targetClass);
		if (targetClass != null && !targetClass.isInterface()) {
			mirrorConstructors(synthetic, alias, targetClass, toAlias);
		}
		return synthetic;
	}

	/** Returns the substitutor from the target's type parameters to the alias's own. */
	private @NotNull PsiSubstitutor mirrorTypeParametersAndExtends(
			@NotNull LightPsiClassBuilder synthetic,
			@NotNull PsiClassType target,
			@Nullable PsiClass targetClass
	) {
		if (targetClass == null || !targetClass.hasTypeParameters()) {
			synthetic.getExtendsList().addReference(target);
			return PsiSubstitutor.EMPTY;
		}
		PsiSubstitutor toAlias = copyTypeParameters(targetClass.getTypeParameters(), synthetic, PsiSubstitutor.EMPTY,
				synthetic.getTypeParameterList()::addParameter);
		PsiElementFactory factory = JavaPsiFacade.getElementFactory(synthetic.getProject());
		synthetic.getExtendsList().addReference(factory.createType(targetClass, toAlias));
		return toAlias;
	}

	/**
	 * Gives {@code owner} a copy of each of {@code originals}, named and bounded like it, and returns {@code base}
	 * extended to map each original to its copy. Bounds go through that substitutor, so one that names another
	 * type parameter ({@code <U extends T>}) names the copy.
	 */
	private static @NotNull PsiSubstitutor copyTypeParameters(
			PsiTypeParameter @NotNull [] originals,
			@NotNull PsiTypeParameterListOwner owner,
			@NotNull PsiSubstitutor base,
			@NotNull Consumer<PsiTypeParameter> add
	) {
		PsiElementFactory factory = JavaPsiFacade.getElementFactory(owner.getProject());
		LightTypeParameterBuilder[] copies = new LightTypeParameterBuilder[originals.length];
		PsiSubstitutor substitutor = base;
		for (int i = 0; i < originals.length; i++) {
			copies[i] = new LightTypeParameterBuilder(originals[i].getName(), owner, i);
			substitutor = substitutor.put(originals[i], factory.createType(copies[i]));
		}
		for (int i = 0; i < originals.length; i++) {
			for (PsiClassType bound : originals[i].getExtendsListTypes()) {
				copies[i].getExtendsList().addReference((PsiClassType) substitutor.substitute(bound));
			}
			add.accept(copies[i]);
		}
		return substitutor;
	}

	private void mirrorConstructors(
			@NotNull LightPsiClassBuilder synthetic,
			@NotNull String alias,
			@NotNull PsiClass target,
			@NotNull PsiSubstitutor toAlias
	) {
		PsiMethod[] constructors = target.getConstructors();
		if (constructors.length == 0) {
			synthetic.addMethod(constructor(synthetic, alias, target, PsiModifier.PUBLIC));
			return;
		}
		// The alias lives in the host's package, so a package-private constructor of a target elsewhere must not
		// become reachable through it.
		boolean samePackage = JavaPsiFacade.getInstance(target.getProject()).arePackagesTheSame(synthetic, target);
		for (PsiMethod constructor : constructors) {
			String access = PsiUtil.getAccessModifier(PsiUtil.getAccessLevel(constructor.getModifierList()));
			if (PsiModifier.PRIVATE.equals(access) || PsiModifier.PACKAGE_LOCAL.equals(access) && !samePackage) {
				continue;
			}
			LightMethodBuilder mirrored = constructor(synthetic, alias, constructor, access);
			PsiSubstitutor toMirrored = copyTypeParameters(constructor.getTypeParameters(), mirrored, toAlias,
					mirrored::addTypeParameter);
			for (PsiParameter parameter : constructor.getParameterList().getParameters()) {
				PsiType type = toMirrored.substitute(parameter.getType());
				mirrored.addParameter(new LightParameter(parameter.getName(), type, mirrored, JavaLanguage.INSTANCE,
						new MirroredAnnotations(parameter), parameter.isVarArgs()));
			}
			for (PsiClassType thrown : constructor.getThrowsList().getReferencedTypes()) {
				mirrored.addException((PsiClassType) toMirrored.substitute(thrown));
			}
			synthetic.addMethod(mirrored);
		}
	}

	private @NotNull LightMethodBuilder constructor(
			@NotNull LightPsiClassBuilder owner,
			@NotNull String alias,
			@NotNull PsiElement navigationTarget,
			@NotNull String access
	) {
		AliasConstructor constructor = new AliasConstructor(owner.getManager(), alias, navigationTarget);
		constructor.setConstructor(true);
		constructor.setContainingClass(owner);
		if (!PsiModifier.PACKAGE_LOCAL.equals(access)) {
			constructor.addModifier(access);
		}
		return constructor;
	}

	private static final class AliasClass extends LightPsiClassBuilder implements AliasedElement {
		private final @NotNull PsiElement host;
		private final @Nullable PsiElement target;

		AliasClass(@NotNull PsiElement context, @NotNull String name, @Nullable PsiElement target) {
			super(context, name);
			this.host = context;
			this.target = target;
		}

		@Override
		public @Nullable PsiElement getAliasTarget() {
			return target;
		}

		@Override
		public boolean isInterface() {
			return target instanceof PsiClass psiClass && psiClass.isInterface();
		}

		@Override
		public boolean isAnnotationType() {
			return target instanceof PsiClass psiClass && psiClass.isAnnotationType();
		}

		@Override
		public boolean isRecord() {
			return target instanceof PsiClass psiClass && psiClass.isRecord();
		}

		@Override
		public PsiRecordComponent @NotNull [] getRecordComponents() {
			return target instanceof PsiClass psiClass && psiClass.isRecord()
					? psiClass.getRecordComponents()
					: super.getRecordComponents();
		}

		@Override
		public PsiFile getContainingFile() {
			return host.getContainingFile();
		}

		@Override
		public @NotNull PsiElement getNavigationElement() {
			return target != null ? target : super.getNavigationElement();
		}

		@Override
		public boolean isEquivalentTo(PsiElement another) {
			if (this == another) {
				return true;
			}
			if (!(another instanceof AliasClass other)) {
				return false;
			}
			PsiManager manager = getManager();
			return Objects.equals(getName(), other.getName())
					&& manager.areElementsEquivalent(getContainingClass(), other.getContainingClass())
					&& manager.areElementsEquivalent(target, other.target);
		}
	}

	/**
	 * A target constructor's or parameter's annotations, including the external ones a library like the Android SDK
	 * ships outside its classes and keys by the target's own signature, such as the {@code @IntDef} lint checks
	 * arguments against.
	 */
	private static final class MirroredAnnotations extends LightModifierList {
		private final @NotNull PsiModifierListOwner source;

		MirroredAnnotations(@NotNull PsiModifierListOwner source) {
			super(source.getManager());
			this.source = source;
		}

		@Override
		public PsiAnnotation @NotNull [] getAnnotations() {
			PsiAnnotation[] external = ExternalAnnotationsManager.getInstance(source.getProject())
					.findExternalAnnotations(source);
			return ArrayUtil.mergeArrays(source.getAnnotations(), external, PsiAnnotation.ARRAY_FACTORY);
		}

		@Override
		public @Nullable PsiAnnotation findAnnotation(@NotNull String qualifiedName) {
			PsiAnnotation own = source.getAnnotation(qualifiedName);
			return own != null ? own : ExternalAnnotationsManager.getInstance(source.getProject())
					.findExternalAnnotation(source, qualifiedName);
		}
	}

	private static final class AliasConstructor extends LightMethodBuilder implements AliasedElement {
		private final @NotNull PsiElement target;

		AliasConstructor(@NotNull PsiManager manager, @NotNull String name, @NotNull PsiElement target) {
			super(manager, JavaLanguage.INSTANCE, name, new LightParameterListBuilder(manager, JavaLanguage.INSTANCE),
					target instanceof PsiMethod constructor ? new MirroredAnnotations(constructor) : new LightModifierList(manager));
			this.target = target;
		}

		@Override
		public @NotNull PsiElement getAliasTarget() {
			return target;
		}

		@Override
		public @NotNull PsiElement getNavigationElement() {
			return target;
		}

		@Override
		public PsiFile getContainingFile() {
			PsiClass owner = getContainingClass();
			return owner != null ? owner.getContainingFile() : super.getContainingFile();
		}

		@Override
		public boolean isEquivalentTo(PsiElement another) {
			if (this == another) {
				return true;
			}
			if (!(another instanceof AliasConstructor other)) {
				return false;
			}
			PsiManager manager = getManager();
			return manager.areElementsEquivalent(target, other.target)
					&& manager.areElementsEquivalent(getContainingClass(), other.getContainingClass());
		}
	}
}
