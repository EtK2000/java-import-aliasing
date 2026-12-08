package com.etk2000.jia.consumer.manual;

import com.etk2000.jia.Import;
import com.etk2000.jia.consumer.manual.util.Box;

import java.sql.Date;
import java.util.*;

/**
 * Manual IDE check for the error-level {@code @Import} inspections. Each flags something javac itself rejects, so
 * this file does NOT compile; it is excluded from {@code compileTestJava} (see
 * {@code consumer/build.gradle.kts}) to keep {@code ./gradlew build} green, and exists only for manual review. Open in
 * the sandbox ({@code ./gradlew runIntellijPlugin}, {@code consumer} module) to see each one underlined red, most with
 * an Alt-Enter quick-fix. The warning inspections that do compile live in {@link InspectionSamples}.
 */
@SuppressWarnings("unused")
public class InspectionErrorSamples {

	/* Alias 'Date' clashes with the single-type import of 'java.sql.Date'
	 * Auto-fix: Remove @Import
	 */
	@Import(type = java.util.Date.class, as = "Date")
	static class ConflictingAlias {
		Date when;
	}

	/*
	 * Duplicate alias 'D': more than one @Import on this class declares it
	 * Auto-fix: Remove @Import on either
	 */
	@Import(type = java.util.Date.class, as = "D")
	@Import(type = java.sql.Date.class, as = "D")
	static class DuplicateAlias {
	}

	static final String DATE_ALIAS = "JDate";

	/*
	 * @Import 'as' must be a string literal; constants aren't supported, because aliases are applied before constants
	 * are evaluated
	 * No auto-fix
	 */
	@Import(type = java.util.Date.class, as = DATE_ALIAS)
	static class NonLiteralAlias {
	}

	/*
	 * @Import 'as' must be a valid Java identifier, not '1bad'
	 * No auto-fix
	 */
	@Import(type = java.util.Date.class, as = "1bad")
	static class InvalidIdentifierAlias {
	}

	/*
	 * @Import 'type' must be a class, interface, enum, record or annotation, not 'int'
	 * No auto-fix
	 */
	@Import(type = int.class, as = "I")
	static class PrimitiveTarget {
	}

	/*
	 * @Import target 'Map.Entry': 'Map' is an alias declared on this class; write the target fully qualified
	 * Auto-fix: Write the @Import target fully qualified
	 */
	@Import(type = Map.Entry.class, as = "Map")
	static class SelfQualifiedTarget {
	}

	/*
	 * @Import target 'Box': 'Box' is hidden by a nearer declaration where alias 'B' is used; write the target fully
	 * qualified
	 * Auto-fix: Write the @Import target fully qualified
	 */
	@Import(type = Box.class, as = "B")
	static class CapturedTarget {
		static class Box {
		}

		B box;
	}

	/*
	 * On `Out`: The constructor of 'java.io.ObjectOutputStream' is protected, so 'new' can't reach it from another
	 * package
	 * No auto-fix
	 */
	@Import(type = java.io.ObjectOutputStream.class, as = "Out")
	static class ProtectedConstructor {
		Object make() throws Exception {
			return new Out();
		}
	}

	/*
	 * On `QualifiedAlias.When`: Alias 'When' can only be referenced by its simple name
	 * Auto-fix: Use the alias's simple name
	 */
	@Import(type = java.time.Instant.class, as = "When")
	static class QualifiedAlias {
		QualifiedAlias.When at;
	}
}
