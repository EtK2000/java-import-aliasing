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