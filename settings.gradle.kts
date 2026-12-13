plugins {
    // Lets Gradle download a matching JDK if the Java 21 toolchain isn't installed.
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

dependencyResolutionManagement {
    repositories { mavenCentral() }
}

rootProject.name = "feed-forward-neural-network"

include("engine", "data", "app", "gui")

// The legacy `cli` module stays out of the build until issue #38 (roadmap 3.8)
// updates it to compile against the new `app` services.
