import java.util.Properties

plugins {
    application
}

dependencies {
    implementation(project(":app"))
    implementation(libs.flatlaf)
}

val appProperties = Properties().apply {
    rootProject.file("app/src/main/resources/app.properties").reader(Charsets.UTF_8).use { load(it) }
}
val mainClassName = "io.github.glw011.ffnn.gui.Main"

application {
    mainClass = mainClassName
    applicationName = appProperties.getProperty("app.id")
}

tasks.named<JavaExec>("run") {
    maxHeapSize = "2g"
}

tasks.named<Test>("test") {
    systemProperty("java.awt.headless", "true")
}

// One runnable jar with every dependency inside: java -jar gui/build/dist/<app.id>-<version>.jar
val runtimeClasspath = configurations.runtimeClasspath
tasks.register<Jar>("fatJar") {
    group = "distribution"
    description = "Builds a runnable jar that contains the app and all its dependencies."
    archiveBaseName = appProperties.getProperty("app.id")
    archiveClassifier = ""
    destinationDirectory = layout.buildDirectory.dir("dist")
    manifest {
        attributes(
            "Main-Class" to mainClassName,
            "Implementation-Title" to appProperties.getProperty("app.name"),
            "Implementation-Version" to project.version,
            "Multi-Release" to "true",
        )
    }
    from(sourceSets.main.map { it.output })
    dependsOn(runtimeClasspath)
    from(runtimeClasspath.map { cp -> cp.filter { it.name.endsWith(".jar") }.map { zipTree(it) } })
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    exclude("META-INF/*.SF", "META-INF/*.DSA", "META-INF/*.RSA", "module-info.class", "META-INF/versions/*/module-info.class")
}
