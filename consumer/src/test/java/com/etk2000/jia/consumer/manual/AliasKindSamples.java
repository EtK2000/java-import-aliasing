package com.etk2000.jia.consumer.manual;

import com.etk2000.jia.Import;
import com.etk2000.jia.Imports;
import com.etk2000.jia.consumer.Demo;
import com.etk2000.jia.consumer.manual.util.Coord;

import java.io.Serializable;
import java.util.function.Function;
import java.util.function.Supplier;

/** Companion compile-proof to {@link Demo} for alias target kinds and member-access forms. */
@Import(type = com.etk2000.jia.consumer.manual.util.Hue.class, as = "Color")
@Import(type = com.etk2000.jia.consumer.manual.util.Marker.class, as = "Tag")

@Import(type = java.lang.Integer.class, as = "Int")
@Import(type = java.util.ArrayList.class, as = "AList")
@Import(type = java.util.Map.Entry.class, as = "Pair")

// proves an imported type can be aliased, not just an FQN
@Import(type = Coord.class, as = "Pt")

@SuppressWarnings("unused")
public class AliasKindSamples {

	AList<String> names = new AList<>();

	int parsed = Int.parseInt("42");
	int max = Int.MAX_VALUE;

	Color favorite = Color.GREEN;

	@Tag
	int tagged;

	Pair<String, String> entry;

	Pt origin() {
		return new Pt(0, 0);
	}

	boolean onDiagonal(Object o) {
		return o instanceof Pt(int x, int y) && x == y;
	}

	Function<String, Integer> parse = Int::valueOf;

	Supplier<AList<String>> fresh = AList::new;

	Serializable serializableList(Object o) {
		return (AList & Serializable) o;
	}

	/** Legal for a single entry, and read by both the plugin and the IDE. */
	@Imports(@Import(type = java.util.ArrayDeque.class, as = "Deque"))
	static class BracelessContainer {
		Deque<String> pending = new Deque<>();
	}
}