plugins {
    java
    id("com.etk2000.import-alias")
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(
            providers.gradleProperty("importAlias.jdk").getOrElse(libs.versions.jdk.get())
        )
    }
}

dependencies {
    testImplementation(libs.bundles.junit)
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
}

tasks.named<JavaCompile>("compileTestJava") {
    exclude("**/manual/InspectionErrorSamples.java")
}