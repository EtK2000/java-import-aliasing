pluginManagement {
    repositories {
        gradlePluginPortal()
        // The Maven Central publishing plugin is only published to Maven Central.
        mavenCentral()
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
    }
    versionCatalogs {
        create("libs") {
            from(files("../gradle/libs.versions.toml"))
        }
    }
}

rootProject.name = "import-alias-plugin"

include(
    "java-import-aliasing-annotations",
    "java-import-aliasing-gradle-plugin",
    "java-import-aliasing-javac"
)