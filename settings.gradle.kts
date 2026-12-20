plugins {
    // Lets Gradle download a matching JDK if the Java 21 toolchain isn't installed.
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

dependencyResolutionManagement {
    repositories { mavenCentral() }
}

rootProject.name = "feed-forward-neural-network"

include("engine", "data", "app", "gui")

// The legacy command-line menus (FR-90): kept compiling, not finished, not part of the GUI distribution.
include("cli")
