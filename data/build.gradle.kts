import java.net.URI
import java.security.MessageDigest

// Dataset model and readers: depends only on the JDK.
//
// The MNIST files (~11 MB) are downloaded at build time, verified, and packaged as resources.
// They are never committed to git. Override the mirror with -PmnistMirror=https://...

abstract class DownloadMnist : DefaultTask() {
    @get:Input abstract val mirror: Property<String>
    @get:Input abstract val files: MapProperty<String, String>   // file name -> SHA-256
    @get:OutputDirectory abstract val cacheDir: DirectoryProperty    // survives `clean`, cached by CI
    @get:OutputDirectory abstract val resourceDir: DirectoryProperty

    @TaskAction
    fun download() {
        val target = resourceDir.get().asFile.resolve("io/github/glw011/ffnn/data/mnist")
        target.mkdirs()
        for ((name, sha) in files.get()) {
            val cached = cacheDir.get().asFile.resolve(name)
            if (!cached.isFile || sha256(cached) != sha) {
                val url = mirror.get().trimEnd('/') + "/" + name
                logger.lifecycle("Downloading $url")
                val tmp = File(cached.path + ".part")
                URI(url).toURL().openStream().use { input -> tmp.outputStream().use { input.copyTo(it) } }
                val actual = sha256(tmp)
                if (actual != sha) {
                    tmp.delete()
                    throw GradleException("Checksum mismatch for $name from $url: expected $sha but got $actual")
                }
                tmp.renameTo(cached)
            }
            cached.copyTo(target.resolve(name), overwrite = true)
        }
    }

    private fun sha256(file: File): String =
        MessageDigest.getInstance("SHA-256").digest(file.readBytes()).joinToString("") { "%02x".format(it) }
}

val downloadMnist = tasks.register<DownloadMnist>("downloadMnist") {
    group = "build setup"
    description = "Downloads and verifies the MNIST dataset files."
    mirror = providers.gradleProperty("mnistMirror").orElse("https://storage.googleapis.com/cvdf-datasets/mnist/")
    files = mapOf(
        "train-images-idx3-ubyte.gz" to "440fcabf73cc546fa21475e81ea370265605f56be210a4024d2ca8f203523609",
        "train-labels-idx1-ubyte.gz" to "3552534a0a558bbed6aed32b30c495cca23d567ec52cac8be1a0730e8010255c",
        "t10k-images-idx3-ubyte.gz" to "8d422c7b0a1c1c79245a5bcf07fe86e33eeafee792b84584aec276f5a2dbc4e6",
        "t10k-labels-idx1-ubyte.gz" to "f7ae60f92e00ec6debd23a6088c31dbd2371eca3ffa0defaefb259924204aec6",
    )
    cacheDir = rootProject.layout.projectDirectory.dir(".mnist-cache")
    resourceDir = layout.buildDirectory.dir("generated/mnist-resources")
}

sourceSets.main {
    resources.srcDir(downloadMnist.map { it.resourceDir })
}
