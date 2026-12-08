package com.etk2000.jia.intellij;

import com.intellij.java.codeserver.highlighting.JavaCompilationErrorBundle;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.StringJoiner;
import java.util.regex.Pattern;

/**
 * One of the platform's Java error messages, rendered from its own bundle with chosen arguments left open, so a
 * highlight's description can be recognized in whatever language the IDE runs. {@link #ANY} marks an open argument.
 */
final class JavaErrorTemplate {
	static final Object ANY = "\u0000";

	private final Pattern pattern;

	JavaErrorTemplate(@NotNull String key, Object @NotNull ... arguments) {
		String rendered = JavaCompilationErrorBundle.message(key, arguments);
		StringJoiner regex = new StringJoiner(".*");
		for (String literal : rendered.split((String) ANY, -1)) {
			regex.add(Pattern.quote(literal));
		}
		pattern = Pattern.compile(regex.toString(), Pattern.DOTALL);
	}

	boolean matches(@Nullable String description) {
		return description != null && pattern.matcher(description).matches();
	}
}
