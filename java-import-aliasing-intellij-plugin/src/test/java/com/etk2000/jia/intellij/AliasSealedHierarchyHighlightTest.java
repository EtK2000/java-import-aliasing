package com.etk2000.jia.intellij;

import java.util.List;

/**
 * {@code permits Alias} means {@code permits Target}, but the alias-as-subclass model leaves the platform
 * seeing neither a direct subclass in the permits clause nor a listed one at the subclass, so it reports at
 * both ends. javac accepts the code, so neither may be flagged — while a target that genuinely is not a
 * subclass still must be.
 */
public class AliasSealedHierarchyHighlightTest extends AliasIdeTestBase {

	public void testPermitsAliasOfDirectSubclassNotFlagged() {
		List<String> errors = highlightErrors(
				"@com.etk2000.jia.Import(type = Demo.Sub.class, as = \"SAlias\")\n"
						+ "public class Demo {\n"
						+ "    sealed static class Base permits SAlias {}\n"
						+ "    static final class Sub extends Base {}\n"
						+ "}\n");
		assertEquals("`permits SAlias` and `Sub extends Base` both compile, so neither may be flagged: " + errors,
				List.of(), errors);
	}

	public void testSealedInterfacePermitsAliasNotFlagged() {
		List<String> errors = highlightErrors(
				"@com.etk2000.jia.Import(type = Demo.Impl.class, as = \"IAlias\")\n"
						+ "public class Demo {\n"
						+ "    sealed interface Base permits IAlias {}\n"
						+ "    static final class Impl implements Base {}\n"
						+ "}\n");
		assertEquals("a sealed interface permitting an alias must not be flagged: " + errors, List.of(), errors);
	}

	public void testPermitsAliasOfUnrelatedClassStillFlagged() {
		List<String> errors = highlightErrors(
				"@com.etk2000.jia.Import(type = lib.Other.class, as = \"OAlias\")\n"
						+ "public class Demo {\n"
						+ "    sealed static class Base permits OAlias {}\n"
						+ "    static final class Sub extends Base {}\n"
						+ "}\n");
		assertFalse("lib.Other does not extend Base, so this stays a real error: " + errors, errors.isEmpty());
	}

	public void testPermitsRealSubclassNotFlagged() {
		List<String> errors = highlightErrors(
				"public class Demo {\n"
						+ "    sealed static class Base permits Sub {}\n"
						+ "    static final class Sub extends Base {}\n"
						+ "}\n");
		assertEquals("the alias-free form must stay clean: " + errors, List.of(), errors);
	}

	public void testPermitsNonSubclassWithoutAliasStillFlagged() {
		List<String> errors = highlightErrors(
				"public class Demo {\n"
						+ "    sealed static class Base permits Other {}\n"
						+ "    static final class Other {}\n"
						+ "}\n");
		assertFalse("no alias involved: a real sealed-hierarchy error must survive: " + errors, errors.isEmpty());
	}
}
