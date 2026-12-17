package et.hig.core

import java.io.File

/** Reads the real law files, so the tests check what the app ships. */
object TestFiles {
    private val root: File by lazy {
        System.getProperty("repo.root")?.let(::File)
            ?: generateSequence(File("").absoluteFile) { it.parentFile }
                .first { File(it, "legal-sources").isDirectory }
    }

    private const val LAW = "app/src/main/assets/laws/commercial-code-1243-2021"

    fun read(path: String): String = File(root, path).readText(Charsets.UTF_8)

    val source by lazy { read("legal-sources/commercial-code-1243-2021.source.txt") }
    val shippedSource by lazy { read("$LAW/source.txt") }
    val data by lazy { read("$LAW/law.tsv") }
    val catalog by lazy { read("app/src/main/assets/laws/catalog.tsv") }
    val law by lazy { LawParser.parse(data) }
    val info by lazy { Catalog.parse(catalog).single() }
}
