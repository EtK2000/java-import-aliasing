package com.etk2000.jia.consumer.manual;

import com.etk2000.jia.Import;

import java.util.List;

/**
 * Manual IDE check for alias-aware type inlay hints (Settings → Editor → Inlay Hints → Java → Types). Open in the
 * sandbox ({@code ./gradlew runIntellijPlugin}); every hint should read {@code Date}, never {@code JDate}. All three
 * providers render: implicit {@code var} (cases 1-3), lambda parameter (4), method chains (5).
 *
 * <p>An implicit {@code var} hint appears only when the initializer's type is NOT already obvious:
 * {@code var d = firstOf(...)} gets one, {@code var d = new JDate()} does not. Method-chain hints need "Method chains"
 * enabled and the chain split across lines.
 *
 * <p>Prototype caveat: each alias-aware hint renders ALONGSIDE its built-in counterpart, so where the built-in type
 * hint is on you'll see BOTH ({@code : Date} next to {@code : JDate}); turn the built-in off (the plugin offers a
 * one-click notification) to see only the rewritten one.
 */
@Import(type = java.util.Date.class, as = "JDate")

@SuppressWarnings("unused")
public class InlayHintSamples {

	void cases() {
		// 1. implicit var type from a method call → ": Date"
		var one = firstOf(null);

		// 2. implicit var type, inferred generic → ": List<Date>"
		var many = List.of(new JDate());

		// 3. implicit var type, inferred array → ": Date[]"
		var array = allDates();

		// 4. lambda parameter type → "Date date"
		many.forEach(date -> {
		});

		// 5. method-chain result types → "Stream<Date>", "Optional<Date>" (plus a "Date x" lambda hint on filter)
		many.stream()
				.filter(x -> true)
				.findFirst()
				.orElse(null);
	}

	JDate firstOf(List<JDate> dates) {
		return dates.getFirst();
	}

	JDate[] allDates() {
		return new JDate[0];
	}
}