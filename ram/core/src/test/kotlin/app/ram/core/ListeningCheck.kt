package app.ram.core

import java.io.File
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.vosk.LogLevel
import org.vosk.LibVosk
import org.vosk.Model

/**
 * Plays real recordings through the exact code the phone runs. Needs
 * `-Pram.models=<dir with hi/ and voice/resnet34.onnx> -Pram.recordings=<dir>`; skipped otherwise. In the recordings folder:
 * `call/` opens with "Ram" or "Hey Ram", `talk/` is other Hindi speech, `people/<who>/` is several short clips per person.
 */
class ListeningCheck {
    private val models = System.getProperty("ram.models")?.let(::File)
    private val recordings = System.getProperty("ram.recordings")?.let(::File)

    private fun pcm(f: File): ShortArray {
        val b = f.readBytes()
        val from = (12 until 200).first { b[it] == 'd'.code.toByte() && b[it + 1] == 'a'.code.toByte() && b[it + 2] == 't'.code.toByte() && b[it + 3] == 'a'.code.toByte() } + 8
        return ShortArray((b.size - from) / 2) { ((b[from + it * 2 + 1].toInt() shl 8) or (b[from + it * 2].toInt() and 255)).toShort() }
    }
    private fun wavs(dir: String) = File(recordings, dir).walk().filter { it.extension == "wav" }.sorted().toList()
    private fun <A, B> spread(items: List<A>, f: () -> ((A) -> B)): List<B> {
        val pool = Executors.newFixedThreadPool(4)
        try { return (0 until 4).map { k -> pool.submit(Callable { val g = f(); items.filterIndexed { i, _ -> i % 4 == k }.map(g) }) }.flatMap { it.get() } } finally { pool.shutdown() }
    }
    /** Feeds a clip as the microphone would, with quiet around it. */
    private fun calls(o: Offline, clip: ShortArray): Int {
        val rnd = java.util.Random(7)
        fun hush(n: Int) = ShortArray(n) { (rnd.nextGaussian() * 15).toInt().toShort() }
        val all = hush(16000) + clip + hush(16000)
        val cut = Cutter()
        return (0..all.size - Cutter.FRAME step Cutter.FRAME).mapNotNull { cut.push(all.copyOfRange(it, it + Cutter.FRAME)) }.count { u -> WakeWord.find(o.words(u), WakeWord.SURE)?.let { o.caller(u, it) } != null }
    }

    @Test fun wakesWhenCalledAndOnlyThen() {
        if (models == null || recordings == null) return
        LibVosk.setLogLevel(LogLevel.WARNINGS)
        val model = Model(File(models, "hi").path)
        voices().use { v ->
            val call = spread(wavs("call")) { Offline(model, v).let { o -> { f: File -> f.name to calls(o, pcm(f)) } } }
            val talk = spread(wavs("talk")) { Offline(model, v).let { o -> { f: File -> pcm(f).let { calls(o, it) to it.size / 16000.0 } } } }
            val heard = call.count { it.second > 0 }.toDouble() / call.size
            val hours = talk.sumOf { it.second } / 3600
            println("CALLS heard ${(heard * 100).toInt()}% of ${call.size}; missed ${call.filter { it.second == 0 }.map { it.first }}")
            println("TALK %.2f hours, %d false calls, before the voice lock".format(hours, talk.sumOf { it.first }))
            assertTrue(heard > 0.85)
            assertTrue(talk.sumOf { it.first } / hours < 10)
        }
    }

    /** One long evening: many sounds through the same objects, as on the phone. A first call that works proves nothing about the second. */
    @Test fun answersItsOwnerAgainAndAgain() {
        if (models == null) return
        LibVosk.setLogLevel(LogLevel.WARNINGS)
        val made = File("../app/src/androidTest/assets") // machine-made voices
        voices().use { v ->
            val o = Offline(Model(File(models, "hi").path), v)
            val lock = VoiceLock(VoiceLock.read(File(made, "owner.voice").readText()))
            val cut = Cutter()
            val who = listOf("stranger", "owner", "stranger", "owner", "owner")
            val stream = who.map { ShortArray(RATE) + pcm(File(made, "$it.wav")) }.reduce { a, b -> a + b } + ShortArray(RATE)
            val got = (0..stream.size - Cutter.FRAME step Cutter.FRAME).mapNotNull { cut.push(stream.copyOfRange(it, it + Cutter.FRAME)) }.map { u ->
                val hit = WakeWord.find(o.words(u), WakeWord.SURE)
                val score = hit?.let { o.caller(u, it) }?.let(lock::score)
                val rest = if (hit != null) o.sentence(u.part(hit.to)) else ""
                println("STREAM hit=$hit score=$score rest=$rest")
                if (score == null || score < lock.threshold) "stranger" else { assertTrue(Brain.understand(rest, java.time.LocalDateTime.now()).single() is Act.Ask, rest); "owner" }
            }
            assertEquals(who, got)
        }
    }

    /** Not a check but a tool, run by tools/teach.sh: learns the owner's voice from one recording of "Ram" said several times. */
    @Test fun learnsFromOneRecording() {
        val from = System.getProperty("ram.teach")?.let(::File) ?: return
        LibVosk.setLogLevel(LogLevel.WARNINGS)
        voices().use { v ->
            val o = Offline(Model(File(models!!, "hi").path), v)
            val all = pcm(from) + ShortArray(RATE)
            val cut = Cutter()
            val said = (0..all.size - Cutter.FRAME step Cutter.FRAME).mapNotNull { cut.push(all.copyOfRange(it, it + Cutter.FRAME)) }
            val prints = said.mapNotNull { u -> WakeWord.find(o.words(u), WakeWord.SURE)?.let { o.caller(u, it) } }
            println("TEACH ${said.size} utterances, ${prints.size} clear calls" + if (prints.size < 3) "" else ", steadiness %.2f".format(VoiceLock.steadiness(prints)))
            assertTrue(prints.size >= 5, "too few clear calls")
            // One voice throughout, as the phone demands too.
            assertTrue(VoiceLock.steadiness(prints) > 0.4f, "the calls do not sound like one person")
            File(System.getProperty("ram.voice")).apply { parentFile.mkdirs() }.writeText(VoiceLock.write(prints))
        }
    }

    @Test fun lockTellsPeopleApart() {
        if (models == null || recordings == null) return
        voices().use { m ->
            val people = spread(File(recordings, "people").listFiles()!!.sorted()) { { d: File -> d.listFiles()!!.sorted().mapNotNull { m.of(pcm(it)) } } }.filter { it.size >= 10 }
            val own = ArrayList<Float>(); val other = ArrayList<Float>()
            people.forEachIndexed { i, p ->
                val lock = VoiceLock(p.take(6))
                p.drop(6).mapTo(own, lock::score)
                people.forEachIndexed { j, q -> if (i != j) q.mapTo(other, lock::score) }
            }
            fun share(l: List<Float>, t: Float) = l.count { it >= t }.toDouble() / l.size
            for (strictness in listOf(0f, .25f, .5f, .75f, 1f)) VoiceLock(people[0], strictness).threshold.let { t ->
                println("LOCK ${people.size} people, strictness $strictness, threshold %.2f: owner let in %.1f%%, strangers let in %.1f%%".format(t, share(own, t) * 100, share(other, t) * 100))
            }
            val t = VoiceLock(people[0]).threshold
            assertTrue(share(own, t) > 0.93)
            assertTrue(share(other, t) < 0.04)
        }
    }

    private fun voices() = VoiceModel(File(models, "voice/resnet34.onnx").path, File("../app/src/main/assets/voice/ge2e.onnx").readBytes())
}
