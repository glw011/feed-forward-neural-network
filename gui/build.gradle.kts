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

// Native installer for the OS this runs on (.deb on Linux, .msi on Windows, .dmg on macOS), with its own
// Java runtime inside, so nothing needs to be installed first. Name, id, and version come from
// app.properties. Output: gui/build/installers/<app.id>-<version>.<deb|msi|dmg>
val osName = System.getProperty("os.name").lowercase()
val isWindows = osName.contains("windows")
val isMac = osName.contains("mac")
val installerType = when {
    isWindows -> "msi"
    isMac -> "dmg"
    else -> "deb"
}
val appName = appProperties.getProperty("app.name")
val appId = appProperties.getProperty("app.id")
val appVersion = project.version.toString()
val jpackageTool = javaToolchains.launcherFor { languageVersion = JavaLanguageVersion.of(21) }
    .map { it.metadata.installationPath.file(if (isWindows) "bin/jpackage.exe" else "bin/jpackage").asFile.absolutePath }
val fatJarTask = tasks.named<Jar>("fatJar")
val installersDir = layout.buildDirectory.dir("installers")

// jpackage bundles every file in --input, so give it a folder with only this build's jar (dist/ can still
// hold jars from older versions or an earlier app name).
val jpackageInput = tasks.register<Sync>("jpackageInput") {
    from(fatJarTask)
    into(layout.buildDirectory.dir("jpackage-input"))
}

tasks.register<Exec>("jpackage") {
    group = "distribution"
    description = "Builds a native installer for this OS that bundles a Java runtime."
    dependsOn(fatJarTask, jpackageInput)
    val jar = fatJarTask.flatMap { it.archiveFile }
    val out = installersDir
    inputs.file(jar)
    outputs.dir(out)

    val args = mutableListOf(
        jpackageTool.get(),
        "--type", installerType,
        "--name", appName,
        "--description", "Build, train, and test neural networks that read handwritten digits.",
        "--vendor", appName,
        "--input", layout.buildDirectory.dir("jpackage-input").get().asFile.absolutePath,
        "--main-jar", fatJarTask.get().archiveFileName.get(),
        "--main-class", mainClassName,
        "--dest", out.get().asFile.absolutePath,
        "--java-options", "-Xmx2g",
    )
    // macOS refuses versions that start with 0, so 0.x builds keep jpackage's default there; the file name
    // below still carries the real version.
    if (!(isMac && appVersion.startsWith("0"))) args += listOf("--app-version", appVersion.substringBefore('-'))
    when {
        isWindows -> args += listOf("--win-menu", "--win-shortcut", "--win-dir-chooser", "--win-per-user-install",
            "--win-menu-group", appName, "--win-upgrade-uuid", "a1d7aaef-b368-4ab1-949d-d2fc70c92cc2")
        isMac -> args += listOf("--mac-package-identifier", "io.github.glw011.$appId", "--mac-package-name", appName)
        else -> args += listOf("--linux-package-name", appId, "--linux-shortcut", "--linux-menu-group", "Education",
            "--linux-app-category", "education")
    }
    commandLine(args)

    // Plain locals only below: the configuration cache can't keep references to the build script itself.
    val finalName = "$appId-$appVersion.$installerType"
    val extension = ".$installerType"
    doFirst {
        val dir = out.get().asFile
        dir.deleteRecursively() // jpackage won't overwrite an existing installer
        dir.mkdirs()
    }
    doLast {
        val dir = out.get().asFile
        val made = dir.listFiles { f -> f.name.endsWith(extension) }.orEmpty().single()
        if (made.name != finalName) check(made.renameTo(dir.resolve(finalName))) { "Couldn't rename $made" }
        println("Installer: " + dir.resolve(finalName))
    }
}
