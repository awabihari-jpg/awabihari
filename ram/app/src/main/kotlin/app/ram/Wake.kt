package app.ram

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import app.ram.core.Cutter
import app.ram.core.RATE
import app.ram.core.Utterance
import app.ram.core.VoiceModel
import java.io.File
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.vosk.Model

/** The offline speech models that ship inside the app. Nothing heard while waiting leaves the phone. */
object Models {
    private val once = Mutex()
    private var loaded: Pair<Model, VoiceModel>? = null

    suspend fun get(ctx: Context): Pair<Model, VoiceModel> = once.withLock {
        loaded ?: withContext(Dispatchers.IO) {
            val dir = File(ctx.noBackupFilesDir, "models")
            val stamp = File(dir, "version")
            val version = ctx.assets.open("models/version").use { it.readBytes().decodeToString() }
            if (!stamp.exists() || stamp.readText() != version) {
                dir.deleteRecursively()
                copy(ctx, "models", dir)
                stamp.writeText(version)
            }
            Model(File(dir, "hi").path) to VoiceModel(File(dir, "voice/resnet34.onnx").path, ctx.assets.open("voice/ge2e.onnx").use { it.readBytes() })
        }.also { loaded = it }
    }

    private fun copy(ctx: Context, from: String, to: File) {
        val inside = ctx.assets.list(from).orEmpty()
        if (inside.isEmpty()) { if (!from.endsWith("/version")) ctx.assets.open(from).use { i -> to.outputStream().use { i.copyTo(it) } }; return }
        to.mkdirs()
        inside.forEach { copy(ctx, "$from/$it", File(to, it)) }
    }
}

/** The microphone, cut into utterances. Opens on [use] and always closes. */
class Mic(private val muted: () -> Boolean) {
    private val cutter = Cutter()
    private val frame = ShortArray(Cutter.FRAME)

    /** Calls [each] with every utterance, and [now] many times a second, until one returns a value. */
    @SuppressLint("MissingPermission")
    suspend fun <T> until(level: (Float) -> Unit, now: () -> T? = { null }, each: suspend (Utterance) -> T?): T = withContext(Dispatchers.Default) {
        val size = maxOf(AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT), RATE * 2)
        val rec = AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, size)
        if (rec.state != AudioRecord.STATE_INITIALIZED) { rec.release(); throw MicBusy() }
        try {
            rec.startRecording()
            if (rec.recordingState != AudioRecord.RECORDSTATE_RECORDING) throw MicBusy()
            var zeros = 0
            var silenced = false
            var dead = 0
            while (true) {
                coroutineContext.ensureActive()
                now()?.let { return@withContext it }
                val got = tape?.invoke(frame) ?: rec.read(frame, 0, frame.size)
                if (got <= 0) throw MicBusy()
                // During a call, or when Android has taken the microphone away, reads succeed but hold only zeros.
                // So do some phones in a silent room. Asking Android which it is costs battery: only for zeros, once a second.
                zeros = if ((0 until got).all { frame[it].toInt() == 0 }) zeros + 1 else 0
                if (zeros == 0) silenced = false
                else if (zeros % (1000 / Cutter.FRAME_MS) == 1) silenced = Build.VERSION.SDK_INT < 29 || rec.activeRecordingConfiguration?.isClientSilenced == true
                dead = if (silenced) dead + 1 else 0
                if (dead * Cutter.FRAME_MS > 5_000) throw MicBusy()
                if (silenced || muted()) { cutter.reset(); continue }
                val u = cutter.push(frame, got)
                level(cutter.gate.level.toFloat())
                if (u != null) { level(0f); each(u)?.let { return@withContext it } }
            }
            @Suppress("UNREACHABLE_CODE") error("unreachable")
        } finally {
            runCatching { rec.stop() }
            rec.release()
        }
    }

    companion object {
        /** Device tests put a recording here to speak to Ram. */
        @Volatile internal var tape: ((ShortArray) -> Int)? = null
    }
}

class MicBusy : Exception()

/** What the screen shows about Ram right now. */
enum class Mood { ASLEEP, WAKING, WAITING, LISTENING, THINKING, TALKING, DEAF }

object Status {
    val mood = MutableStateFlow(Mood.ASLEEP)
    val level = MutableStateFlow(0f)
    val youSaid = MutableStateFlow("")
    val ramSaid = MutableStateFlow("")
    /** How the last caller's voice compared, for setting the strictness. */
    @Volatile var lastCall: String? = null
}
