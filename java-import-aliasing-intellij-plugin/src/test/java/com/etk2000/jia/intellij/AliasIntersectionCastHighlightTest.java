package com.etk2000.jia.intellij;

import java.util.List;

/**
 * An intersection cast naming an alias, {@code (Alias & Serializable) o}. Unlike the method-reference and
 * {@code permits} positions this needs no suppression, because a subclass satisfies an intersection wherever
 * its target does. These pin that it really is clean, so a change to the model cannot quietly break it.
 */
public class AliasIntersectionCastHighlightTest extends AliasIdeTestBase {

	public void testIntersectionCastWithAliasNotFlagged() {
		assertEquals(List.of(), highlightErrors(
				demoSource("    java.io.Serializable m(Object o) { return (TAlias & java.io.Serializable) o; }")));
	}

	public void testIntersectionBoundWithAliasNotFlagged() {
		assertEquals(List.of(), highlightErrors(
				demoSource("    static class Holder<T extends TAlias & java.io.Serializable> { T t; }")));
	}

	/**
	 * Only the first element of an intersection may be a class, so an alias followed by one is a real error —
	 * {@code (Alias & CharSequence)} by contrast is valid, since a subclass of a non-final target may add the
	 * interface.
	 */
	public void testClassInNonFirstIntersectionPositionStillFlagged() {
		assertFalse("a class after the first intersection element is a real error",
				highlightErrors(
						demoSource("    Object m(Object o) { return (TAlias & String) o; }")).isEmpty());
	}

	public void testIntersectionCastAddingAnInterfaceNotFlagged() {
		assertEquals(List.of(), highlightErrors(
				demoSource("    Object m(Object o) { return (TAlias & java.lang.CharSequence) o; }")));
	}
}
