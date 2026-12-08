package com.etk2000.jia.javac;

import static com.etk2000.jia.javac.AliasFixture.NAME;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import java.util.Map;

/** Only {@code com.etk2000.jia.Import}/{@code Imports} declare aliases; a same-named annotation from elsewhere is left alone. */
class AliasForeignAnnotationTest {

	private static final String ALIAS_ARGS = "(type = java.util.Date.class, as = \"JDate\")";

	private static final Map<String, String> FOREIGN = Map.of(
			"other.Import", "package other; public @interface Import { Class<?> value(); }",
			"other.Imports", "package other; public @interface Imports { other.Import[] value(); }");

	private static final Map<String, String> SAME_PACKAGE_IMPORT = Map.of(
			"com.example.fixture.Import", "package com.example.fixture; public @interface Import { Class<?> value(); }");

	@Test
	void simpleNameThroughSingleTypeImportOfOursIsAnAlias() throws Exception {
		assertAliased(AliasFixture.compile("import com.etk2000.jia.Import;\n@Import" + ALIAS_ARGS, "public JDate f;"));
	}

	@Test
	void simpleNameThroughOnDemandImportOfOursIsAnAlias() throws Exception {
		assertAliased(AliasFixture.compile("import com.etk2000.jia.*;\n@Import" + ALIAS_ARGS, "public JDate f;"));
	}

	@Test
	void simpleNameInsideOurOwnPackageIsAnAlias() throws Exception {
		String name = "com.etk2000.jia.Fixture";
		AliasCompiler.Result result = AliasCompiler.compile(Map.of(name,
				"package com.etk2000.jia;\n@Import" + ALIAS_ARGS + "\npublic class Fixture { public JDate f; }"), true);
		assertTrue(result.success(), result::errors);
		assertSame(java.util.Date.class, result.load(name).getDeclaredField("f").getType());
	}

	@Test
	void simpleNameImportsThroughSingleTypeImportOfOursIsAnAlias() throws Exception {
		assertAliased(AliasFixture.compile("import com.etk2000.jia.Import; import com.etk2000.jia.Imports;\n"
				+ "@Imports(@Import" + ALIAS_ARGS + ")", "public JDate f;"));
	}

	@Test
	void foreignImportQualifiedIsIgnored() {
		assertCompiles(AliasFixture.compile("@other.Import(String.class)", "", FOREIGN));
	}

	@Test
	void foreignImportThroughSingleTypeImportIsIgnored() {
		assertCompiles(AliasFixture.compile("import other.Import;\n@Import(String.class)", "", FOREIGN));
	}

	@Test
	void foreignImportThroughOnDemandImportIsIgnored() {
		assertCompiles(AliasFixture.compile("import other.*;\n@Import(String.class)", "", FOREIGN));
	}

	@Test
	void sameNamedAnnotationInCurrentPackageIsIgnored() {
		assertCompiles(AliasFixture.compile("@Import(String.class)", "", SAME_PACKAGE_IMPORT));
	}

	@Test
	void sameNamedTypeDeclaredInFileBeatsOnDemandImportOfOurs() {
		AliasCompiler.Result result = AliasCompiler.compile(Map.of(NAME, AliasFixture.PACKAGE
				+ "\nimport com.etk2000.jia.*;\n@Import(String.class)\npublic class Fixture {}\n"
				+ "@interface Import { Class<?> value(); }"), true);
		assertCompiles(result);
	}

	@Test
	void foreignImportsContainerQualifiedIsIgnored() {
		assertCompiles(AliasFixture.compile("@other.Imports(@other.Import(String.class))", "", FOREIGN));
	}

	@Test
	void foreignImportsContainerThroughSingleTypeImportIsIgnored() {
		assertCompiles(AliasFixture.compile("import other.Imports;\n@Imports(@other.Import(String.class))", "", FOREIGN));
	}

	@Test
	void foreignImportNestedInOurImportsGetsOnlyJavacsOwnError() {
		AliasCompiler.Result result = AliasFixture.compile(
				"@com.etk2000.jia.Imports(@other.Import(String.class))", "", FOREIGN);
		assertFalse(result.success());
		assertFalse(result.hasErrorContaining("@Import"), result::errors);
	}

	private static void assertAliased(AliasCompiler.Result result) throws Exception {
		assertTrue(result.success(), result::errors);
		assertSame(java.util.Date.class, result.load(NAME).getDeclaredField("f").getType());
	}

	private static void assertCompiles(AliasCompiler.Result result) {
		assertTrue(result.success(), result::errors);
	}
}
