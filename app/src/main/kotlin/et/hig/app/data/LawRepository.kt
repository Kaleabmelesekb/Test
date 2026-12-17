package et.hig.app.data

import android.content.res.AssetManager
import et.hig.core.Catalog
import et.hig.core.Law
import et.hig.core.LawInfo
import et.hig.core.LawParser
import et.hig.core.SearchIndex
import et.hig.core.SourcePage
import et.hig.core.SourcePages

class LoadedLaw(val info: LawInfo, val law: Law, val index: SearchIndex)

fun List<LoadedLaw>.byId(id: String?): LoadedLaw = firstOrNull { it.info.id == id } ?: first()

/** Laws are read from the app's assets; `laws/catalog.tsv` lists them. */
class LawRepository(private val assets: AssetManager) {

    fun loadAll(): List<LoadedLaw> = Catalog.parse(read("laws/catalog.tsv")).map { info ->
        val law = LawParser.parse(read("laws/${info.id}/law.tsv"))
        LoadedLaw(info, law, SearchIndex(info.id, law))
    }

    fun sourcePages(lawId: String): List<SourcePage> = SourcePages.split(read("laws/$lawId/source.txt"))

    private fun read(path: String): String =
        assets.open(path).bufferedReader(Charsets.UTF_8).use { it.readText() }
}
