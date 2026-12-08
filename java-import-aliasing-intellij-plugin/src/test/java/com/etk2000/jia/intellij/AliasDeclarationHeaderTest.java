package com.etk2000.jia.intellij;

import com.intellij.psi.PsiClass;
import com.intellij.psi.PsiModifier;

import java.util.List;

public class AliasDeclarationHeaderTest extends AliasIdeTestBase {

	@Override
	protected void setUp() throws Exception {
		super.setUp();
		myFixture.addClass("package lib; public interface Run { void run(); }");
	}

	private PsiClass interfaceAliasHost() {
		return myFixture.addClass(
				"@com.etk2000.jia.Import(type = lib.Run.class, as = \"RAlias\")\n"
						+ "public class IHost {}\n");
	}

	public void testAliasSyntheticIsStatic() {
		PsiClass alias = addHost("    TAlias field;").findInnerClassByName("TAlias", false);
		assertTrue("the alias must be STATIC so it behaves like a top-level type",
				alias.hasModifierProperty(PsiModifier.STATIC));
	}

	public void testClassTargetAliasIsNotInterface() {
		PsiClass alias = addHost("    TAlias field;").findInnerClassByName("TAlias", false);
		assertFalse("an alias of a class target must be a class", alias.isInterface());
	}

	public void testInterfaceTargetAliasIsInterface() {
		PsiClass alias = interfaceAliasHost().findInnerClassByName("RAlias", false);
		assertTrue("an alias of an interface target must be modelled as an interface", alias.isInterface());
	}

	public void testInterfaceAliasHasNoMirroredConstructors() {
		PsiClass alias = interfaceAliasHost().findInnerClassByName("RAlias", false);
		assertEquals("an interface alias must not get a phantom mirrored constructor", 0, alias.getConstructors().length);
	}

	public void testExtendsAliasFromStaticNestedClassHasNoError() {
		List<String> errors = highlightErrors(demoSource("    static class Sub extends TAlias {}"));
		assertEquals("`extends TAlias` from a static nested class must not error: " + errors,
				List.of(), errors);
	}

	public void testImplementsInterfaceAliasHasNoError() {
		List<String> errors = highlightErrors(
				"@com.etk2000.jia.Import(type = lib.Run.class, as = \"RAlias\")\n"
						+ "public class Demo {\n"
						+ "    static class T implements RAlias {\n"
						+ "        @Override public void run() {}\n"
						+ "    }\n"
						+ "}\n");
		assertEquals("`implements RAlias` (interface target) plus the @Override must not error: " + errors,
				List.of(), errors);
	}

	public void testThrowsAliasHasNoError() {
		List<String> errors = highlightErrors(
				"@com.etk2000.jia.Import(type = java.io.IOException.class, as = \"JEx\")\n"
						+ "public class Demo {\n"
						+ "    void m() throws JEx {}\n"
						+ "}\n");
		assertEquals("`throws JEx` must not error: " + errors, List.of(), errors);
	}

	/**
	 * A consequence of modelling the alias as a nested class, not a filter bug: JLS 6.3 leaves a class's own
	 * member types out of scope in its own header, and plain javac reports the very same "cannot find symbol"
	 * for the hand-written equivalent ({@code class C extends Nested}). The javac plugin has no such problem —
	 * it rewrites the tree before attribution — so this is the one place the editor is stricter than the
	 * compiler, and there is no spelling that satisfies both ({@code extends C.TAlias} compiles under neither).
	 * Naming the alias from a nested class works; see {@link #testExtendsAliasFromStaticNestedClassHasNoError}.
	 * Should the model ever stop being a nested class, these flip red and should become clean-highlight tests.
	 */
	public void testExtendsAliasOnDeclaringClassIsUnresolved() {
		assertEquals(List.of("Cannot resolve symbol 'TAlias'"), highlightErrors(
				"@com.etk2000.jia.Import(type = lib.Target.class, as = \"TAlias\")\n"
						+ "public class Demo extends TAlias {}\n"));
	}

	public void testImplementsAliasOnDeclaringClassIsUnresolved() {
		assertEquals(List.of("Cannot resolve symbol 'RAlias'"), highlightErrors(
				"@com.etk2000.jia.Import(type = lib.Run.class, as = \"RAlias\")\n"
						+ "public class Demo implements RAlias { public void run() {} }\n"));
	}

	/** The unresolved name cascades: with the permits clause broken, the subclass is not listed either. */
	public void testPermitsAliasOnDeclaringClassIsUnresolved() {
		assertEquals(List.of("Cannot resolve symbol 'SAlias'", "'Sub' is not allowed in the sealed hierarchy"),
				highlightErrors(
				"@com.etk2000.jia.Import(type = Sub.class, as = \"SAlias\")\n"
						+ "sealed class Demo permits SAlias {}\n"
						+ "final class Sub extends Demo {}\n"));
	}
}
