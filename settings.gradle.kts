plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
    }
}

rootProject.name = "java-import-aliasing"

includeBuild("plugin")

includeBuild("java-import-aliasing-intellij-plugin")

include("consumer")