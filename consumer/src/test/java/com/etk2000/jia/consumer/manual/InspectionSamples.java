package com.etk2000.jia.consumer.manual;

import com.etk2000.jia.Import;

/**
 * Manual IDE check for the warning-level {@code @Import} inspections. Open in the sandbox
 * ({@code ./gradlew runIntellijPlugin}, {@code consumer} module) to see each highlight and try its Alt-Enter quick-fix;
 * each is independently toggleable/re-severable under Settings → Editor → Inspections → Java Import Aliasing. All three
 * still compile (the alias rewrites regardless), so these are editor-only smells and {@code ./gradlew build} stays
 * green. Each is its own class because {@code @Import} is {@code @Target(TYPE)}. The error inspections live in
 * {@link InspectionErrorSamples}.
 */
@SuppressWarnings("unused")
public class InspectionSamples {

	/* Redundant alias 'Date': it is the target's own name, so a regular import does the same
	 * Auto-fix: Replace with a regular import
	 */
	@Import(type = java.util.Date.class, as = "Date")
	static class RedundantAlias {
		Date when;
	}

	/* Alias 'Thread' reads like 'java.lang.Thread' but stands for 'java.time.Instant'
	 * Auto-fix: Rename alias to 'Instant'
	 */
	@Import(type = java.time.Instant.class, as = "Thread")
	static class MisleadingAlias {
		Thread moment;
	}

	/* Alias 'JUnused' is never used
	 * Auto-fix: Remove @Import
	 */
	@Import(type = java.util.Date.class, as = "JUnused")
	static class UnusedAlias {
		long timestamp;
	}
}