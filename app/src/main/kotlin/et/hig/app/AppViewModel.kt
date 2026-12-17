package et.hig.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import et.hig.app.data.LoadedLaw
import et.hig.app.data.Settings
import et.hig.core.ArticleRef
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface Library {
    data object Loading : Library
    data class Ready(val laws: List<LoadedLaw>) : Library
    data class Failed(val message: String) : Library
}

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as HigApplication

    private val mutableLibrary = MutableStateFlow<Library>(Library.Loading)
    val library = mutableLibrary.asStateFlow()
    val settings = app.settingsStore.settings
    val userData = app.userStore.data

    init {
        viewModelScope.launch {
            mutableLibrary.value = withContext(Dispatchers.Default) {
                runCatching { Library.Ready(app.repository.loadAll()) }
                    .getOrElse { Library.Failed(it.message ?: it.javaClass.simpleName) }
            }
        }
    }

    fun update(change: (Settings) -> Settings) = app.settingsStore.update(change)

    fun toggleBookmark(ref: ArticleRef) = app.userStore.update { it.toggleBookmark(ref, now()) }

    fun highlight(ref: ArticleRef, paragraph: String, color: Int?, start: Int, end: Int) =
        app.userStore.update { it.highlight(ref, paragraph, color, now(), start, end) }

    fun setNote(ref: ArticleRef, text: String) = app.userStore.update { it.setNote(ref, text, now()) }

    fun visit(ref: ArticleRef) = app.userStore.update { it.visit(ref, now()) }

    fun clearHistory() = app.userStore.update { it.clearHistory() }

    fun openTab(ref: ArticleRef) = app.userStore.update { it.openTab(ref) }

    fun closeTab(ref: ArticleRef) = app.userStore.update { it.closeTab(ref) }

    fun createFolder(name: String, first: ArticleRef) = app.userStore.update {
        val made = it.createFolder(name)
        if (made === it) it else made.toggleInFolder(name.trim(), first)
    }

    fun toggleInFolder(name: String, ref: ArticleRef) = app.userStore.update { it.toggleInFolder(name, ref) }

    fun deleteFolder(name: String) = app.userStore.update { it.deleteFolder(name) }

    fun toggleStudied(ref: ArticleRef) = app.userStore.update { it.toggleStudied(ref) }

    private fun now() = System.currentTimeMillis()
}
