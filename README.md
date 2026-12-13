# java-import-aliasing

A javac plugin (Lombok-style) that adds a type-alias annotation. Annotate a type with
`@Import(type = ..., as = "...")` and every use of the alias in a type position is rewritten to the
target type during compilation:

```java
@Import(type = java.util.Date.class, as = "JDate")
class Demo {
    JDate createdAt;
    JDate now() { return new JDate(); }
}
```

compiles exactly as if you had written `java.util.Date` everywhere. The annotation has `SOURCE`
retention, so it never reaches the bytecode. A companion Gradle plugin wires the javac plugin into
compilation, so applying that plugin is all a consumer has to do.

## Installation

Replace `<version>` below with the latest [release](https://github.com/EtK2000/java-import-aliasing/releases)
(changes are listed in [CHANGELOG.md](CHANGELOG.md)).

**Gradle (Plugin Portal + Maven Central).** The plugin adds the javac plugin and the annotations from
Maven Central, so the project needs `mavenCentral()`:

```kotlin
plugins {
    java
    id("com.etk2000.import-alias") version "<version>"
}

repositories {
    mavenCentral()
}
```

Android modules work the same way: apply the plugin next to `com.android.application` (or `library`,
`dynamic-feature`, `test`) in place of `java`, and it wires the main, unit-test, instrumented-test,
test-fixtures and screenshot-test sources.

**Gradle via JitPack.** JitPack serves the modules under `com.github.EtK2000.java-import-aliasing` and
doesn't serve Gradle plugin markers, so the plugin id is mapped to its module by hand. Here `<version>`
is the release tag, `v` included:

```kotlin
// settings.gradle.kts
pluginManagement {
    repositories {
        gradlePluginPortal()
        maven("https://jitpack.io")
    }
    resolutionStrategy {
        eachPlugin {
            if (requested.id.id == "com.etk2000.import-alias") {
                useModule("com.github.EtK2000.java-import-aliasing:java-import-aliasing-gradle-plugin:${requested.version}")
            }
        }
    }
}

// build.gradle.kts
plugins {
    java
    id("com.etk2000.import-alias") version "<version>"
}

repositories {
    maven("https://jitpack.io")
}
```

**IntelliJ IDEA / Android Studio.** Install
[*Java Import Aliasing*](https://plugins.jetbrains.com/plugin/37183-java-import-aliasing) from the JetBrains
Marketplace (**Settings → Plugins → Marketplace**), or install the zip attached to a GitHub release from disk
(see *IDE support* below).

## Layout

An aggregator root over three builds:

```
java-import-aliasing/
├── plugin/                                   # the import-alias toolchain (an included build)
│   ├── java-import-aliasing-annotations/     #   the @Import / @Imports annotations (a plain jar)
│   ├── java-import-aliasing-javac/           #   the javac plugin: the AST rewrite + service registration
│   └── java-import-aliasing-gradle-plugin/   #   the Gradle plugin: wires ImportAlias into JavaCompile
├── consumer/                                 # a runnable example that applies the plugin (+ manual/ IDE-review beds)
├── android-consumer/                         # a minimal Android app that applies it (+ Android-only manual/ beds)
└── java-import-aliasing-intellij-plugin/     # companion IDE plugin so IntelliJ/Android Studio resolve aliases
```

`plugin/` is its own build, `includeBuild`-ed at the settings top level, so it stays independently
publishable and still supplies the `com.etk2000.import-alias` plugin (plus the javac/annotations jars,
by coordinate) to `consumer` and `android-consumer` with no publishing step. It has to be a separate build: Gradle won't let a
subproject apply a plugin built by a sibling subproject in the same build.

`java-import-aliasing-intellij-plugin/` is also its own build, `includeBuild`-ed so the IDE imports it
as a module, but it's kept out of the core `build`/`check`: its IDE-platform dependency is ~1.5 GB, so
build it only via the `buildIntellijPlugin` task below. See
[its README](java-import-aliasing-intellij-plugin/README.md) and *IDE support* further down.

## Build

Everything runs from the root, no `-p` needed:

```bash
./gradlew build          # compile + test the plugin modules AND both consumers (needs an Android SDK)
./gradlew check          # just the tests (needs an Android SDK)
./gradlew clean          # clean everything
./gradlew :consumer:test # just the end-to-end demo
./gradlew :android-consumer:build # the Android sample app (needs an Android SDK)
./gradlew publishPluginToMavenLocal   # publish annotations + javac + gradle-plugin (with marker) to ~/.m2
./gradlew buildIntellijPlugin         # test + package the IDE plugin (pulls IntelliJ IDEA and Android Studio on demand)
./gradlew verifyIntellijPlugin        # check the IDE plugin against the IDEs it supports with JetBrains' verifier
./gradlew runIntellijPlugin           # launch a sandboxed IntelliJ IDEA with the IDE plugin preloaded
./gradlew runAndroidStudioPlugin      # same, in a sandboxed Android Studio
```

> **Caveat:** `./gradlew clean build` in a single invocation deadlocks: a Gradle composite-build
> scheduler cycle between `clean` (destroyer) and `build` (producer) across the included build. Run
> them separately (`./gradlew clean`, then `./gradlew build`), or just `./gradlew build`, which is
> incremental.

Requires a Java 21 toolchain (auto-provisioned via the foojay resolver).

## The `@Import` DSL

```java
@Import(type = <TargetType>.class, as = "<AliasIdentifier>")
```

* `type`: the real type the alias resolves to (a class literal, giving IDE autocomplete and
  refactoring safety).
* `as`: the alias identifier used in source within the annotated type's scope.

Repeat `@Import` for multiple aliases. Both arguments must be named, because Java's bare-`value`
shorthand is only legal for a single-element annotation and this one always needs both `type` and `as`.
The explicit `@Imports` container works too, in either spelling Java allows — `@Imports({@Import(...),
@Import(...)})` and, for a single entry, the brace-less `@Imports(@Import(...))`.

Scope is lexical: an alias applies to the annotated type and its nested types, and a nested type may
re-declare an alias to override it. An alias does not leak to sibling types, and is only ever written
as its bare name: `Fixture.JDate` is not an alias, in the declaring file or any other. A nested type's `@Import`
may target an alias from an enclosing type (`type = JDate.class`); one on the same type may not, because
a class's own annotations sit outside its body, as in plain Java.

Only `com.etk2000.jia.Import` and `Imports` declare aliases, so another library's `@Import` (Spring's,
say) is left alone. The javac plugin decides which one a simple `@Import` means by Java's own lookup
order (a type declared in the file, a single-type import, the current package, an on-demand import),
using only the file being compiled. The one case it can't see is a type named `Import` declared elsewhere
in your own package while the file also imports `com.etk2000.jia.*`; there it assumes ours.

`as` must be a string literal (literals joined with `+` are fine, since javac's parser folds them). A
constant is rejected, because the plugin applies aliases before javac evaluates constants.

## What is and isn't rewritten

Only type positions are touched: field, local, parameter and return types; generic type arguments
(both an alias used as `List<Alias>` and a generic target used as `Alias<String>`); `new`; casts;
`Alias.class` literals; arrays; `extends`/`implements` clauses; `throws` clauses; type-parameter
bounds (`<T extends Alias>`); `instanceof` (classic, binding-pattern, and record deconstruction,
`o instanceof Alias(int x, int y)`); explicit method type arguments (`this.<Alias>m()`); multi-catch
alternatives; intersection casts (`(Alias & Serializable) o`); `permits` clauses; method references
(`Alias::new`, `Alias::staticMethod`, `Alias::instanceMethod`, `Alias[]::new`); an alias used as an
annotation (`@Alias`, when the target is an annotation type); and static/constant member access through
an alias (`Alias.CONSTANT`, `Alias.staticMethod()`, `Alias.class`, `Alias[].class`).

Every one of those positions is pinned by a bytecode-equivalence test: the alias form and the
hand-written fully-qualified form are compiled side by side and asserted to produce byte-identical class
files, debug line numbers included. See
[`AliasBytecode`](plugin/java-import-aliasing-javac/src/test/java/com/etk2000/jia/javac/AliasBytecode.java)
and the `AliasBytecode*Test` classes beside it.

Identifiers in every other position (variable names, method names, string literals, comments, package
names) are left byte-for-byte alone. The rewrite works on AST type nodes, never on raw tokens: see
[`AliasTranslator`](plugin/java-import-aliasing-javac/src/main/java/com/etk2000/jia/javac/AliasTranslator.java).

The rewrite follows Java's scoping rules, so the compiler and the IDE agree on what a name means:

* a variable wins over an alias before a `.`, as Java prefers a variable to a type there. With a field
  `Log Log`, `Log.info(...)` calls the field. That holds for fields, locals, parameters, lambda, catch,
  pattern, loop and resource variables, enum constants, record components, outer-class fields and
  single static imports;
* a nearer type hides an alias: a type parameter, a local class, or a member class of a nested type
  with the alias's name;
* the target is pasted in as written, and javac then reads its leading name at the use site. Where a
  nearer declaration would capture that name (`@Import(type = Node.class, as = "N")` in a class that
  also declares its own `Node`), the plugin reports an error asking for the target fully qualified
  rather than silently compiling the wrong type.

What a single source file can't show is a name inherited from a supertype or brought in by a static
on-demand import (`import static x.Y.*`). A field `Log` inherited from a superclass therefore doesn't
stop `Log.info(...)` from being rewritten; javac then rejects the result, so it fails loudly.

Validation errors are emitted for a duplicate alias in one scope, an `as` that is missing, isn't a string
literal or isn't a valid Java identifier, a `type` that is missing or names a primitive or array, an alias
named like a member type of the same class, a target whose leading name is an alias on the same class
(`@Import(type = Map.Entry.class, as = "Map")`; write `java.util.Map.Entry.class`), and an alias whose
name is already bound by a single-type `import` of a different type (the same clash javac rejects between
two single-type imports; re-binding the same type is allowed as a redundancy, whether the target is
written qualified or by its imported simple name).

One gap remains: type-use annotations on an alias. Because the alias is rewritten to a fully-qualified
target, an annotation that ends up as a type annotation on it lands illegally in front of the package
qualifier (`@NonNull java.util.Date`, where the legal form is `java.util.@NonNull Date`). Concretely:

* a `@Target(TYPE_USE)`-only annotation on an alias never compiles, in any position;
* any annotation on an alias in a non-declaration position never compiles: a generic argument
  (`List<@NonNull Alias>`), a cast, or `new`.

The common case is fine. A declaration-applicable annotation (one whose `@Target` also allows
`FIELD`/`PARAMETER`/..., like essentially every real `@NonNull`/`@NotNull`) in a declaration position
(field, parameter, local, return, array field) binds to the declaration and compiles. Lifting the rest
would mean either rewriting to the simple name plus an added import, or emitting the annotation on the
simple name of the qualified target (`java.util.@NonNull Date`).

## How it works

The Gradle plugin configures every `JavaCompile` task to fork the compiler with the required
`--add-exports` (the plugin uses javac's internal AST APIs) and puts the javac plugin on the processor
path. It passes `-Xplugin:ImportAlias` only if the plugin is still on that path when javac runs (other
plugins, such as the Android Gradle Plugin, can replace it). During compilation the plugin hooks
`TaskEvent.Kind.PARSE` and, for each compilation unit, runs a `TreeTranslator` that collects the `@Import` aliases per lexical
scope and rewrites matching type nodes to their fully-qualified targets, before attribution resolves
them. See [`plugin/java-import-aliasing-javac`](plugin/java-import-aliasing-javac) for the details.

## IDE support (IntelliJ IDEA / Android Studio)

IDEs analyze source with their own parser, so without help they flag every alias as an unresolved symbol.
The companion [`java-import-aliasing-intellij-plugin`](java-import-aliasing-intellij-plugin/) makes aliases
resolve in the editor (navigation, completion and quick docs included) and adds `@Import` inspections that
mirror javac's errors. One artifact loads in both IntelliJ IDEA and Android Studio 2026.1+:

```bash
./gradlew buildIntellijPlugin   # → java-import-aliasing-intellij-plugin/build/distributions/*.zip
./gradlew runIntellijPlugin     # or: launch a throwaway sandboxed IntelliJ IDEA with it preloaded
./gradlew runAndroidStudioPlugin  # or the same in Android Studio
```

Released versions are on the [JetBrains Marketplace](https://plugins.jetbrains.com/plugin/37183-java-import-aliasing);
install a locally built zip via **Settings → Plugins → ⚙ → Install Plugin from Disk…**. Its
[README](java-import-aliasing-intellij-plugin/README.md) covers what it does and its limitations.

## Licensing

Two licenses, split so that using the toolchain carries no obligations while changing it does:

| Module                                      | License           | Why                                                   |
|---------------------------------------------|-------------------|-------------------------------------------------------|
| `plugin/java-import-aliasing-annotations`   | Apache-2.0        | the only artifact that reaches your compile classpath |
| `consumer`                                  | Apache-2.0        | example code, meant to be copied                      |
| `android-consumer`                          | Apache-2.0        | example code, meant to be copied                      |
| `plugin/java-import-aliasing-javac`         | LGPL-3.0-or-later | the alias rewrite itself                              |
| `plugin/java-import-aliasing-gradle-plugin` | LGPL-3.0-or-later |                                                       |
| `java-import-aliasing-intellij-plugin`      | LGPL-3.0-or-later |                                                       |

**Applying the plugin to your project does not make your project copyleft.** Nothing here links into
your program: `@Import` has `SOURCE` retention so it never reaches your bytecode, and the javac and
Gradle plugins run inside the compiler and build JVMs. They're build-time tools, the same way that
compiling with a GPL'd compiler says nothing about the license of the result. Your source, your
bytecode and your published artifacts are untouched.

What the copyleft does cover is the toolchain itself: modify these files, or fork and redistribute
them, and the changes stay under the LGPL. One limit worth knowing: LGPL-3.0 §0 deems "defining a
subclass of a class defined by the Library [...] a mode of using an interface provided by the
Library", so building on top of these classes without editing them produces an "Application", which
stays yours.

The table above is the declaration; there are no per-file SPDX headers. Each published module also
names its license in its POM `<licenses>` block and ships the matching text as `META-INF/LICENSE` in
its jar, so a jar pulled from a cache carries its own terms. A new module needs a row above and a
`licenseSpdx` in its build script; the `plugin/` build fails configuration rather than defaulting it
and picking a license by accident.

The three license texts at the repository root are each stored exactly once.
[`LICENSE-APACHE`](LICENSE-APACHE) and [`LICENSE-LGPL`](LICENSE-LGPL) live there because GitHub's
license detector scans nowhere else. They score equally in its filename ranking and ties break
alphabetically, so Apache is the one GitHub shows.

[`GPL-3.0.txt`](GPL-3.0.txt) holds the GPLv3 that LGPL-3.0 layers its additional permissions onto.
LGPL-3.0 doesn't restate it, and §3b and §4b require a copy to accompany the work. It isn't named
`COPYING`, the FSF's usual choice, because that same detector treats a root `COPYING` as a license
file and would label the whole project GPL.
