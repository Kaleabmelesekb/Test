package et.hig.app.data

import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class ThemeChoice(val label: String) {
    SYSTEM("Auto"), LIGHT("Light"), SEPIA("Sepia"), DARK("Dark")
}

data class Settings(val theme: ThemeChoice = ThemeChoice.SYSTEM, val textSize: Float = 17f)

fun bookmarkKey(lawId: String, article: Int) = "$lawId/$article"

/** Text appearance and bookmarks. */
class Store(private val preferences: SharedPreferences) {
    private val settingsState = MutableStateFlow(
        Settings(
            theme = ThemeChoice.entries.find { it.name == preferences.getString("theme", null) }
                ?: ThemeChoice.SYSTEM,
            textSize = preferences.getFloat("textSize", Settings().textSize),
        ),
    )
    val settings: StateFlow<Settings> = settingsState.asStateFlow()

    private val bookmarkState =
        MutableStateFlow(preferences.getStringSet("bookmarks", null).orEmpty().toSet())
    val bookmarks: StateFlow<Set<String>> = bookmarkState.asStateFlow()

    fun update(change: (Settings) -> Settings) {
        settingsState.update(change)
        preferences.edit {
            putString("theme", settingsState.value.theme.name)
            putFloat("textSize", settingsState.value.textSize)
        }
    }

    fun toggleBookmark(lawId: String, article: Int) {
        val key = bookmarkKey(lawId, article)
        bookmarkState.update { if (key in it) it - key else it + key }
        preferences.edit { putStringSet("bookmarks", bookmarkState.value) }
    }
}
