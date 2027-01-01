package app.ram

import android.content.Context
import android.media.AudioAttributes
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Ram's voice: whichever Hindi or Indian-English voice on the phone the owner picked. */
class Mouth(ctx: Context, private val prefs: Prefs) {
    private val ready = CompletableDeferred<Boolean>()
    private val waiting = ConcurrentHashMap<String, CompletableDeferred<Unit>>()
    private val count = AtomicInteger()
    private val busy = AtomicInteger()
    @Volatile private var quietSince = 0L

    private val tts: TextToSpeech = TextToSpeech(ctx) { ready.complete(it == TextToSpeech.SUCCESS) }

    init {
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String) {}
            override fun onDone(id: String) { waiting.remove(id)?.complete(Unit) }
            @Deprecated("Deprecated in Java") override fun onError(id: String) { waiting.remove(id)?.complete(Unit) }
            override fun onStop(id: String, interrupted: Boolean) { waiting.remove(id)?.complete(Unit) }
        })
    }

    /** True while Ram is speaking and for a moment after, so he never answers his own voice. */
    val talking get() = busy.get() > 0 || System.currentTimeMillis() - quietSince < 350

    suspend fun say(text: String, alarm: Boolean = false, voice: String? = prefs.voice) {
        if (text.isBlank() || withTimeoutOrNull(5000) { ready.await() } != true) return
        val id = "r${count.incrementAndGet()}"
        val done = CompletableDeferred<Unit>()
        waiting[id] = done
        busy.incrementAndGet()
        try {
            withContext(Dispatchers.Main) {
                choose(voice)
                tts.setPitch(prefs.pitch)
                tts.setSpeechRate(prefs.rate)
                tts.setAudioAttributes(AudioAttributes.Builder()
                    .setUsage(if (alarm) AudioAttributes.USAGE_ALARM else AudioAttributes.USAGE_ASSISTANT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                if (tts.speak(text, TextToSpeech.QUEUE_FLUSH, Bundle(), id) != TextToSpeech.SUCCESS) done.complete(Unit)
            }
            withTimeoutOrNull(4000L + text.length * 250L) { done.await() }
        } finally {
            waiting.remove(id)
            quietSince = System.currentTimeMillis()
            busy.decrementAndGet()
        }
    }

    fun hush() { tts.stop() }

    private fun choose(name: String?) {
        val all = runCatching { tts.voices }.getOrNull().orEmpty()
        val v = all.firstOrNull { it.name == name } ?: suitable(all).firstOrNull()
        if (v != null) tts.voice = v else tts.language = Locale("hi", "IN")
    }

    suspend fun voices(): List<Voice> {
        if (withTimeoutOrNull(5000) { ready.await() } != true) return emptyList()
        return suitable(runCatching { tts.voices }.getOrNull().orEmpty())
    }

    /** Hindi first, voices that work without internet first, male first: the name is Ram. */
    private fun suitable(all: Collection<Voice>) = all
        .filter { (it.locale.language == "hi" || it.locale.language == "en" && it.locale.country == "IN") && TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features.orEmpty() }
        .sortedWith(compareBy({ it.locale.language != "hi" }, { it.isNetworkConnectionRequired }, { MALE.none { m -> m in it.name } }, { it.name }))

    companion object {
        /** Name fragments of Google's male Hindi and Indian-English voices. */
        val MALE = listOf("hi-in-x-hid", "hi-in-x-hie", "en-in-x-end", "en-in-x-ene", "#male")
    }
}
