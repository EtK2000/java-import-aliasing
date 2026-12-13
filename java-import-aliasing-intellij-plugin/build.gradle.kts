import groovy.json.JsonOutput
import org.jetbrains.changelog.Changelog
import org.jetbrains.intellij.platform.gradle.IntelliJPlatformType
import org.jetbrains.intellij.platform.gradle.TestFrameworkType
import org.jetbrains.intellij.platform.gradle.models.ProductRelease
import org.jetbrains.intellij.platform.gradle.tasks.VerifyPluginTask

plugins {
    java
    id("org.jetbrains.intellij.platform") version "2.20.1"
    id("org.jetbrains.changelog") version "2.5.0"
}

group = "com.etk2000"
// Release CI passes -PreleaseVersion (the version being released: the tag without its v), as for the plugin/ build.
version = providers.gradleProperty("releaseVersion").getOrElse("0.0.0-SNAPSHOT")

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

repositories {
    mavenCentral()
    intellijPlatform {
        defaultRepositories()
    }
}

val intellijIdeaVersion = "2026.1"
val androidStudioVersion = "2026.2.2.11"

dependencies {
    intellijPlatform {
        intellijIdea(intellijIdeaVersion)
        bundledPlugin("com.intellij.java")
        testFramework(TestFrameworkType.Platform)
        testFramework(TestFrameworkType.Plugin.Java)
        pluginVerifier("1.411")
    }
    testImplementation("junit:junit:4.13.2")
}

changelog {
    path = rootDir.parentFile.resolve("CHANGELOG.md").absolutePath
    groups.empty()
}

val pluginSinceBuild = "261"
val platformIde = "${IntelliJPlatformType.IntellijIdea.code}-$intellijIdeaVersion"
val androidStudioIde = "${IntelliJPlatformType.AndroidStudio.code}-$androidStudioVersion"

// The IDEs the verifier checks: the latest stable release of every IntelliJ version the plugin supports, newer ones
// included although no tests run on them, plus the pinned Android Studio. Pre-releases are left out, so a release
// isn't gated on an IDE that hasn't shipped. -PverifyIde=<one of them> (e.g. IU-2026.2.6) checks just that one, which
// is how CI runs one IDE per job.
tasks.printProductsReleases {
    types = listOf(IntelliJPlatformType.IntellijIdea)
    channels = listOf(ProductRelease.Channel.RELEASE)
    sinceBuild = pluginSinceBuild
}
val allVerifyIdes = tasks.printProductsReleases.flatMap { it.productsReleases }.map { it + androidStudioIde }
val verifyIdes = providers.gradleProperty("verifyIde").map { ide ->
    val code = ide.substringBefore('-', "")
    if (ide.substringAfter('-', "").isEmpty() || runCatching { IntelliJPlatformType.fromCode(code) }.isFailure) {
        throw GradleException("-PverifyIde=$ide isn't <type code>-<version>, e.g. IU-2026.2.6 or $androidStudioIde")
    }
    listOf(ide)
}.orElse(allVerifyIdes)

intellijPlatform {
    // On CI, extracted IDEs go to .intellijPlatform/ides/<type code>-<version>, so each one can be cached by version.
    // Not locally: the plugin reuses any non-empty folder there, so an extraction interrupted by Ctrl-C would stay
    // broken, where Gradle's own transform cache recovers.
    caching {
        ides {
            enabled = providers.environmentVariable("CI").isPresent
        }
    }
    // Fails on compatibility problems and on internal or override-only API use, which the Marketplace flags;
    // experimental API use is only reported.
    pluginVerification {
        failureLevel = listOf(
            VerifyPluginTask.FailureLevel.COMPATIBILITY_PROBLEMS,
            VerifyPluginTask.FailureLevel.INTERNAL_API_USAGES,
            VerifyPluginTask.FailureLevel.OVERRIDE_ONLY_API_USAGES,
        )
        ides {
            create(verifyIdes)
        }
    }
    pluginConfiguration {
        ideaVersion {
            sinceBuild = pluginSinceBuild
        }
        // A snapshot build has no changelog section of its own, so it previews the Unreleased one; a release
        // build fails if its version's section is missing rather than shipping empty notes.
        changeNotes = provider {
            with(changelog) {
                val version = project.version.toString()
                renderItem(
                    (if (version.endsWith("-SNAPSHOT")) getUnreleased() else get(version))
                        .withHeader(false)
                        .withEmptySections(false),
                    Changelog.OutputType.HTML
                )
            }
        }
    }
    publishing {
        token = providers.environmentVariable("PUBLISH_TOKEN")
    }
    signing {
        certificateChain = providers.environmentVariable("CERTIFICATE_CHAIN")
        privateKey = providers.environmentVariable("PRIVATE_KEY")
        password = providers.environmentVariable("PRIVATE_KEY_PASSWORD")
    }
}

// Tests in this package need Android Studio's own plugins, so they run only in testAndroidStudio.
val androidStudioTests = "com.etk2000.jia.intellij.androidstudio.*"

// A compiled stand-in for the Android SDK, with external annotations like the SDK's annotations.zip. It's named
// android.jar because Android Studio's SDK documentation provider only claims classes from a jar of that name, and
// compiled here because Android Studio's JBR has no javac.
val androidSdkStub = sourceSets.create("androidSdkStub")
val androidSdkStubJar = tasks.register<Jar>("androidSdkStubJar") {
    from(androidSdkStub.output)
    archiveFileName = "android.jar"
    destinationDirectory = layout.buildDirectory.dir("androidSdkStub")
}
val androidSdkStubAnnotations = layout.projectDirectory.dir("src/androidSdkStub/annotations")

fun Test.useAndroidSdkStub() {
    val stubJar = androidSdkStubJar.flatMap { it.archiveFile }
    inputs.file(stubJar)
    inputs.dir(androidSdkStubAnnotations)
    jvmArgumentProviders.add {
        listOf(
            "-Djia.androidSdkStubJar=${stubJar.get().asFile.absolutePath}",
            "-Djia.androidSdkStubAnnotations=${androidSdkStubAnnotations.asFile.absolutePath}",
        )
    }
}

tasks.test {
    useJUnit()
    useAndroidSdkStub()
    filter {
        excludeTestsMatching(androidStudioTests)
    }
}

intellijPlatformTesting {
    runIde {
        register("runAndroidStudio") {
            type = IntelliJPlatformType.AndroidStudio
            version = androidStudioVersion
        }
    }
    testIde {
        register("testAndroidStudio") {
            type = IntelliJPlatformType.AndroidStudio
            version = androidStudioVersion
            task {
                useJUnit()
                useAndroidSdkStub()
                filter {
                    includeTestsMatching(androidStudioTests)
                }
            }
        }
    }
}

tasks.jar {
    metaInf {
        from(rootDir.parentFile.resolve("LICENSE-LGPL")) {
            rename { "LICENSE" }
        }
        from(rootDir.parentFile.resolve("GPL-3.0.txt"))
    }
}

// CI's IDE folder names under .intellijPlatform/ides, as JSON: printCiBuildIdes for the IDEs the build and tests use
// (no network), printCiIdes for those plus the verifier's (CI's matrix; reads JetBrains' release feed).
tasks.register("printCiBuildIdes") {
    doLast {
        println(JsonOutput.toJson(mapOf("platform" to platformIde, "androidStudio" to androidStudioIde)))
    }
}

tasks.register("printCiIdes") {
    val verify = allVerifyIdes
    doLast {
        println(JsonOutput.toJson(mapOf("platform" to platformIde, "androidStudio" to androidStudioIde, "verify" to verify.get())))
    }
}
