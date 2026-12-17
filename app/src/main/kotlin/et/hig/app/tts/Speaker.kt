package et.hig.app.tts

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

/** Reads text aloud with the phone's speech engine. */
class Speaker(context: Context) {
    var isSpeaking by mutableStateOf(false)
        private set

    private var ready = false
    private val engine = TextToSpeech(context.applicationContext) { status ->
        ready = status == TextToSpeech.SUCCESS
    }

    /** Returns false when the phone has no working speech engine. */
    fun speak(parts: List<String>): Boolean {
        if (!ready) return false
        engine.setLanguage(Locale.US)
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = Unit

            override fun onDone(utteranceId: String?) {
                if (utteranceId == LAST) isSpeaking = false
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                isSpeaking = false
            }
        })
        engine.stop()
        val chunks = parts.flatMap { it.chunked(TextToSpeech.getMaxSpeechInputLength()) }
        chunks.forEachIndexed { index, chunk ->
            val id = if (index == chunks.lastIndex) LAST else "part-$index"
            engine.speak(chunk, TextToSpeech.QUEUE_ADD, null, id)
        }
        isSpeaking = chunks.isNotEmpty()
        return true
    }

    fun stop() {
        engine.stop()
        isSpeaking = false
    }

    fun shutdown() {
        engine.stop()
        engine.shutdown()
    }

    private companion object {
        const val LAST = "last"
    }
}
