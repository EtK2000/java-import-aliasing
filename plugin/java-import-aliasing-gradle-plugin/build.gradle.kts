plugins {
    `java-gradle-plugin`
    `maven-publish`
}

description = "Gradle plugin that wires the import-alias annotations and javac plugin into a build."

extra["licenseSpdx"] = "LGPL-3.0-or-later"

val generatedResourcesDir = layout.buildDirectory.dir("generated/resources/build-info")

val generateBuildInfo = tasks.register<WriteProperties>("generateBuildInfo") {
    destinationFile = generatedResourcesDir.map { it.file("com/etk2000/jia/gradle/import-alias.properties") }
    property("group", project.group.toString())
    property("version", project.version.toString())
    property("addExports", rootProject.extra["javacExports"].toString())
}

sourceSets.named("main") {
    resources.srcDir(generateBuildInfo.map { generatedResourcesDir.get() })
}

gradlePlugin {
    plugins {
        create("importAlias") {
            id = "com.etk2000.import-alias"
            implementationClass = "com.etk2000.jia.gradle.ImportAliasGradlePlugin"
        }
    }
}

val functionalTestArtifacts = configurations.create("functionalTestArtifacts") {
    isCanBeConsumed = false
    isCanBeResolved = true
}

dependencies {
    functionalTestArtifacts(project(":java-import-aliasing-annotations"))
    functionalTestArtifacts(project(":java-import-aliasing-javac"))

    testImplementation(gradleTestKit())
    testImplementation(libs.bundles.junit)
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
    dependsOn(functionalTestArtifacts)
    doFirst {
        systemProperty(
            "importAlias.artifactDirs",
            functionalTestArtifacts.files.joinToString(File.pathSeparator) { it.parentFile.absolutePath }
        )
    }
}

publishing {
    publications {
        create<MavenPublication>("maven") {
            from(components["java"])
        }
    }
}