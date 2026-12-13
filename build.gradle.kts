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

    // `test` runs everything except tests tagged "slow"; `slowTest` runs only those
    // (e.g. full MNIST training). CI runs slowTest in a separate Linux job.
    tasks.named<Test>("test") {
        useJUnitPlatform { excludeTags("slow") }
    }
    val testSourceSet = the<SourceSetContainer>()["test"]
    tasks.register<Test>("slowTest") {
        description = "Runs tests tagged 'slow' (full MNIST training runs)."
        group = "verification"
        testClassesDirs = testSourceSet.output.classesDirs
        classpath = testSourceSet.runtimeClasspath
        useJUnitPlatform { includeTags("slow") }
        maxHeapSize = "1g"
        testLogging { showStandardStreams = true }
        shouldRunAfter(tasks.named("test"))
    }
}
