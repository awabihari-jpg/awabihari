package app.ram.core

import java.nio.ByteBuffer
import java.util.Base64
import kotlin.math.sqrt

/**
 * Tells speech-like loudness from room noise, so the recogniser only runs while someone is talking.
 * That is what keeps listening with the screen off affordable.
 */
class Gate(private val frameMs: Int = 50, private val hangMs: Int = 450, private val maxMs: Int = 8000) {
    enum class Step { QUIET, OPENED, SPEAKING, CLOSED }

    private var floor = 200.0
    private var quietFor = 0
    private var openFor = 0
    var open = false; private set
    var level = 0.0; private set

    fun push(frame: ShortArray, n: Int = frame.size): Step {
        var sum = 0.0
        for (i in 0 until n) sum += frame[i].toDouble() * frame[i]
        val rms = if (n == 0) 0.0 else sqrt(sum / n)
        level = (rms / (floor * 12)).coerceIn(0.0, 1.0)
        // Falls fast to a quieter room, climbs slowly (also during speech) so steady noise stops counting as speech.
        floor = if (rms < floor) floor * 0.9 + rms * 0.1 else floor + (rms - floor) * if (open) 0.002 else 0.01
        floor = floor.coerceIn(30.0, 4000.0)
        val loud = rms > maxOf(floor * if (open) 1.8 else 2.5, 120.0)
        if (!open) {
            if (!loud) return Step.QUIET
            open = true; quietFor = 0; openFor = frameMs
            return Step.OPENED
        }
        openFor += frameMs
        quietFor = if (loud) 0 else quietFor + frameMs
        if (quietFor >= hangMs || openFor >= maxMs) { open = false; return Step.CLOSED }
        return Step.SPEAKING
    }

    fun reset() { open = false; quietFor = 0; openFor = 0 }
}

/** A stretch of sound between two silences. */
class Utterance(private val pcm: ShortArray, val n: Int) {
    val seconds get() = n.toFloat() / RATE
    val all get() = pcm.copyOf(n)
    fun part(from: Float, to: Float = seconds): ShortArray = pcm.copyOfRange((from * RATE).toInt().coerceIn(0, n), (to * RATE).toInt().coerceIn(0, n))
}

const val RATE = 16000

/** Cuts the microphone's endless stream into utterances. */
class Cutter {
    val gate = Gate(FRAME_MS)
    private val before = ArrayDeque<ShortArray>()
    private val buf = ShortArray(RATE * 10)
    private var n = 0

    fun push(frame: ShortArray, got: Int = frame.size): Utterance? {
        when (gate.push(frame, got)) {
            Gate.Step.QUIET -> { before.addLast(frame.copyOf(got)); while (before.size > PRE) before.removeFirst() }
            Gate.Step.OPENED -> { n = 0; before.forEach(::add); before.clear(); add(frame.copyOf(got)) }
            Gate.Step.SPEAKING -> add(frame.copyOf(got))
            Gate.Step.CLOSED -> return Utterance(buf.copyOf(n), n)
        }
        return null
    }

    private fun add(f: ShortArray) { if (n + f.size <= buf.size) { f.copyInto(buf, n); n += f.size } }
    fun reset() { gate.reset(); before.clear(); n = 0 }

    companion object { const val FRAME_MS = 50; const val FRAME = RATE * FRAME_MS / 1000; private const val PRE = 8 }
}

/**
 * Knows the owner's voice. A voice is two vectors from two different models, end to end; together they
 * make far fewer mistakes on a one-second call than either alone.
 *
 * Measured by ListeningCheck on 58 people, six recordings each to learn from, about a second of speech per call:
 * the middle setting (0.43) lets in 1.8% of strangers' calls and refuses 2.9% of the owner's;
 * the loosest (0.33) is 7.4% and 1.4%, the strictest (0.53) 0.3% and 11%. Those were clean recordings; a noisy room will be worse.
 */
class VoiceLock(samples: List<FloatArray>, strictness: Float = 0.5f) {
    private val first = mean(samples.map { it.copyOfRange(0, HALF) })
    private val second = mean(samples.map { it.copyOfRange(HALF, 2 * HALF) })
    val threshold = 0.33f + 0.2f * strictness
    fun score(v: FloatArray) = dot(first, v, 0) + 0.5f * dot(second, v, HALF)
    fun isOwner(v: FloatArray) = score(v) >= threshold

    companion object {
        const val HALF = 256
        private fun dot(a: FloatArray, v: FloatArray, from: Int): Float { var s = 0f; for (i in a.indices) s += a[i] * v[from + i]; return s }
        fun unit(v: FloatArray): FloatArray { val n = sqrt(v.sumOf { (it * it).toDouble() }).toFloat(); return if (n == 0f) v else FloatArray(v.size) { v[it] / n } }
        fun write(samples: List<FloatArray>) = samples.joinToString(" ") { f ->
            Base64.getEncoder().encodeToString(ByteBuffer.allocate(f.size * 4).also { it.asFloatBuffer().put(f) }.array())
        }
        fun read(s: String): List<FloatArray> = s.split(' ').filter { it.isNotBlank() }.map { t ->
            ByteBuffer.wrap(Base64.getDecoder().decode(t.trim())).asFloatBuffer().let { b -> FloatArray(b.remaining()).also(b::get) }
        }
        /** Weakest match among the owner's own recordings, each against the rest. Low means they were noisy. */
        fun steadiness(samples: List<FloatArray>): Float = samples.indices.minOf { i -> VoiceLock(samples.filterIndexed { j, _ -> j != i }).score(samples[i]) }
        private fun mean(vs: List<FloatArray>) = unit(FloatArray(HALF) { i -> vs.sumOf { it[i].toDouble() }.toFloat() })
    }
}

/** Finds the wake word in what the recogniser heard. */
object WakeWord {
    /** How sure the recogniser must be. */
    const val SURE = 0.7f

    data class Word(val text: String, val start: Float, val end: Float, val conf: Float)
    data class Hit(val from: Float, val to: Float, val conf: Float)

    /**
     * Words the recogniser may choose between while waiting. The look-alikes are there on purpose:
     * without them "kaam", "naam" or "Rampur" would be forced into "Ram". Words that stole real calls
     * in testing ("jaam", "daam", "haan") are left out.
     */
    val GRAMMAR = listOf(
        "राम", "हे राम", "बंद करो", "आराम", "काम", "नाम", "शाम", "राज", "रात", "राय", "रहे", "रोम", "हराम",
        "रामपुर", "रामायण", "रामू", "रमेश", "रामनगर", "रामलीला", "रामदेव", "सामान", "राशन", "राहुल", "ग्राम", "प्रोग्राम", "राजा",
        "क्या", "है", "का", "और", "मैं", "में", "वो", "ये", "नहीं", "अच्छा", "करो", "बंद", "हे", "हो",
    )

    /** The name must open what was said, or follow a pause. "…राम…" in the middle of talk is not a call. */
    fun find(words: List<Word>, minConf: Float): Hit? {
        for ((i, w) in words.withIndex()) {
            if (w.text != "राम" || w.conf < minConf) continue
            val hey = words.getOrNull(i - 1)?.takeIf { it.text == "हे" && w.start - it.end < 0.35f }
            val first = if (hey != null) i - 1 else i
            val before = words.getOrNull(first - 1)
            val from = (hey ?: w).start
            if (before == null || from - before.end >= 0.3f) return Hit(from, w.end, w.conf)
        }
        return null
    }
}
