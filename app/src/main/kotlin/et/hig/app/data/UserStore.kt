package et.hig.app.data

import android.util.AtomicFile
import android.util.Log
import et.hig.core.UserData
import et.hig.core.UserDataCodec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.File
import java.io.IOException
import java.util.concurrent.Executors

/** Bookmarks, highlights, notes and history, kept in one private file. */
class UserStore(target: File) {
    private val file = AtomicFile(target)
    private val writer = Executors.newSingleThreadExecutor()
    private val state = MutableStateFlow(load())
    val data: StateFlow<UserData> = state.asStateFlow()

    fun update(change: (UserData) -> UserData) {
        state.update(change)
        writer.execute(::save)
    }

    private fun load(): UserData =
        try {
            UserDataCodec.decode(file.readFully().toString(Charsets.UTF_8))
        } catch (e: IOException) {
            UserData() // first launch: there is no file yet
        }

    /** Atomic, so a crash or flat battery cannot leave half a file behind. */
    private fun save() {
        try {
            val stream = file.startWrite()
            try {
                stream.write(UserDataCodec.encode(state.value).toByteArray(Charsets.UTF_8))
                file.finishWrite(stream)
            } catch (e: IOException) {
                file.failWrite(stream)
                throw e
            }
        } catch (e: IOException) {
            Log.e("Hig", "Could not save reader data", e)
        }
    }
}
