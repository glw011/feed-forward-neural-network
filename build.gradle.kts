// Shared configuration for every module. Module-specific dependencies live in each
// module's own build.gradle.kts.
import java.util.Properties

val catalog = libs

// The app version (and name/id) live in one file: app/src/main/resources/app.properties.
val appProperties = Properties().apply {
    file("app/src/main/resources/app.properties").reader(Charsets.UTF_8).use { load(it) }
}

allprojects {
    group = "io.github.glw011.ffnn"
    version = appProperties.getProperty("app.version")
}

subprojects {
    apply(plugin = "java-library")

    extensions.configure<JavaPluginExtension> {
        toolchain { languageVersion = JavaLanguageVersion.of(21) }
    }

    tasks.withType<JavaCompile>().configureEach {
        options.encoding = "UTF-8"
    }

    dependencies {
        "testImplementation"(platform(catalog.junit.bom))
        "testImplementation"(catalog.junit.jupiter)
        "testImplementation"(catalog.assertj)
        "testRuntimeOnly"(catalog.junit.platform.launcher)
    }

    // `test` runs everything except tests tagged "slow" (see the slowTest task added in #12).
    tasks.named<Test>("test") {
        useJUnitPlatform { excludeTags("slow") }
    }
}
