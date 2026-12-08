package com.etk2000.jia.javac;

import static com.etk2000.jia.javac.AliasFixture.BOX;
import static com.etk2000.jia.javac.AliasFixture.POINT;
import static com.etk2000.jia.javac.AliasFixture.alias;
import static com.etk2000.jia.javac.AliasFixture.invoke;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;

import org.junit.jupiter.api.Test;

class AliasRecordPatternTest {

	private static final Map<String, String> RECORDS = Map.of("pkg.Point", POINT, "pkg.Box", BOX);

	private static final String RP = alias("RP", "pkg.Point");
	private static final String BX = alias("BX", "pkg.Box");

	@Test
	void deconstructionPatternIsRewritten() throws Exception {
		AliasCompiler.Result result = compile(RP,
				"public boolean m() { Object o = new RP(1, 2); return o instanceof RP(int x, int y) && x == 1 && y == 2; }");
		assertTrue(result.success(), result::errors);
		assertEquals(true, invoke(result, "m"));
	}

	@Test
	void nestedDeconstructionPatternIsRewritten() throws Exception {
		AliasCompiler.Result result = compile(RP + "\n" + BX,
				"public boolean m() { Object o = new BX(new RP(3, 4)); return o instanceof BX(RP(int x, int y)) && x == 3 && y == 4; }");
		assertTrue(result.success(), result::errors);
		assertEquals(true, invoke(result, "m"));
	}

	@Test
	void aliasTypedComponentBindingIsRewritten() throws Exception {
		AliasCompiler.Result result = compile(RP + "\n" + BX,
				"public boolean m() { Object o = new BX(new RP(5, 6)); return o instanceof BX(RP p) && p.x() == 5 && p.y() == 6; }");
		assertTrue(result.success(), result::errors);
		assertEquals(true, invoke(result, "m"));
	}

	@Test
	void deconstructionPatternInSwitchIsRewritten() throws Exception {
		AliasCompiler.Result result = compile(RP,
				"public int m() { Object o = new RP(7, 8); return switch (o) { case RP(int x, int y) -> x + y; default -> -1; }; }");
		assertTrue(result.success(), result::errors);
		assertEquals(15, invoke(result, "m"));
	}

	@Test
	void deconstructionPatternWithVarComponentsIsRewritten() throws Exception {
		AliasCompiler.Result result = compile(RP,
				"public boolean m() { Object o = new RP(9, 9); return o instanceof RP(var x, var y) && x == 9 && y == 9; }");
		assertTrue(result.success(), result::errors);
		assertEquals(true, invoke(result, "m"));
	}

	private static AliasCompiler.Result compile(String header, String body) {
		return AliasFixture.compile(header, body, RECORDS);
	}
}
