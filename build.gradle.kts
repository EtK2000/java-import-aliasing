
val pluginBuild = gradle.includedBuild("plugin")

tasks.register("build") {
    group = "build"
    description = "Builds and tests the plugin modules and the consumers."
    dependsOn(pluginBuild.task(":build"))
    dependsOn(":consumer:build")
    dependsOn(":android-consumer:build")
}

tasks.register("check") {
    group = "verification"
    description = "Runs the plugin modules' tests and the consumers' tests."
    dependsOn(pluginBuild.task(":check"))
    dependsOn(":consumer:check")
    dependsOn(":android-consumer:check")
}

tasks.register("clean") {
    group = "build"
    description = "Cleans the plugin modules and the consumers."
    dependsOn(pluginBuild.task(":clean"))
    dependsOn(":consumer:clean")
    dependsOn(":android-consumer:clean")
}

tasks.register("publishPluginToMavenLocal") {
    group = "publishing"
    description =
        "Publishes the annotations, javac plugin, and gradle plugin (with marker) to Maven Local."
    dependsOn(pluginBuild.task(":publishToMavenLocal"))
}

val intellijPluginBuild = gradle.includedBuild("java-import-aliasing-intellij-plugin")

tasks.register("buildIntellijPlugin") {
    group = "build"
    description =
        "Tests and packages the companion IntelliJ/Android Studio plugin (downloads IntelliJ IDEA and Android Studio on demand)."
    dependsOn(intellijPluginBuild.task(":test"))
    dependsOn(intellijPluginBuild.task(":testAndroidStudio"))
    dependsOn(intellijPluginBuild.task(":buildPlugin"))
}

tasks.register("verifyIntellijPlugin") {
    group = "verification"
    description = "Runs JetBrains' plugin verifier on the IDE plugin against the IDEs it supports (downloads them on demand)."
    dependsOn(intellijPluginBuild.task(":verifyPlugin"))
}

tasks.register("runIntellijPlugin") {
    group = "run"
    description =
        "Launches a sandboxed IntelliJ IDEA with the import-alias IDE plugin preloaded (blocks until the IDE is closed)."
    dependsOn(intellijPluginBuild.task(":runIde"))
}

tasks.register("runAndroidStudioPlugin") {
    group = "run"
    description =
        "Launches a sandboxed Android Studio with the import-alias IDE plugin preloaded (blocks until the IDE is closed)."
    dependsOn(intellijPluginBuild.task(":runAndroidStudio"))
}