package app.ram.core

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import org.json.JSONArray
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer

/** Turns sound into the two kinds of picture the voice models were trained on. */
object Features {
    class Grid(val frames: Int, val bands: Int, val data: FloatArray) { operator fun get(f: Int, b: Int) = data[f * bands + b] }

    private const val WIN = 400
    private const val HOP = 160

    /** Power spectrum of [n] samples at bins 0..n/2, by plain DFT over a table; fast enough for a second of sound. */
    private class Spectrum(private val n: Int) {
        private val c = DoubleArray(n) { cos(2 * PI * it / n) }
        private val s = DoubleArray(n) { sin(2 * PI * it / n) }
        fun power(x: DoubleArray, out: DoubleArray) {
            for (k in 0..n / 2) {
                var re = 0.0; var im = 0.0; var i = 0
                for (v in x) { re += v * c[i]; im -= v * s[i]; i += k; if (i >= n) i -= n }
                out[k] = re * re + im * im
            }
        }
    }

    private val s512 = Spectrum(512)
    private val s400 = Spectrum(400)
    private val hamming = DoubleArray(WIN) { 0.54 - 0.46 * cos(2 * PI * it / (WIN - 1)) }
    private val hann = DoubleArray(WIN) { 0.5 - 0.5 * cos(2 * PI * it / WIN) }

    private val kaldi: Array<DoubleArray> = run {
        fun m(f: Double) = 1127 * ln(1 + f / 700)
        val lo = m(20.0); val d = (m(8000.0) - lo) / 81
        Array(80) { i ->
            val l = lo + i * d; val c = l + d; val r = c + d
            DoubleArray(257) { k -> if (k == 256) 0.0 else m(k * 16000.0 / 512).let { max(0.0, min((it - l) / (c - l), (r - it) / (r - c))) } }
        }
    }
    private val slaney: Array<DoubleArray> = run {
        val step = ln(6.4) / 27
        fun mel(f: Double) = if (f < 1000) f * 3 / 200 else 15 + ln(f / 1000) / step
        fun hz(m: Double) = if (m < 15) m * 200 / 3 else 1000 * exp(step * (m - 15))
        val e = DoubleArray(42) { hz(mel(8000.0) * it / 41) }
        Array(40) { i -> DoubleArray(201) { k -> (k * 40.0).let { f -> max(0.0, min((f - e[i]) / (e[i + 1] - e[i]), (e[i + 2] - f) / (e[i + 2] - e[i + 1]))) * 2 / (e[i + 2] - e[i]) } } }
    }

    /** 80 log bands with the average removed, as Kaldi computes them. */
    fun fbank(pcm: ShortArray): Grid {
        val frames = max(0, 1 + (pcm.size - WIN) / HOP)
        val out = FloatArray(frames * 80)
        val x = DoubleArray(WIN); val p = DoubleArray(257)
        for (f in 0 until frames) {
            var avg = 0.0
            for (i in 0 until WIN) avg += pcm[f * HOP + i]
            avg /= WIN
            for (i in WIN - 1 downTo 0) { val v = pcm[f * HOP + i] - avg; val prev = if (i == 0) v else pcm[f * HOP + i - 1] - avg; x[i] = (v - 0.97 * prev) * hamming[i] }
            s512.power(x, p)
            for (b in 0 until 80) { var e = 0.0; val w = kaldi[b]; for (k in 0..256) e += w[k] * p[k]; out[f * 80 + b] = ln(max(e, 1.1920929e-07)).toFloat() }
        }
        for (b in 0 until 80) { var a = 0.0; for (f in 0 until frames) a += out[f * 80 + b]; a /= max(1, frames); for (f in 0 until frames) out[f * 80 + b] -= a.toFloat() }
        return Grid(frames, 80, out)
    }

    /** 40 linear bands, as librosa computes them. */
    fun mel(x: FloatArray): Grid {
        val frames = 1 + x.size / HOP
        val out = FloatArray(frames * 40)
        val w = DoubleArray(WIN); val p = DoubleArray(201)
        for (f in 0 until frames) {
            for (i in 0 until WIN) w[i] = (x.getOrNull(f * HOP + i - WIN / 2)?.toDouble() ?: 0.0) * hann[i]
            s400.power(w, p)
            for (b in 0 until 40) { var e = 0.0; val m = slaney[b]; for (k in 0..200) e += m[k] * p[k]; out[f * 40 + b] = e.toFloat() }
        }
        return Grid(frames, 40, out)
    }

    /** Only the spoken part, with a little room on both sides. */
    fun trim(pcm: ShortArray): ShortArray {
        val n = pcm.size / HOP
        val loud = DoubleArray(n) { f -> var s = 0.0; for (i in 0 until HOP) { val v = pcm[f * HOP + i] / 32768.0; s += v * v }; sqrt(s / HOP) }
        if (n == 0) return pcm
        val need = max(loud.sorted()[n / 10] * 3, loud.max() * 0.06)
        val a = loud.indexOfFirst { it > need }; val b = loud.indexOfLast { it > need }
        val from = if (a < 0) 0 else max(0, a * HOP - 800); val to = if (a < 0) pcm.size else min(pcm.size, (b + 1) * HOP + 800)
        return pcm.copyOfRange(from, to)
    }

    /** Brings quiet and loud callers to the same level. */
    fun level(pcm: ShortArray): FloatArray {
        val x = FloatArray(pcm.size) { pcm[it] / 32768f }
        val power = x.sumOf { (it * it).toDouble() } / max(1, x.size) + 1e-12
        val g = 10.0.pow((-30 - 10 * log10(power)) / 20).toFloat()
        return FloatArray(x.size) { x[it] * g }
    }
}

/** Runs the two voice models. */
class VoiceModel(resnet: String, ge2e: ByteArray) : AutoCloseable {
    private val env = OrtEnvironment.getEnvironment().apply { setTelemetry(false) }
    private val one: OrtSession = env.createSession(resnet, OrtSession.SessionOptions().apply { setIntraOpNumThreads(2) })
    private val two: OrtSession = env.createSession(ge2e, OrtSession.SessionOptions().apply { setIntraOpNumThreads(2) })

    /** The voice in [pcm], or null when there is too little speech to judge. */
    fun of(pcm: ShortArray): FloatArray? {
        val speech = Features.trim(pcm)
        if (speech.size < RATE * 3 / 10) return null
        // Silence carries the room, not the person, and makes strangers in the same room look alike.
        val a = Features.fbank(speech)
        val m = Features.mel(Features.level(speech))
        // The second model wants 1.6 seconds; a short call is repeated to fill it.
        val filled = FloatArray(160 * 40) { m.data[(it / 40 % m.frames) * 40 + it % 40] }
        return VoiceLock.unit(run(one, "feats", a.data, longArrayOf(1, a.frames.toLong(), 80))) + run(two, "mel", filled, longArrayOf(1, 160, 40))
    }

    private fun run(s: OrtSession, name: String, x: FloatArray, shape: LongArray): FloatArray =
        OnnxTensor.createTensor(env, FloatBuffer.wrap(x), shape).use { t -> s.run(mapOf(name to t)).use { r -> @Suppress("UNCHECKED_CAST") (r[0].value as Array<FloatArray>)[0] } }

    override fun close() { one.close(); two.close() }
}

/** Everything Ram can do with sound and no internet. */
class Offline(private val model: Model, private val voices: VoiceModel) {
    private val names = JSONArray(WakeWord.GRAMMAR + "[unk]").toString()

    fun words(u: Utterance): List<WakeWord.Word> {
        // A fresh recogniser each time: after reset() Vosk keeps counting time from the very first sound it ever heard.
        val spotter = Recognizer(model, RATE.toFloat(), names)
        val heard = try { spotter.setWords(true); spotter.acceptWaveForm(u.all, u.n); spotter.finalResult } finally { spotter.close() }
        val r = JSONObject(heard).optJSONArray("result") ?: return emptyList()
        return List(r.length()) { i ->
            r.getJSONObject(i).let { WakeWord.Word(it.getString("word"), it.getDouble("start").toFloat(), it.getDouble("end").toFloat(), it.getDouble("conf").toFloat()) }
        }
    }

    /** The caller's voice. Uses everything from the name onwards: more speech, surer answer. */
    fun caller(u: Utterance, hit: WakeWord.Hit): FloatArray? = voices.of(u.part(max(0f, hit.from - 0.2f)))

    fun sentence(pcm: ShortArray): String {
        val r = Recognizer(model, RATE.toFloat())
        try { r.acceptWaveForm(pcm, pcm.size); return JSONObject(r.finalResult).optString("text").trim() } finally { r.close() }
    }
}
