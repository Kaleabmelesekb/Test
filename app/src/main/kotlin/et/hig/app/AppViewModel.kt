package et.hig.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import et.hig.app.data.LoadedLaw
import et.hig.app.data.Settings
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
    val settings = app.store.settings
    val bookmarks = app.store.bookmarks

    init {
        viewModelScope.launch {
            mutableLibrary.value = withContext(Dispatchers.Default) {
                runCatching { Library.Ready(app.repository.loadAll()) }
                    .getOrElse { Library.Failed(it.message ?: it.javaClass.simpleName) }
            }
        }
    }

    fun update(change: (Settings) -> Settings) = app.store.update(change)

    fun toggleBookmark(lawId: String, article: Int) = app.store.toggleBookmark(lawId, article)
}
