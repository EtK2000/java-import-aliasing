package com.etk2000.jia.consumer.manual;

import com.etk2000.jia.Import;

import java.util.List;

/**
 * Manual IDE check for alias-aware parameter info (⌘P / Ctrl-P). Open in the sandbox
 * ({@code ./gradlew runIntellijPlugin}), put the caret inside each call's parens, and invoke it: the signature should
 * read {@code Date}, never {@code JDate}, both where the callee declares the alias and where a generic argument is
 * inferred from an alias-typed argument (so {@code List.of(new JDate())} reads {@code Date e1} even though {@code List}
 * declares no alias).
 */
@Import(type = java.util.Date.class, as = "JDate")

@SuppressWarnings("unused")
public class ParameterInfoSamples {

	record Snapshot(JDate at) {
	}

	void cases() {
		// 1. single alias parameter → "Date date"
		epochOf(null);

		// 2. alias param before a plain one; caret on the 2nd arg → the "int days" highlight must stay put
		//    even though rewriting JDate→Date shortens the text before it
		between(null, 0);

		// 3. alias param after a plain one; caret on the 2nd arg → "Date end"
		offsetBy(0, null);

		// 4. declared generic → "List<Date> dates"
		firstOf(null);

		// 5. array → "Date[] dates"
		earliest(null);

		// 6. two overloads, one alias-typed → ⌘P again to cycle; the alias overload reads "Date date"
		ambiguous(null);

		// 7. constructor with an alias parameter → "Snapshot(Date at)"
		new Snapshot(null);

		// 8. inferred generic: List's own signature has no alias, but the element type is inferred from the
		//    argument, so the candidates read "Date e1", "? super Date e1, ...", not "JDate ..."
		List.of(new JDate());

		// control: an alias-free method, nothing in its signature to rewrite
		plain(0, "x");
	}

	long ambiguous(int n) {
		return n;
	}

	long ambiguous(JDate date) {
		return date.getTime();
	}

	long between(JDate start, int days) {
		return start.getTime() + days;
	}

	long epochOf(JDate date) {
		return date.getTime();
	}

	JDate earliest(JDate[] dates) {
		return dates[0];
	}

	JDate firstOf(List<JDate> dates) {
		return dates.getFirst();
	}

	long offsetBy(int days, JDate end) {
		return end.getTime() - days;
	}

	long plain(int a, String b) {
		return a + b.length();
	}
}