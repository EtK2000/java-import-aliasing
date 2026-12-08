package com.etk2000.jia.javac;

import static com.etk2000.jia.javac.AliasFixture.NAME;
import static com.etk2000.jia.javac.AliasFixture.alias;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class AliasCollisionTest {

	@Test
	void aliasCollidingWithDifferentSingleTypeImportIsError() {
		AliasCompiler.Result result = compile("import java.sql.Date;",
				alias("Date", "java.util.Date"), "public Date f;");
		assertFalse(result.success());
		assertTrue(result.hasErrorContaining("Alias 'Date' clashes with the single-type import of 'java.sql.Date'"),
				result::errors);
	}

	@Test
	void aliasRebindingTheSameImportedTypeIsAllowed() throws Exception {
		AliasCompiler.Result result = compile("import java.util.Date;",
				alias("Date", "java.util.Date"), "public Date f;");
		assertTrue(result.success(), result::errors);
		assertSame(java.util.Date.class, result.load(NAME).getDeclaredField("f").getType());
	}

	@Test
	void aliasRebindingTheSameImportedTypeBySimpleNameIsAllowed() throws Exception {
		AliasCompiler.Result result = compile("import java.util.Date;", alias("Date", "Date"), "public Date f;");
		assertTrue(result.success(), result::errors);
		assertSame(java.util.Date.class, result.load(NAME).getDeclaredField("f").getType());
	}

	@Test
	void aliasRebindingTheOtherDateBySimpleNameIsAllowed() throws Exception {
		AliasCompiler.Result result = compile("import java.sql.Date;", alias("Date", "Date"), "public Date f;");
		assertTrue(result.success(), result::errors);
		assertSame(java.sql.Date.class, result.load(NAME).getDeclaredField("f").getType());
	}

	@Test
	void aliasRebindingTheSameNestedTypeThroughItsOuterImportIsAllowed() throws Exception {
		AliasCompiler.Result result = compile("import java.util.Map; import java.util.Map.Entry;",
				alias("Entry", "Map.Entry"), "public Entry f;");
		assertTrue(result.success(), result::errors);
		assertSame(java.util.Map.Entry.class, result.load(NAME).getDeclaredField("f").getType());
	}

	@Test
	void aliasCollidingWithOnDemandImportIsNotError() throws Exception {
		AliasCompiler.Result result = compile("import java.sql.*;",
				alias("Date", "java.util.Date"), "public Date f;");
		assertTrue(result.success(), result::errors);
		assertSame(java.util.Date.class, result.load(NAME).getDeclaredField("f").getType());
	}

	@Test
	void aliasMatchingStaticImportNameIsNotError() throws Exception {
		AliasCompiler.Result result = compile("import static java.lang.Integer.parseInt;",
				alias("parseInt", "java.util.Date"), "public parseInt f;");
		assertTrue(result.success(), result::errors);
		assertSame(java.util.Date.class, result.load(NAME).getDeclaredField("f").getType());
	}

	private static AliasCompiler.Result compile(String imports, String annotations, String body) {
		return AliasFixture.compile(imports + "\n" + annotations, body);
	}
}
