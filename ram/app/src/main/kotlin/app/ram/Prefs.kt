package app.ram

import android.content.Context
import android.util.Base64
import app.ram.core.VoiceLock
import java.nio.ByteBuffer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

class Prefs(ctx: Context) {
    private val p = ctx.getSharedPreferences("ram", Context.MODE_PRIVATE)
    /** Kept apart from the rest so a backup never carries the voice print. */
    private val secret = ctx.getSharedPreferences("voiceprint", Context.MODE_PRIVATE)
    val changes = MutableStateFlow(0)

    private fun put(f: android.content.SharedPreferences.Editor.() -> Unit) { p.edit().apply(f).apply(); changes.update { it + 1 } }

    /** What Ram calls the owner. */
    var name: String get() = p.getString("name", "")!!; set(v) = put { putString("name", v.trim()) }
    var on: Boolean get() = p.getBoolean("on", false); set(v) = put { putBoolean("on", v) }
    var voice: String? get() = p.getString("voice", null); set(v) = put { putString("voice", v) }
    var pitch: Float get() = p.getFloat("pitch", 1f); set(v) = put { putFloat("pitch", v) }
    var rate: Float get() = p.getFloat("rate", 1f); set(v) = put { putFloat("rate", v) }
    var language: String get() = p.getString("language", "hi-IN")!!; set(v) = put { putString("language", v) }
    var strictness: Float get() = p.getFloat("strictness", 0.5f); set(v) = put { putFloat("strictness", v) }

    var prints: List<FloatArray>
        get() = secret.getString("prints", "")!!.split(' ').filter { it.isNotEmpty() }.map { s ->
            val b = ByteBuffer.wrap(Base64.decode(s, Base64.NO_WRAP)).asFloatBuffer()
            FloatArray(b.remaining()).also(b::get)
        }
        set(v) {
            secret.edit().putString("prints", v.joinToString(" ") { f ->
                Base64.encodeToString(ByteBuffer.allocate(f.size * 4).also { it.asFloatBuffer().put(f) }.array(), Base64.NO_WRAP)
            }).apply()
            changes.update { it + 1 }
        }

    fun lock(): VoiceLock? = prints.takeIf { it.size >= 3 }?.let { VoiceLock(it, strictness) }
}
