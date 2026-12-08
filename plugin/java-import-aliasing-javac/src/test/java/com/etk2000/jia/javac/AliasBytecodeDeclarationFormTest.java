package com.etk2000.jia.javac;

import static com.etk2000.jia.javac.AliasBytecode.assertSameBytecode;
import static com.etk2000.jia.javac.AliasBytecode.date;
import static com.etk2000.jia.javac.AliasBytecode.sample;

import org.junit.jupiter.api.Test;

/**
 * Pins the bytecode produced by the ways an alias can be declared, and by an alias that competes with a
 * real import for the same simple name.
 */
class AliasBytecodeDeclarationFormTest {

	@Test
	void importsContainerForm() {
		assertSameBytecode(date().viaImportsContainer().body("public JDate f;"));
	}

	@Test
	void importsContainerFormWithTwoAliases() {
		assertSameBytecode(sample()
				.viaImportsContainer()
				.alias("JDate", "java.util.Date")
				.alias("JEx", "java.io.IOException")
				.body("public JDate d; public JEx e;"));
	}

	@Test
	void bracelessImportsContainerForm() {
		assertSameBytecode(date().viaBracelessImportsContainer().body("public JDate f;"));
	}

	@Test
	void twoAliasesForSameTarget() {
		assertSameBytecode(sample()
				.alias("D1", "java.util.Date")
				.alias("D2", "java.util.Date")
				.body("public D1 a; public D2 b;"));
	}

	@Test
	void aliasShadowsOnDemandImport() {
		assertSameBytecode(sample()
				.imports("import java.sql.*;")
				.alias("Date", "java.util.Date")
				.body("public Date f;"));
	}

	@Test
	void aliasRebindsSameSingleTypeImport() {
		assertSameBytecode(sample()
				.imports("import java.util.Date;")
				.alias("Date", "java.util.Date")
				.body("public Date f;"));
	}

	@Test
	void targetNamedThroughImportRatherThanQualified() {
		assertSameBytecode(sample()
				.imports("import java.util.Date;")
				.alias("JDate", "Date")
				.body("public JDate f;"));
	}
}
