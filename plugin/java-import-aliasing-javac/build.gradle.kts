plugins {
    `java-library`
    `maven-publish`
}

description = "javac plugin that rewrites @Import type aliases to their real types during compilation."

extra["licenseSpdx"] = "LGPL-3.0-or-later"

val importAliasTestJdk = providers.gradleProperty("importAlias.jdk")

val javacExports = rootProject.extra["javacExports"].toString().split(" ")

dependencies {
    testImplementation(project(":java-import-aliasing-annotations"))
    testImplementation(libs.bundles.junit)
}

tasks.withType<JavaCompile>().configureEach {
    options.compilerArgs.addAll(javacExports)
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
    jvmArgs(javacExports)
    if (importAliasTestJdk.isPresent) {
        javaLauncher = javaToolchains.launcherFor {
            languageVersion = JavaLanguageVersion.of(importAliasTestJdk.get())
        }
    }
}

publishing {
    publications {
        create<MavenPublication>("maven") {
            from(components["java"])
        }
    }
}