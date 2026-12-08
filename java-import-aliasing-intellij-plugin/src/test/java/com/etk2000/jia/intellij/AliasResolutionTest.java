package com.etk2000.jia.intellij;

import com.intellij.psi.PsiArrayType;
import com.intellij.psi.PsiClass;
import com.intellij.psi.PsiClassObjectAccessExpression;
import com.intellij.psi.PsiClassType;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiJavaCodeReferenceElement;
import com.intellij.psi.PsiLocalVariable;
import com.intellij.psi.PsiMethod;
import com.intellij.psi.PsiMethodCallExpression;
import com.intellij.psi.PsiParameter;
import com.intellij.psi.PsiType;
import com.intellij.psi.PsiTypeCastExpression;
import com.intellij.psi.util.PsiTreeUtil;
import com.intellij.psi.util.PsiTypesUtil;

import java.util.List;
import java.util.Map;

public class AliasResolutionTest extends AliasIdeTestBase {

	private static PsiClass classOf(PsiType type) {
		PsiType element = type instanceof PsiArrayType ? ((PsiArrayType) type).getComponentType() : type;
		return PsiTypesUtil.getPsiClass(element);
	}

	private void assertIsTAlias(PsiClass alias) {
		assertNotNull("alias did not resolve", alias);
		assertEquals("TAlias", alias.getName());
		PsiClass superClass = alias.getSuperClass();
		assertNotNull("alias should extend its target", superClass);
		assertEquals("lib.Target", superClass.getQualifiedName());
	}

	public void testFieldType() {
		PsiClass host = addHost("    TAlias field;");
		assertIsTAlias(classOf(field(host, "field").getType()));
	}

	public void testReturnType() {
		PsiClass host = addHost("    TAlias make() { return null; }");
		assertIsTAlias(classOf(host.findMethodsByName("make", false)[0].getReturnType()));
	}

	public void testLocalVariableType() {
		PsiClass host = addHost("    void use() { TAlias x = null; }");
		PsiLocalVariable local = PsiTreeUtil.findChildOfType(host, PsiLocalVariable.class);
		assertNotNull(local);
		assertIsTAlias(classOf(local.getType()));
	}

	public void testGenericTypeArgument() {
		PsiClass host = addHost("    java.util.List<TAlias> list;");
		PsiType argument = ((PsiClassType) field(host, "list").getType()).getParameters()[0];
		assertIsTAlias(classOf(argument));
	}

	public void testArrayType() {
		PsiClass host = addHost("    TAlias[] array;");
		assertIsTAlias(classOf(field(host, "array").getType()));
	}

	public void testCastExpression() {
		PsiClass host = addHost("    Object o;\n    Object j = (TAlias) o;");
		PsiTypeCastExpression cast = PsiTreeUtil.findChildOfType(host, PsiTypeCastExpression.class);
		assertNotNull(cast);
		assertIsTAlias(classOf(cast.getCastType().getType()));
	}

	public void testClassLiteralType() {
		PsiClass host = addHost("    Class<?> c = TAlias.class;");
		PsiClassObjectAccessExpression literal =
				assertInstanceOf(field(host, "c").getInitializer(), PsiClassObjectAccessExpression.class);
		PsiJavaCodeReferenceElement reference = literal.getOperand().getInnermostComponentReferenceElement();
		assertNotNull("class literal has a type reference", reference);
		assertIsTAlias(assertInstanceOf(reference.resolve(), PsiClass.class));
		assertEquals("java.lang.Class<TAlias>", literal.getType().getCanonicalText());
	}

	public void testInheritedMemberResolves() {
		PsiClass host = addHost("    long epoch(TAlias d) { return d.tick(); }");
		PsiMethodCallExpression call = PsiTreeUtil.findChildOfType(host, PsiMethodCallExpression.class);
		assertNotNull(call);
		PsiMethod method = call.resolveMethod();
		assertNotNull("d.tick() did not resolve", method);
		assertEquals("tick", method.getName());
		assertEquals("lib.Target", method.getContainingClass().getQualifiedName());
	}

	public void testConstructorsMirrorTargetExactly() {
		PsiClass host = addHost("    TAlias field;");
		PsiMethod[] constructors = host.findInnerClassByName("TAlias", false).getConstructors();
		assertEquals(2, constructors.length);
		boolean noArg = false;
		boolean longArg = false;
		for (PsiMethod constructor : constructors) {
			assertTrue(constructor.isConstructor());
			PsiParameter[] parameters = constructor.getParameterList().getParameters();
			if (parameters.length == 0) {
				noArg = true;
			}
			else if (parameters.length == 1 && "long".equals(parameters[0].getType().getCanonicalText())) {
				longArg = true;
			}
		}
		assertTrue("mirrored no-arg constructor", noArg);
		assertTrue("mirrored (long) constructor", longArg);
	}

	public void testImplicitDefaultConstructorForCtorlessTarget() {
		PsiClass host = myFixture.addClass(
				"@com.etk2000.jia.Import(type = lib.NoCtor.class, as = \"NAlias\")\n"
						+ "public class Host2 { NAlias field; }");
		PsiMethod[] constructors = host.findInnerClassByName("NAlias", false).getConstructors();
		assertEquals(1, constructors.length);
		assertEquals(0, constructors[0].getParameterList().getParametersCount());
	}

	public void testSyntheticElementsHaveContainingFile() {
		PsiClass alias = addHost("    TAlias field;").findInnerClassByName("TAlias", false);
		assertNotNull("alias class must have a containing file", alias.getContainingFile());
		PsiMethod[] constructors = alias.getConstructors();
		assertTrue("target has mirrored constructors to check", constructors.length > 0);
		for (PsiMethod constructor : constructors) {
			assertNotNull("mirrored constructor must have a containing file", constructor.getContainingFile());
		}
	}

	public void testResolvesToSyntheticSubclassOfTarget() {
		PsiClass host = addHost("    TAlias field;");
		assertIsTAlias(classOf(field(host, "field").getType()));
	}

	public void testFindInnerClassByName() {
		PsiClass host = addHost("    TAlias field;");
		assertIsTAlias(host.findInnerClassByName("TAlias", false));
	}

	public void testAliasScopedToDeclaringClass() {
		PsiClass host = myFixture.addClass("public class NoImport { TAlias field; }");
		assertNull("alias must not resolve outside its declaring class", classOf(field(host, "field").getType()));
	}

	public void testNestedClassInheritsAlias() {
		PsiClass host = addHost("    class Inner { TAlias field; }");
		PsiClass inner = host.findInnerClassByName("Inner", false);
		assertNotNull(inner);
		assertIsTAlias(classOf(field(inner, "field").getType()));
	}

	public void testInnerAliasShadowsOuter() {
		PsiClass host = myFixture.addClass(
				"@com.etk2000.jia.Import(type = lib.Target.class, as = \"TAlias\")\n"
						+ "public class Host3 {\n"
						+ "    @com.etk2000.jia.Import(type = lib.Other.class, as = \"TAlias\")\n"
						+ "    class Inner {}\n"
						+ "}\n");
		assertEquals("lib.Target", host.findInnerClassByName("TAlias", false).getSuperClass().getQualifiedName());
		PsiClass inner = host.findInnerClassByName("Inner", false);
		assertNotNull(inner);
		assertEquals("lib.Other", inner.findInnerClassByName("TAlias", false).getSuperClass().getQualifiedName());
	}

	public void testTwoDirectImports() {
		PsiClass host = myFixture.addClass(
				"@com.etk2000.jia.Import(type = lib.Target.class, as = \"TAlias\")\n"
						+ "@com.etk2000.jia.Import(type = lib.Other.class, as = \"OAlias\")\n"
						+ "public class Multi {}\n");
		assertEquals("lib.Target", host.findInnerClassByName("TAlias", false).getSuperClass().getQualifiedName());
		assertEquals("lib.Other", host.findInnerClassByName("OAlias", false).getSuperClass().getQualifiedName());
	}

	public void testImportsContainer() {
		PsiClass host = myFixture.addClass(
				"@com.etk2000.jia.Imports({\n"
						+ "    @com.etk2000.jia.Import(type = lib.Target.class, as = \"TAlias\"),\n"
						+ "    @com.etk2000.jia.Import(type = lib.Other.class, as = \"OAlias\")\n"
						+ "})\n"
						+ "public class Container {}\n");
		assertEquals("lib.Target", host.findInnerClassByName("TAlias", false).getSuperClass().getQualifiedName());
		assertEquals("lib.Other", host.findInnerClassByName("OAlias", false).getSuperClass().getQualifiedName());
	}

	/**
	 * Java lets a single-element array value drop its braces, so {@code @Imports} has two legal spellings and
	 * the provider reads both.
	 */
	public void testBracelessImportsContainer() {
		PsiClass host = myFixture.addClass(
				"@com.etk2000.jia.Imports(@com.etk2000.jia.Import(type = lib.Target.class, as = \"TAlias\"))\n"
						+ "public class Braceless {}\n");
		assertEquals("lib.Target", host.findInnerClassByName("TAlias", false).getSuperClass().getQualifiedName());
	}

	public void testBracelessImportsContainerResolvesInEditor() {
		assertEquals(List.of(), highlightErrors(
				"@com.etk2000.jia.Imports(@com.etk2000.jia.Import(type = lib.Target.class, as = \"TAlias\"))\n"
						+ "public class Demo {\n"
						+ "    TAlias field;\n"
						+ "    long m() { return field.tick(); }\n"
						+ "}\n"));
	}

	public void testTargetNamedThroughImportRatherThanQualified() {
		PsiClass host = myFixture.addClass(
				"import lib.Target;\n"
						+ "@com.etk2000.jia.Import(type = Target.class, as = \"TAlias\")\n"
						+ "public class Imported {\n"
						+ "    TAlias field;\n"
						+ "}\n");
		assertIsTAlias(classOf(field(host, "field").getType()));
	}

	public void testSubclassNotIdentitySemantics() {
		PsiClass host = addHost("    TAlias field;");
		PsiClass alias = host.findInnerClassByName("TAlias", false);
		PsiClass target = myFixture.findClass("lib.Target");
		PsiType aliasType = type(alias);
		PsiType targetType = type(target);
		assertTrue("alias should be assignable to target (is-a)", targetType.isAssignableFrom(aliasType));
		assertFalse("target must NOT be assignable to alias (not identity)", aliasType.isAssignableFrom(targetType));
	}

	public void testOnlyDeclaredAliasesAreInjected() {
		PsiClass host = addHost("    String s = \"TAlias\";\n    int notAType = 0;");
		assertEquals(1, host.getInnerClasses().length);
		assertEquals("TAlias", host.getInnerClasses()[0].getName());
	}

	public void testAliasReferenceNavigatesToTarget() {
		PsiClass host = addHost("    TAlias field;");
		PsiJavaCodeReferenceElement reference =
				field(host, "field").getTypeElement().getInnermostComponentReferenceElement();
		assertNotNull("field type has a reference element", reference);
		PsiElement resolved = reference.resolve();
		assertIsTAlias(assertInstanceOf(resolved, PsiClass.class));
		PsiElement navigation = resolved.getNavigationElement();
		assertNotSame("must navigate to the target, not the synthetic light class", resolved, navigation);
		assertEquals("lib.Target", assertInstanceOf(navigation, PsiClass.class).getQualifiedName());
	}

	public void testMirroredConstructorNavigatesToTargetConstructor() {
		PsiClass host = addHost("    TAlias field;");
		PsiMethod[] constructors = host.findInnerClassByName("TAlias", false).getConstructors();
		assertEquals(2, constructors.length);
		for (PsiMethod constructor : constructors) {
			PsiMethod navigation = assertInstanceOf(constructor.getNavigationElement(), PsiMethod.class);
			assertTrue("navigates to a constructor", navigation.isConstructor());
			assertEquals("lib.Target", navigation.getContainingClass().getQualifiedName());
			assertEquals(constructor.getParameterList().getParametersCount(),
					navigation.getParameterList().getParametersCount());
		}
	}

	public void testDefaultConstructorNavigatesToTargetClass() {
		PsiClass host = myFixture.addClass(
				"@com.etk2000.jia.Import(type = lib.NoCtor.class, as = \"NAlias\")\n"
						+ "public class Host5 { NAlias field; }");
		PsiMethod constructor = host.findInnerClassByName("NAlias", false).getConstructors()[0];
		PsiClass navigation = assertInstanceOf(constructor.getNavigationElement(), PsiClass.class);
		assertEquals("lib.NoCtor", navigation.getQualifiedName());
	}

	public void testInScopeAliasesFindsDeclaredAlias() {
		PsiClass host = addHost("    TAlias field;");
		PsiClass target = AliasScope.inScopeAliases(field(host, "field")).get("TAlias");
		assertNotNull("the declared alias must be in scope", target);
		assertEquals("lib.Target", target.getQualifiedName());
	}

	public void testInScopeAliasesEmptyForClassWithoutImport() {
		PsiClass plain = myFixture.addClass("public class Plain { long value; }");
		assertTrue("a class without @Import has no aliases in scope", AliasScope.inScopeAliases(plain).isEmpty());
	}

	public void testInScopeAliasNamesIncludesHostQualifiedForm() {
		PsiClass host = addHost("    TAlias field;");
		Map<String, String> names = AliasScope.inScopeAliasNames(field(host, "field"));
		assertEquals("bare alias maps to the target simple name", "Target", names.get("TAlias"));
		assertEquals("the host-qualified form maps to the same target", "Target", names.get("Host.TAlias"));
	}

	public void testFieldNamedLikeAliasWinsAsQualifier() {
		assertEquals(List.of(), highlightErrors(demoSource(
				"    TAlias TAlias = new TAlias();\n    long m() { return TAlias.tick(); }")));
	}

	public void testTypeParameterHidesAlias() {
		assertEquals(List.of(), highlightErrors(demoSource(
				"    <TAlias> TAlias id(TAlias x) { return x; }\n    String s = id(\"a\");")));
	}

	public void testForeignImportAnnotationDeclaresNoAlias() {
		myFixture.addClass("package other; public @interface Import { Class<?> type(); String as(); }");
		List<String> errors = highlightErrors("@other.Import(type = lib.Target.class, as = \"TAlias\")\n"
				+ "public class Demo { TAlias t; }\n");
		assertEquals(List.of("Cannot resolve symbol 'TAlias'"), errors);
	}
}
