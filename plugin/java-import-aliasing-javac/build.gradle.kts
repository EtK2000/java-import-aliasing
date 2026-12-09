plugins {
    `java-library`
    id("com.vanniktech.maven.publish")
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

tasks.withType<Javadoc>().configureEach {
    (options as CoreJavadocOptions).addMultilineStringsOption("-add-exports").value =
        javacExports.map { it.removePrefix("--add-exports=") }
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
