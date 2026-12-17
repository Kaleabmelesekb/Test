package et.hig.app

import android.app.Application
import et.hig.app.data.LawRepository
import et.hig.app.data.SettingsStore
import et.hig.app.data.UserStore
import java.io.File

class HigApplication : Application() {
    val repository by lazy { LawRepository(assets) }
    val userStore by lazy { UserStore(File(filesDir, "reader-data.tsv")) }
    val settingsStore by lazy { SettingsStore(getSharedPreferences("reader", MODE_PRIVATE)) }
}
