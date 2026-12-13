import org.jetbrains.changelog.Changelog
import org.jetbrains.intellij.platform.gradle.IntelliJPlatformType
import org.jetbrains.intellij.platform.gradle.TestFrameworkType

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

dependencies {
    intellijPlatform {
        intellijIdea("2026.1")
        bundledPlugin("com.intellij.java")
        testFramework(TestFrameworkType.Platform)
        testFramework(TestFrameworkType.Plugin.Java)
    }
    testImplementation("junit:junit:4.13.2")
}

changelog {
    path = rootDir.parentFile.resolve("CHANGELOG.md").absolutePath
    groups.empty()
}

intellijPlatform {
    pluginConfiguration {
        ideaVersion {
            sinceBuild = "261"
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

val androidStudioVersion = "2026.2.2.11"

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