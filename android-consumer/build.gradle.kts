plugins {
    alias(libs.plugins.android.application)
    id("com.etk2000.import-alias")
}

android {
    namespace = "com.etk2000.jia.androidconsumer"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        minSdk = 24
    }

    testOptions {
        unitTests.all {
            it.useJUnitPlatform()
        }
    }
}

// Nothing here is ever released, so a release variant would only build and test everything twice.
androidComponents {
    beforeVariants(selector().withBuildType("release")) {
        it.enable = false
    }
}

dependencies {
    testImplementation(libs.bundles.junit)
}

// ApiLevelSamples breaks lint's API-level and @IntDef checks on purpose, as controls for the IDE, so lint can't
// pass here. Its SDK API database also overflows the Gradle daemon's default heap.
tasks.matching { it.name.startsWith("lint") }.configureEach {
    enabled = false
}
