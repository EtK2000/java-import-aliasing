plugins {
    `java-library`
    `maven-publish`
}

description = "Source-retention @Import annotations for declaring Java type aliases."

extra["licenseSpdx"] = "Apache-2.0"

publishing {
    publications {
        create<MavenPublication>("maven") {
            from(components["java"])
        }
    }
}