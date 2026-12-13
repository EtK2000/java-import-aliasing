# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/). New entries go under
`Unreleased`; each release moves them under its version (see [RELEASING.md](RELEASING.md)).

## [Unreleased]

## [1.0.2] - 2026-12-13

- In Android Studio, quick documentation on an alias of an Android SDK class (`android.R`, `View`, ...) now shows
  that class's docs instead of a `class Alias extends Target` header.
- An alias's completion item now shows its target's package instead of "default package".
- An alias's constructors now keep the target constructor's annotations, on the constructor and on each
  parameter, including the external ones a library like the Android SDK ships separately. Checks that read
  them, like Android lint's `@IntDef` check, now apply through the alias.
- Calling a constructor through an alias of a generic class (`new Alias<String>("x")`, `new Alias<>(1)`) no longer
  shows a false error, and the target's type-parameter bounds are now checked through the alias, as javac does.
- The IDE plugin no longer uses internal IntelliJ APIs. Parameter info's signature view also shows an alias's
  target now, where it used to show the alias.

## [1.0.1] - 2026-12-09

- The Gradle plugin now works in Android modules (`com.android.application`, `library`,
  `dynamic-feature` and `test`). Before, the Android Gradle Plugin replaced the processor path the
  plugin set, so javac failed with `plug-in not found: ImportAlias`.
- `@Import` now works in every Java source set (test fixtures, custom ones like `integrationTest`), not just
  `main` and `test`.
- A compile task whose processor path another plugin replaced (dropping the javac plugin) now builds and logs a
  warning naming the task, instead of failing with `plug-in not found: ImportAlias`.

## [1.0.0] - 2026-12-09

- First public release: the `@Import` type-alias annotations, the javac plugin that rewrites aliases
  at compile time, the `com.etk2000.import-alias` Gradle plugin, and the companion IntelliJ IDEA /
  Android Studio plugin.

