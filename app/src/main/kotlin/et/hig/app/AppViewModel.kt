package et.hig.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import et.hig.app.data.LoadedLaw
import et.hig.app.data.Settings
import et.hig.core.ArticleRef
import et.hig.core.SourcePage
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
    val userData = app.userStore.data
    val settings = app.settingsStore.settings

    init {
        viewModelScope.launch {
            mutableLibrary.value = withContext(Dispatchers.Default) {
                runCatching { Library.Ready(app.repository.loadAll()) }
                    .getOrElse { Library.Failed(it.message ?: it.javaClass.simpleName) }
            }
        }
    }

    fun updateSettings(change: (Settings) -> Settings) = app.settingsStore.update(change)

    fun toggleBookmark(ref: ArticleRef) = app.userStore.update { it.toggleBookmark(ref, now()) }

    fun highlight(ref: ArticleRef, paragraph: String, color: Int?) =
        app.userStore.update { it.highlight(ref, paragraph, color, now()) }

    fun setNote(ref: ArticleRef, text: String) = app.userStore.update { it.setNote(ref, text, now()) }

    fun visit(ref: ArticleRef) = app.userStore.update { it.visit(ref, now()) }

    fun clearHistory() = app.userStore.update { it.clearHistory() }

    fun resetProgress() = app.userStore.update { it.resetProgress() }

    suspend fun sourcePages(lawId: String): List<SourcePage> =
        withContext(Dispatchers.IO) { app.repository.sourcePages(lawId) }

    private fun now() = System.currentTimeMillis()
}
