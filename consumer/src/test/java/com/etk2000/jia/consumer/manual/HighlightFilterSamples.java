package com.etk2000.jia.consumer.manual;

import com.etk2000.jia.Import;
import com.etk2000.jia.consumer.manual.util.Box;
import com.etk2000.jia.consumer.manual.util.Coord;

import java.util.Date;
import java.util.function.Function;

/**
 * Manual IDE check for the {@code AliasHighlightInfoFilter}: open in the sandbox
 * ({@code ./gradlew runIntellijPlugin}) and confirm NOTHING here is red or yellow. Every line compiles, so any
 * highlight means the filter has regressed; it suppresses the "incompatible types" error the alias-is-a-subclass
 * model would otherwise raise.
 *
 * <p>The method reference and sealed cases come from the same model: {@code JDate::getTime} feeds the receiver in
 * as the functional interface's first argument, which a subclass is too narrow to accept, and a {@code permits}
 * clause naming an alias sees neither a direct subclass nor a listed one.
 *
 * <p>The record cases are the subtle ones: the IDE platform forces a record alias's superclass to
 * {@code java.lang.Record}, so it is not a subtype of its target in the type model, yet assigning it to the target and
 * matching it in a nested deconstruction must still read clean. The latter also has to survive the constant-conditions
 * inspection that would otherwise call the {@code instanceof} "always false".
 */
@Import(type = Coord.class, as = "Pt")
@Import(type = Box.class, as = "BX")

@Import(type = Date.class, as = "JDate")

@Import(type = HighlightFilterSamples.Leaf.class, as = "LeafAlias")

@SuppressWarnings("unused")
public class HighlightFilterSamples {

	Date aliasToTarget(JDate d) {
		return d;
	}

	JDate targetToAlias(Date d) {
		return d;
	}

	Class<Date> classLiteral() {
		return JDate.class;
	}

	Coord recordAliasToTarget(Pt p) {
		return p;
	}

	boolean nestedRecordPattern(Object o) {
		return o instanceof BX(Pt(int x, int y)) && x == y;
	}

	Function<Date, Long> unboundMethodReference() {
		return JDate::getTime;
	}

	static sealed class Root permits LeafAlias {}

	static final class Leaf extends Root {}
}