package app.ram

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

sealed interface Heard {
    data class Words(val text: String) : Heard
    data object Silence : Heard
    /** The phone's recogniser could not run: no internet, not installed, or refused. */
    data class Failed(val code: Int) : Heard
}

/** The phone's own recogniser. Much better with mixed Hindi and English than the small offline model. */
class Ears(private val ctx: Context, private val prefs: Prefs) {
    val available get() = SpeechRecognizer.isRecognitionAvailable(ctx)

    suspend fun listen(partial: (String) -> Unit = {}): Heard = withContext(Dispatchers.Main) {
        if (!available) return@withContext Heard.Failed(0)
        val result = CompletableDeferred<Heard>()
        val sr = SpeechRecognizer.createSpeechRecognizer(ctx)
        var soFar = ""
        sr.setRecognitionListener(object : RecognitionListener {
            override fun onResults(b: Bundle) {
                val t = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty().ifBlank { soFar }
                result.complete(if (t.isBlank()) Heard.Silence else Heard.Words(t))
            }
            override fun onPartialResults(b: Bundle) {
                b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.takeIf { it.isNotBlank() }?.let { soFar = it; partial(it) }
            }
            override fun onError(code: Int) {
                result.complete(when {
                    soFar.isNotBlank() -> Heard.Words(soFar)
                    code == SpeechRecognizer.ERROR_NO_MATCH || code == SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> Heard.Silence
                    else -> Heard.Failed(code)
                })
            }
            override fun onReadyForSpeech(b: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(v: Float) {}
            override fun onBufferReceived(b: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(t: Int, b: Bundle?) {}
        })
        try {
            sr.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, prefs.language)
                .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                .putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, ctx.packageName)
                // People pause while remembering the next item.
                .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2500L)
                .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 2000L))
            withTimeoutOrNull(30_000) { result.await() } ?: if (soFar.isBlank()) Heard.Silence else Heard.Words(soFar)
        } catch (e: SecurityException) {
            Heard.Failed(SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS)
        } finally {
            withContext(NonCancellable) { sr.destroy() }
        }
    }
}
