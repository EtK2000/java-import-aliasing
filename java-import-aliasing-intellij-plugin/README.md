# java-import-aliasing-intellij-plugin

A companion IntelliJ IDEA / Android Studio plugin that makes the `@Import` type aliases resolve in the
editor. The [javac plugin](../plugin) rewrites the alias at compile time, but IDEs analyze source with
their own parser and never run javac's `-Xplugin`, so without this `JDate` shows up as a red "cannot
resolve symbol". This plugin fixes that, the same way Lombok's IDE plugin does.

```java
@Import(type = java.util.Date.class, as = "JDate")
class Demo {
    JDate createdAt = new JDate();   // resolves; no squiggle; Ctrl-click and completion work
}
```

## What you get

For every `@Import(type = X.class, as = "Y")` on a class, the plugin injects a synthetic inner class
`Y extends X` via a [`PsiAugmentProvider`](src/main/java/com/etk2000/jia/intellij/AliasAugmentProvider.java).
Because Java resolves a class's nested types by simple name, `Y` then resolves everywhere in that class:

* no "cannot resolve symbol" on the alias, in any type position (field, return, parameter, local,
  generic argument, array, cast, `Y.class`), plus the declaration-header positions the javac plugin
  rewrites: `extends Y`, `implements Y` (the synthetic is modelled as an interface when the target is
  one), and `throws Y`;
* the synthetic mirrors the target's kind, so kind-sensitive syntax resolves against the alias: an
  enum (`Y.CONSTANT`), an annotation type used as `@Y`, a generic type parameterized on the alias
  (`Y<String>` is arity-valid and propagates its argument to inherited members), and a record in a
  deconstruction pattern (`o instanceof Y(int x, int y)`). Static and constant access through the
  alias (`Y.staticMethod()`, `Y.CONSTANT`) resolves via the inherited members;
* navigation: Ctrl/⌘-click (or Go To Declaration) on `Y` opens the aliased type `X`, and `new Y(...)`
  opens `X`'s constructor. Completion works too, including members inherited from `X`;
* Quick Documentation (hover / Ctrl-Q) on `Y` or `new Y(...)` shows `X`'s (or the target
  constructor's) own Javadoc, via a [`DocumentationProvider`](src/main/java/com/etk2000/jia/intellij/AliasDocumentationProvider.java)
  that defers to `X`;
* the target's constructors are mirrored, `throws` clauses included, so `new Y(...)` matches
  `new X(...)`, checked exceptions and all. Access is mirrored too: a private constructor is left out,
  and so is a package-private one when the target is in another package than the annotated class;
* the alias and its target are interchangeable both ways: `Y y = new X()`, `X x = new Y()` and
  `Class<X> c = Y.class` are all accepted, matching javac's rewrite, as is a record alias assigned to
  its target or matched in a nested deconstruction pattern. A [`HighlightInfoFilter`](src/main/java/com/etk2000/jia/intellij/AliasHighlightInfoFilter.java)
  drops the "incompatible types" error (on assignments and record-pattern positions), the "cannot be
  applied to" error on a call passing `X` where `Y` is declared, and the dataflow "condition is always
  false" warning on a record-alias `instanceof`, whenever resolving every alias back to its target makes
  the construct valid. It matches each error by the platform's own message template (so it works in any
  IDE language) and only ever drops the error kinds it exists for: an uninitialized variable or a private
  access on an alias-typed expression still shows. The same filter drops the reflective "cannot resolve
  method/constructor with specified argument types" warning when a lookup like
  `C.class.getDeclaredMethod("m", X.class)` targets a parameter typed `Y`, while genuine reflection
  misses still warn;
* hover, completion, and parameter info all show the target rather than the alias. Quick Documentation
  / hover for a member declared with an alias (`Y make()`, `void f(Y y)`, `Y field`) renders the
  signature with `X`, as a hyperlink to `X` in the editor's normal type colour, so it matches the
  compiled type; Javadoc prose that mentions the alias by name is left as written. The completion popup
  does the same for its labels, so a member declared with `Y` shows its grey type text and parameter
  tail text as `X`, while the inserted text and the alias's own type-completion item stay `Y`. The
  parameter-info popup (Ctrl-P) likewise shows `X` in a callee's signature, keeping the active-parameter
  highlight correctly positioned even when the alias and target differ in length;
* inlay type hints do the same, but they are opt-in. Alias-aware versions of the Java type-hint
  providers (implicit variable types, lambda-parameter types, method-chain types) render the target `X`
  where the platform would show the alias `Y`. Because IntelliJ's declarative inlay providers can only
  add hints, these ship off by default, toggled per-provider under
  **Settings → Editor → Inlay Hints → Types**. Enabling one while its built-in twin is also on would
  render the hint twice, so the plugin offers a one-click notification to disable the duplicated
  built-in;
* `@Import` inspections, each independently toggleable and re-severable under
  **Settings → Editor → Inspections → Java Import Aliasing**. The warnings flag a stale alias: a
  *redundant* alias whose `as` is the target's own simple name (→ *Replace with a regular import*); a
  *misleading* alias whose `as` is the simple name of a different type reachable via an on-demand
  import, the same package, or `java.lang`, so it reads like that type but resolves to another (Weak
  Warning → *Rename alias to the target's name*); and an *unused* alias never used as a type (shown
  greyed → *Remove `@Import`*). The errors flag what javac itself rejects: a *duplicate* alias declared
  by more than one `@Import` on the type (→ *Remove `@Import`*); a *conflicting* alias whose name is
  already bound by a single-type `import` of a different type (→ *Remove `@Import`*); an *invalid*
  `@Import`, whose `type` is a primitive or array, or whose `as` is a constant (which the javac plugin
  can't read) or not a valid identifier; a *shadowed* target whose leading name is
  an alias on the same class or is captured at a use site by a nearer declaration (→ *Write the
  `@Import` target fully qualified*); `new Y()` reaching a *protected constructor* of a target in
  another package; and a *qualified* alias such as `Host.Y`, which javac never rewrites (→ *Use the
  alias's simple name*). See `consumer/.../manual/InspectionSamples.java` for a live bed of the warnings and
  `InspectionErrorSamples.java` for the errors.

## Limitations

The alias is modeled as a subclass of the target, because that is what the public PSI API supports, and
it is why `Y` is-a `X` for free. A pure subclass diverges from a true alias in the reverse/invariant
directions (`Y y = new X()`, `Class<X> c = Y.class`) and keys type-identity on the simple name `Y`;
the `HighlightInfoFilter` above hides both. What remains:

* it is error suppression, not a type-identity change. `Y`'s underlying type is still a subclass of
  `X`, so anything that surfaces the raw type (`Y.class` reported as `Class<Y>` rather than
  `Class<X>`) still shows the subclass view;
* a record target is a special case of that divergence. To make a deconstruction pattern
  `o instanceof Y(...)` resolve, the synthetic must report as a record; the platform then fixes a
  record's implicit superclass to `java.lang.Record` (`PsiClassImplUtil`, unreachable from a light
  class), so a record alias is not a subtype of its target in the type model. The false errors that
  would follow, assigning `Y` to the target type or nesting `Y` in a pattern component typed as the
  real record, are dropped by the same `HighlightInfoFilter`, whose `unwrapAliases` reads a record
  alias's target from the `@Import` rather than its Record-typed extends list;
* the show-the-target rewrites are best-effort simple-name substitution, confined to what gets
  rendered: the hover signature, the completion label's type/tail text, the parameter-info signature,
  and (opt-in) the inlay type hints. Javadoc prose and the inserted completion text are left verbatim.
  Inlay hints are the one surface that can't be automatic: the platform's Java inlay providers can only
  add hints, with no override seam a plugin can reach, so an alias-aware provider renders beside the
  built-in rather than replacing it, which is why ours default to off;
* an alias named in the header of the class that **declares** it does not resolve: `class Demo extends
  Alias`, `implements Alias`, or `sealed class Demo permits Alias` all read as `Cannot resolve symbol`.
  This is the subclass model meeting Java's own scoping rather than a filter gap — JLS 6.3 keeps a
  class's member types out of scope in its own header, and javac reports the identical error for the
  hand-written equivalent (`class C extends Nested`). It is not reachable through `PsiAugmentProvider`
  either: that extension point is only ever consulted with a `PsiClass`, never a `PsiJavaFile`, so the
  alias cannot be injected into the one scope the header can see, and the finders that could
  (`PsiElementFinder`, `JvmElementProvider`) carry no call-site context and would leak the alias across
  the whole package — trading a false error on valid code for silently accepting code javac rejects.
  The javac plugin is unaffected (it rewrites the tree before attribution), so this is the one position
  where the editor is stricter than the compiler; naming the alias from a nested class works, and
  `AliasDeclarationHeaderTest` pins both halves;
* renaming the target type does not propagate into the `as = "..."` string. A refactoring rename
  updates the `type = X.class` reference but not the alias name. That is flagged rather than fixed:
  the misleading and redundant inspections above catch the two shapes the stale name takes and offer a
  rename/replace fix.

## Compatibility

Built against the IntelliJ IDEA platform 2026.1 (branch `261`) with `sinceBuild = 261`. It is a pure
Java-PSI plugin, so the one artifact loads in both IntelliJ IDEA and Android Studio on that branch (the
reference IDE here is Android Studio AI-2026.1). JetBrains stopped publishing the standalone Community
(IC) SDK as of 2025.3, so the build depends on the unified `intellijIdea("2026.1")` platform.

## Build & install

This is its own Gradle build, `includeBuild`-ed by the [root](../README.md) so the IDE imports it as a
module, but its ~1.5 GB IDE-platform dependency is kept out of the repo's core `./gradlew build`, so
only the root's `buildIntellijPlugin` task pulls it in. From the repo root:

```bash
./gradlew buildIntellijPlugin
```

That runs the tests and packages the installable
`build/distributions/java-import-aliasing-intellij-plugin-1.0.0.zip`. Install it in the IDE via
**Settings → Plugins → ⚙ → Install Plugin from Disk…**, pick that zip, and restart. (Standalone
equivalents: `./gradlew -p java-import-aliasing-intellij-plugin buildPlugin` / `test`.)

### Try it live (no install)

```bash
./gradlew runIntellijPlugin
```

Launches a throwaway sandboxed IntelliJ IDEA (the 2026.1 platform this plugin builds against) with the
plugin already loaded, so nothing in your real IDE is touched. Open (or add as a Gradle project) the
[`consumer`](../consumer) module inside it and the `JDate` alias resolves. The task blocks until you
close that IDE window.

```bash
./gradlew runAndroidStudioPlugin
```

The same in a sandboxed Android Studio. Open [`android-consumer`](../android-consumer) in it for what only
an Android project shows, such as quick docs on an alias of an Android SDK class.

The [`consumer/.../manual`](../consumer/src/test/java/com/etk2000/jia/consumer/manual) directory holds
the manual review beds: sample files you open and eyeball, as opposed to the automated headless
tests. `InspectionSamples` (each inspection highlights live; Alt-Enter runs its quick-fix),
`AliasKindSamples` (enum / record / annotation / generic / nested-class targets),
`HighlightFilterSamples` (the subclass-of and record edges that must stay error-free), and
`InlayHintSamples` / `ParameterInfoSamples` (the hint and parameter-info rewrites). Android Studio has its
own, described in [`android-consumer`](../android-consumer)'s README.

## Tests

The automated tests run headless under `buildIntellijPlugin`: per-feature tests in
[`com.etk2000.jia.intellij`](src/test/java/com/etk2000/jia/intellij), which share the production package so
the plugin classes can stay package-private, and full-daemon user journeys in
[`e2e`](src/test/java/com/etk2000/jia/intellij/e2e). Tests in
[`androidstudio`](src/test/java/com/etk2000/jia/intellij/androidstudio) need Android Studio's own plugins, so
they run in a real Android Studio under `testAndroidStudio` instead of `test`. The manual tier is the sample files in
[`consumer/.../manual`](../consumer/src/test/java/com/etk2000/jia/consumer/manual), opened in the sandbox
IDE (see *Try it live* above).

`./gradlew verifyIntellijPlugin` runs JetBrains' plugin verifier against the latest release of every IntelliJ IDEA
version the plugin supports, newer ones included, and the pinned Android Studio. It fails on compatibility
problems and on internal API use, which the Marketplace flags. `-PverifyIde=IU-2026.2.6` checks a single IDE. CI
runs one job per IDE, and a release waits for them all to pass.

## License

LGPL-3.0-or-later (`LICENSE-LGPL` at the repo root), like the rest of the toolchain. Installing this
plugin has no effect on the license of code you edit with it. See [*Licensing*](../README.md#licensing) for the repo-wide map.
