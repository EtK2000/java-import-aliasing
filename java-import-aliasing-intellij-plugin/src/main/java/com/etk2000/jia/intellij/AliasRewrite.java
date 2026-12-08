package com.etk2000.jia.intellij;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class AliasRewrite {

	private record Edit(int start, int end, int newLength, int delta) {
	}

	/** Renderers rewrite many fragments against the same few alias maps, so each map's pattern is compiled once. */
	private static final Map<Map<String, String>, Pattern> PATTERNS =
			Collections.synchronizedMap(new LinkedHashMap<>(16, 0.75f, true) {
				@Override
				protected boolean removeEldestEntry(Map.Entry<Map<String, String>, Pattern> eldest) {
					return size() > 64;
				}
			});

	private final String text;
	private final List<Edit> edits;

	private AliasRewrite(String text, List<Edit> edits) {
		this.text = text;
		this.edits = edits;
	}

	public static @NotNull AliasRewrite of(@NotNull String source, @NotNull Map<String, String> aliases) {
		if (source.isEmpty() || aliases.isEmpty()) {
			return new AliasRewrite(source, List.of());
		}
		Matcher matcher = PATTERNS.computeIfAbsent(Map.copyOf(aliases), AliasRewrite::pattern).matcher(source);
		StringBuilder out = new StringBuilder(source.length());
		List<Edit> edits = new ArrayList<>();
		int appended = 0;
		while (matcher.find()) {
			String target = aliases.get(matcher.group());
			out.append(source, appended, matcher.start()).append(target);
			appended = matcher.end();
			edits.add(new Edit(matcher.start(), matcher.end(), target.length(),
					target.length() - (matcher.end() - matcher.start())));
		}
		if (edits.isEmpty()) {
			return new AliasRewrite(source, List.of());
		}
		out.append(source, appended, source.length());
		return new AliasRewrite(out.toString(), edits);
	}

	/** {@code text} rewritten, or null when no alias occurs in it (so a caller can defer to the platform). */
	public static @Nullable String rewrittenOrNull(@Nullable String text, @NotNull Map<String, String> aliases) {
		if (text == null) {
			return null;
		}
		AliasRewrite rewrite = of(text, aliases);
		return rewrite.isChanged() ? rewrite.text() : null;
	}

	private static Pattern pattern(Map<String, String> aliases) {
		List<String> names = new ArrayList<>(aliases.keySet());
		names.sort(Comparator.comparingInt(String::length).reversed().thenComparing(Comparator.naturalOrder()));
		StringBuilder alternation = new StringBuilder();
		for (String alias : names) {
			if (alternation.length() > 0) {
				alternation.append('|');
			}
			alternation.append(Pattern.quote(alias));
		}
		return Pattern.compile("\\b(?:" + alternation + ")\\b");
	}

	public @NotNull String text() {
		return text;
	}

	public boolean isChanged() {
		return !edits.isEmpty();
	}

	public int mapOffset(int original) {
		int delta = 0;
		for (Edit edit : edits) {
			if (edit.end() <= original) {
				delta += edit.delta();
			}
			else if (edit.start() < original) {
				return edit.start() + delta + Math.min(original - edit.start(), edit.newLength());
			}
			else {
				break;
			}
		}
		return original + delta;
	}
}
