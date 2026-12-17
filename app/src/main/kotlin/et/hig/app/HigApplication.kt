package et.hig.app

import android.app.Application
import et.hig.app.data.LawRepository
import et.hig.app.data.Store

class HigApplication : Application() {
    val repository by lazy { LawRepository(assets) }
    val store by lazy { Store(getSharedPreferences("reader", MODE_PRIVATE)) }
}
