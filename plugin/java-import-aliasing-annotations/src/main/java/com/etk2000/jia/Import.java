package com.etk2000.jia;

import java.lang.annotation.ElementType;
import java.lang.annotation.Repeatable;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Declares a type alias visible inside the annotated type and its nested types; a nested {@code @Import}
 * reusing the same {@link #as()} overrides it. Every type-position use of {@link #as()} is rewritten to
 * {@link #type()} at compile time, so nothing from this annotation reaches your bytecode.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.SOURCE)
@Repeatable(Imports.class)
public @interface Import {
	Class<?> type();

	String as();
}