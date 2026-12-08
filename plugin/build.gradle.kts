val jdkVersion = libs.versions.jdk.get()

val projectUrl = "https://github.com/EtK2000/java-import-aliasing"

val repoRoot = rootDir.parentFile

// The javac internals the plugin's code touches: its own build compiles against them, and the gradle plugin opens
// them to every javac it forks. Space-separated, so subprojects can read it back without a cast.
extra["javacExports"] = listOf("api", "tree", "util")
    .joinToString(" ") { "--add-exports=jdk.compiler/com.sun.tools.javac.$it=ALL-UNNAMED" }

val licenseMetadata = mapOf(
    "Apache-2.0" to Triple(
        "LICENSE-APACHE",
        "Apache License, Version 2.0",
        "https://www.apache.org/licenses/LICENSE-2.0"
    ),
    "LGPL-3.0-or-later" to Triple(
        "LICENSE-LGPL",
        "GNU Lesser General Public License v3.0 or later",
        "https://www.gnu.org/licenses/lgpl-3.0.html"
    )
)

allprojects {
    group = "com.etk2000"
    version = "1.0.0"

    pluginManager.withPlugin("java") {
        configure<JavaPluginExtension> {
            toolchain {
                languageVersion = JavaLanguageVersion.of(jdkVersion)
            }
        }
    }

    pluginManager.withPlugin("maven-publish") {
        afterEvaluate {
            val spdx = extra.properties["licenseSpdx"] as? String
                ?: error(
                    "$path applies maven-publish but sets no `licenseSpdx`. Set it explicitly; a " +
                        "default here would let a new module publish under the wrong license silently."
                )
            val (licenseFile, licenseName, licenseUrl) = licenseMetadata[spdx]
                ?: error("$path declares unknown licenseSpdx '$spdx'; add it to licenseMetadata.")
            val moduleDescription = description
                ?: error("$path applies maven-publish but sets no `description` for its pom.")

            tasks.named<Jar>("jar") {
                metaInf {
                    from(repoRoot.resolve(licenseFile)) {
                        rename { "LICENSE" }
                    }
                    if (spdx == "LGPL-3.0-or-later") {
                        from(repoRoot.resolve("GPL-3.0.txt"))
                    }
                }
            }

            configure<PublishingExtension> {
                publications.withType<MavenPublication>().configureEach {
                    pom {
                        name = "${project.group}:${project.name}"
                        description = moduleDescription
                        url = projectUrl
                        licenses {
                            license {
                                name = licenseName
                                url = licenseUrl
                                distribution = "repo"
                            }
                        }
                        developers {
                            developer {
                                id = "EtK2000"
                                name = "Eytan Novick"
                            }
                        }
                        scm {
                            connection = "scm:git:$projectUrl.git"
                            developerConnection = "scm:git:ssh://git@github.com/EtK2000/java-import-aliasing.git"
                            url = projectUrl
                        }
                    }
                }
            }
        }
    }
}

tasks.register("build") {
    group = "build"
    description = "Builds and tests all import-alias modules."
    dependsOn(subprojects.map { "${it.path}:build" })
}

tasks.register("check") {
    group = "verification"
    description = "Runs all import-alias module tests."
    dependsOn(subprojects.map { "${it.path}:check" })
}

tasks.register("clean") {
    group = "build"
    description = "Deletes every import-alias module's build directory."
    dependsOn(subprojects.map { "${it.path}:clean" })
}

tasks.register("publishToMavenLocal") {
    group = "publishing"
    description = "Publishes all import-alias modules to Maven Local."
    dependsOn(subprojects.map { "${it.path}:publishToMavenLocal" })
}