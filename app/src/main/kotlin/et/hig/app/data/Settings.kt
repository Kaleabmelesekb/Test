package et.hig.app.data

import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class ThemeChoice(val label: String) {
    SYSTEM("Auto"), LIGHT("Light"), SEPIA("Sepia"), DARK("Dark"), BLACK("Black")
}

data class Settings(
    val theme: ThemeChoice = ThemeChoice.SYSTEM,
    val textSize: Float = 17f,
    val lineSpacing: Float = 1.5f,
    val serif: Boolean = true,
    val keepScreenOn: Boolean = false,
    val linkReferences: Boolean = true,
    val justify: Boolean = true,
)

class SettingsStore(private val preferences: SharedPreferences) {
    private val state = MutableStateFlow(load())
    val settings: StateFlow<Settings> = state.asStateFlow()

    fun update(change: (Settings) -> Settings) {
        state.update(change)
        val s = state.value
        preferences.edit {
            putString("theme", s.theme.name)
            putFloat("textSize", s.textSize)
            putFloat("lineSpacing", s.lineSpacing)
            putBoolean("serif", s.serif)
            putBoolean("keepScreenOn", s.keepScreenOn)
            putBoolean("linkReferences", s.linkReferences)
            putBoolean("justify", s.justify)
        }
    }

    private fun load(): Settings {
        val d = Settings()
        return Settings(
            theme = ThemeChoice.entries.find { it.name == preferences.getString("theme", null) } ?: d.theme,
            textSize = preferences.getFloat("textSize", d.textSize),
            lineSpacing = preferences.getFloat("lineSpacing", d.lineSpacing),
            serif = preferences.getBoolean("serif", d.serif),
            keepScreenOn = preferences.getBoolean("keepScreenOn", d.keepScreenOn),
            linkReferences = preferences.getBoolean("linkReferences", d.linkReferences),
            justify = preferences.getBoolean("justify", d.justify),
        )
    }
}
