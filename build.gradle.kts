
val pluginBuild = gradle.includedBuild("plugin")

tasks.register("build") {
    group = "build"
    description = "Builds and tests the plugin modules and the consumer."
    dependsOn(pluginBuild.task(":build"))
    dependsOn(":consumer:build")
}

tasks.register("check") {
    group = "verification"
    description = "Runs the plugin modules' tests and the consumer's tests."
    dependsOn(pluginBuild.task(":check"))
    dependsOn(":consumer:check")
}

tasks.register("clean") {
    group = "build"
    description = "Cleans the plugin modules and the consumer."
    dependsOn(pluginBuild.task(":clean"))
    dependsOn(":consumer:clean")
}

tasks.register("publishPluginToMavenLocal") {
    group = "publishing"
    description =
        "Publishes the annotations, javac plugin, and gradle plugin (with marker) to Maven Local."
    dependsOn(pluginBuild.task(":publishToMavenLocal"))
}
