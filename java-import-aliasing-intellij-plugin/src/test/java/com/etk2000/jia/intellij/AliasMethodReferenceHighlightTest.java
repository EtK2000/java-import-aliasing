package com.etk2000.jia.intellij;

import java.util.List;

/**
 * An unbound reference {@code Alias::method} feeds the receiver in as the functional interface's first
 * argument, which the alias-as-subclass model rejects — reported as a static-context error. javac accepts it
 * (the alias is rewritten to its target first), so the editor must not flag it, while a genuinely wrong
 * receiver or method — which the platform reports with the very same message — still has to.
 */
public class AliasMethodReferenceHighlightTest extends AliasIdeTestBase {

	public void testUnboundInstanceMethodReferenceNotFlagged() {
		List<String> errors = highlightErrors(
				demoSource("    java.util.function.Function<lib.Target, Long> f = TAlias::tick;"));
		assertEquals("`Function<Target, Long> = TAlias::tick` compiles, so it must not be flagged: " + errors,
				List.of(), errors);
	}

	public void testUnrelatedReceiverStillFlagged() {
		List<String> errors = highlightErrors(
				demoSource("    java.util.function.Function<String, Long> f = TAlias::tick;"));
		assertFalse("a String receiver is a real error even after unwrapping the alias: " + errors, errors.isEmpty());
	}

	public void testUnknownMethodStillFlagged() {
		List<String> errors = highlightErrors(
				demoSource("    java.util.function.Function<lib.Target, Long> f = TAlias::noSuchMethod;"));
		assertFalse("a method the target does not have is a real error: " + errors, errors.isEmpty());
	}

	public void testArityMismatchStillFlagged() {
		List<String> errors = highlightErrors(
				demoSource("    java.util.function.BiFunction<lib.Target, String, Long> f = TAlias::tick;"));
		assertFalse("tick() takes no arguments, so the extra parameter is a real error: " + errors, errors.isEmpty());
	}

	public void testUnboundReferenceOnTargetNotFlagged() {
		List<String> errors = highlightErrors(
				"public class Demo {\n"
						+ "    java.util.function.Function<lib.Target, Long> f = lib.Target::tick;\n"
						+ "}\n");
		assertEquals("the alias-free form must stay clean: " + errors, List.of(), errors);
	}

	public void testConstructorReferenceNotFlagged() {
		List<String> errors = highlightErrors(
				demoSource("    java.util.function.Supplier<lib.Target> f = TAlias::new;"));
		assertEquals("`Supplier<Target> = TAlias::new` must not be flagged: " + errors, List.of(), errors);
	}

	public void testBoundReferenceOnAliasVariableNotFlagged() {
		List<String> errors = highlightErrors(
				demoSource("    java.util.function.LongSupplier g(TAlias d) { return d::tick; }"));
		assertEquals("a receiver that is a value, not a type, must not be flagged: " + errors, List.of(), errors);
	}

	public void testTwoAliasesOfSameTargetNotFlagged() {
		List<String> errors = highlightErrors(
				"@com.etk2000.jia.Import(type = lib.Target.class, as = \"TAlias\")\n"
						+ "@com.etk2000.jia.Import(type = lib.Target.class, as = \"UAlias\")\n"
						+ "public class Demo {\n"
						+ "    java.util.function.Function<UAlias, Long> f = TAlias::tick;\n"
						+ "}\n");
		assertEquals("two aliases of one target are interchangeable after unwrapping: " + errors,
				List.of(), errors);
	}
}
