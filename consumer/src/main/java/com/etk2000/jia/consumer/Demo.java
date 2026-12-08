package com.etk2000.jia.consumer;

import com.etk2000.jia.Import;
import com.etk2000.jia.Imports;

import java.io.Serializable;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.function.Supplier;

@Import(type = java.util.Date.class, as = "JDate")
@Import(type = java.lang.Runnable.class, as = "JRun")
@Import(type = java.io.IOException.class, as = "JEx")
@Import(type = Demo.Circle.class, as = "CircleAlias")
public class Demo {
	private final JDate createdAt = new JDate(0);

	JDate now() {
		return new JDate();
	}

	long epochOf(JDate date) {
		return date.getTime();
	}

	Class<JDate> aliasClass() {
		return JDate.class;
	}

	long createdAtEpoch() {
		return createdAt.getTime();
	}

	String label() {
		return "JDate";
	}

	static class Timestamped extends JDate {
		Timestamped() {
			super(0L);
		}
	}

	static class Task implements JRun {
		@Override
		public void run() {
		}
	}

	void mayThrow(boolean fail) throws JEx {
		if (fail) {
			throw new JEx("boom");
		}
	}

	<T extends JDate> long timeOf(T t) {
		return t.getTime();
	}

	boolean isDate(Object o) {
		return o instanceof JDate;
	}

	long timeIfDate(Object o) {
		return o instanceof JDate d ? d.getTime() : -1L;
	}

	List<JDate> witness() {
		return Collections.<JDate>emptyList();
	}

	void multiCatch() {
		try {
			mayThrow(true);
		}
		catch (JEx | RuntimeException e) {
		}
	}

	Supplier<JDate> constructorRef() {
		return JDate::new;
	}

	Function<JDate, Long> unboundRef() {
		return JDate::getTime;
	}

	IntFunction<JDate[]> arrayCtorRef() {
		return JDate[]::new;
	}

	Serializable asSerializable(Object o) {
		return (JDate & Serializable) o;
	}

	static sealed class Shape permits CircleAlias {
	}

	static final class Circle extends Shape {
	}

	// @Import is @Repeatable, so a declaration using the repeated form cannot also carry the container; hence
	// a nested type for the brace-less spelling Java allows a single-element array value.
	@Imports(@Import(type = java.util.Date.class, as = "BDate"))
	static class BracelessContainer {
		BDate stamp() {
			return new BDate(0L);
		}
	}

	// Only declaration-position annotations appear here: a leading @Nullable binds to the declaration, so
	// the alias still rewrites. The forms that would land a type-use annotation before the rewritten
	// qualified target (a @Target(TYPE_USE)-only annotation, or any annotation in a non-declaration
	// position) don't compile.

	@Nullable
	JDate nullableField;

	long nullableParam(@Nullable JDate date) {
		return date == null ? -1L : date.getTime();
	}

	@Nullable
	JDate nullableReturn() {
		return null;
	}

	@Nullable
	JDate[] nullableArray() {
		return new JDate[0];
	}

	// A type-use annotation on a qualified type must sit on the SIMPLE name, after the package. That is the
	// form a correct rewrite of @Nullable JDate would emit, legal even for a @Target(TYPE_USE)-only annotation.
	java.util.@Nullable Date weirdButValidPlacement;
}