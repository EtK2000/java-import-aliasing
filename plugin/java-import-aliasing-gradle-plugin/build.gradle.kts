plugins {
    `java-gradle-plugin`
    id("com.gradle.plugin-publish")
    id("com.vanniktech.maven.publish")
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
            displayName = "Java Import Aliasing"
            description = project.description
            tags = listOf("java", "javac", "import", "alias", "type-alias")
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
    systemProperty("importAlias.version", project.version.toString())
    systemProperty("importAlias.agpVersion", libs.plugins.android.application.get().version.requiredVersion)
    systemProperty("importAlias.compileSdk", libs.versions.android.compileSdk.get())
    doFirst {
        systemProperty(
            "importAlias.artifactDirs",
            functionalTestArtifacts.files.joinToString(File.pathSeparator) { it.parentFile.absolutePath }
        )
    }
}
