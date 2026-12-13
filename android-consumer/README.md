# android-consumer

A minimal Android app that applies the import-alias plugin, for IDE behaviour the plain-Java
[`consumer`](../consumer) can't show. Android Studio's SDK documentation provider, for one, only handles
classes from `android.jar`, and only in an Android project.

## What it shows

The [`manual`](src/main/java/com/etk2000/jia/androidconsumer/manual) samples alias Android classes,
each next to a control that uses the real class: `SdkDocumentationSamples` (quick docs on SDK classes),
`ResourceSamples` (resources through an alias of an `R` class) and `ApiLevelSamples` (lint's API-level
check through an alias). Open them in the Android Studio
sandbox and follow their comments:

```bash
./gradlew runAndroidStudioPlugin
```

[`ResourceAliasTest`](src/test/java/com/etk2000/jia/androidconsumer/ResourceAliasTest.java) checks at
runtime that resource IDs reached through an alias of the app's or the platform's `R` match the direct ones.

## How it's wired

A subproject of the aggregator [root](../README.md), like `consumer`, so the plugin resolves from the
included [`../plugin`](../plugin) build. The Android Gradle plugin version comes from the root catalog.
Lint is disabled: `ApiLevelSamples` breaks its API-level and `@IntDef` checks on purpose, as controls for
the IDE.

## Run it

Needs an Android SDK, found through `ANDROID_HOME` or `sdk.dir` in the root `local.properties`. From the
repo root:

```bash
./gradlew :android-consumer:build   # also part of ./gradlew build
```
