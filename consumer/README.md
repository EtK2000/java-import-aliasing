# consumer

A runnable example of the import-alias plugin.
[`Demo`](src/main/java/com/etk2000/jia/consumer/Demo.java)
writes `JDate` everywhere a type is expected, yet compiles as `java.util.Date` because the plugin
rewrites it. The tests prove that against the real compiled bytecode.

## What it shows

`JDate` is not a real type, so `Demo` only compiles at all because the plugin is active.
[`DemoAliasingTest`](src/test/java/com/etk2000/jia/consumer/DemoAliasingTest.java) reflects on the
compiled class to confirm every alias position was rewritten to its target, while non-type positions
(such as the `"JDate"` string literal) were left alone.

## How it's wired

This is a subproject of the aggregator [root](../README.md). The plugin comes from the sibling
[`../plugin`](../plugin) build, which the root `includeBuild`s at its settings top level, so the
plugin resolves (and pulls in the annotations/javac jars by coordinate) with no publishing step and no
version:

```kotlin
plugins {
    java
    id("com.etk2000.import-alias")   // resolved from the included plugin build
}
```

An external consumer instead adds a repository that hosts the plugin (e.g. `mavenLocal()` after
`./gradlew publishPluginToMavenLocal`) and applies it with a version:
`id("com.etk2000.import-alias") version "1.0.0"`.

## Run it

From the repo root:

```bash
./gradlew :consumer:build   # applies the plugin, compiles Demo, runs the tests
./gradlew build             # or run everything (plugin modules + consumer)
```

Requires a Java 21 toolchain (auto-provisioned via the foojay resolver).

## License

Apache-2.0, unlike the LGPL toolchain it exercises. This module exists to be copied, so lifting
`Demo.java` or a `manual/` sample into your own project carries no copyleft. See
[*Licensing*](../README.md#licensing) for the repo-wide map.
