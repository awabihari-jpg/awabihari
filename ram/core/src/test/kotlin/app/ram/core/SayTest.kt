package app.ram.core

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SayTest {
    private val now = LocalDateTime.of(2027, 1, 1, 15, 0)

    private fun reply(said: String): String = when (val a = Brain.understand(said, now).single()) {
        is Act.Money -> Say.saved(a, now.toLocalDate())
        is Act.Todo -> Say.saved(a, now.toLocalDate())
        is Act.Alarm -> Say.saved(a, now)
        else -> error("$a")
    }

    @Test fun confirmations() {
        assertEquals("पेट्रोल, 500 रुपये खर्च।", reply("पेट्रोल में 500 रुपये खर्च हुए"))
        assertEquals("रमेश को 2 हज़ार रुपये दिए।", reply("रमेश को 2000 रुपये दिए"))
        assertEquals("शर्मा जी से 5 हज़ार रुपये आए।", reply("शर्मा जी से 5000 मिले"))
        assertEquals("कल सुबह 7 बजे जगाऊँगा।", reply("कल सुबह 7 बजे उठा देना"))
        assertEquals("शाम साढ़े 5 बजे याद दिलाऊँगा: मीटिंग।", reply("शाम साढ़े पांच बजे मीटिंग है"))
        assertEquals("रोज़ सुबह 6 बजे याद दिलाऊँगा: walk।", reply("roz subah 6 baje walk"))
        assertEquals("10 मिनट में याद दिलाऊँगा: गैस बंद करना।", reply("10 मिनट बाद याद दिलाना गैस बंद करना है"))
    }

    @Test fun screenTextIsHinglish() {
        assertEquals("petrol, 500 rupaye kharch.", Hindi.latin(reply("पेट्रोल में 500 रुपये खर्च हुए")))
        assertEquals("kal subah 7 baje jagaunga.", Hindi.latin(reply("कल सुबह 7 बजे उठा देना")))
    }

    @Test fun moneyWords() {
        assertEquals("24 लाख 99 हज़ार 999 रुपये", Say.rupees(249999900))
        assertEquals("12 रुपये 50 पैसे", Say.rupees(1250))
        assertEquals("₹24,99,999", Show.rupees(249999900))
        assertEquals("₹1,00,000", Show.rupees(10000000))
        assertEquals("−₹500", Show.rupees(-50000))
    }

    @Test fun alarmSpeech() {
        assertEquals("सुबह 7 बज गए। उठ जाइए।", Say.ring("", true, 0, "", LocalTime.of(7, 0)))
        assertEquals("15 मिनट में: मीटिंग।", Say.ring("मीटिंग", false, 15, "", LocalTime.of(16, 45)))
        assertEquals("दोपहर 3 बजे हैं।", Say.time(now))
        assertEquals("दोपहर 3 बजकर 7 मिनट हुए हैं।", Say.time(now.withMinute(7)))
    }

    @Test fun wakeWordOnlyWhenCalled() {
        fun w(t: String, a: Double, b: Double, c: Double = 1.0) = WakeWord.Word(t, a.toFloat(), b.toFloat(), c.toFloat())
        assertNotNull(WakeWord.find(listOf(w("राम", 0.3, 0.7)), 0.7f))
        assertEquals(0.1f, WakeWord.find(listOf(w("हे", 0.1, 0.3), w("राम", 0.35, 0.7)), 0.7f)!!.from)
        assertNull(WakeWord.find(listOf(w("क्या", 0.0, 0.3), w("राम", 0.35, 0.7)), 0.7f))
        assertNotNull(WakeWord.find(listOf(w("क्या", 0.0, 0.3), w("राम", 0.9, 1.3)), 0.7f))
        assertNull(WakeWord.find(listOf(w("राम", 0.3, 0.7, 0.4)), 0.7f))
    }

    @Test fun gateOpensForSpeechOnly() {
        val g = Gate()
        val rnd = java.util.Random(1)
        fun frame(amp: Int) = ShortArray(800) { (rnd.nextGaussian() * amp).toInt().toShort() }
        repeat(100) { assertEquals(Gate.Step.QUIET, g.push(frame(60))) }
        assertEquals(Gate.Step.OPENED, g.push(frame(1500)))
        repeat(8) { g.push(frame(1500)) }
        assertTrue(g.open)
        repeat(9) { g.push(frame(60)) }
        assertFalse(g.open)
        // A fan that starts up is speech-loud at first, then becomes the new quiet.
        repeat(1200) { g.push(frame(400)) }
        repeat(50) { assertEquals(Gate.Step.QUIET, g.push(frame(400))) }
    }

    @Test fun lockKnowsTheOwner() {
        val rnd = java.util.Random(2)
        fun near(c: FloatArray, spread: Double) = FloatArray(c.size) { (c[it] + rnd.nextGaussian() * spread).toFloat() }
        fun voice(c: FloatArray) = near(c, 0.5).let { VoiceLock.unit(it.copyOfRange(0, 256)) + VoiceLock.unit(it.copyOfRange(256, 512)) }
        val me = FloatArray(512) { rnd.nextGaussian().toFloat() }
        val other = FloatArray(512) { rnd.nextGaussian().toFloat() }
        val samples = List(6) { voice(me) }
        val lock = VoiceLock(samples)
        assertTrue(lock.isOwner(voice(me)))
        assertFalse(lock.isOwner(voice(other)))
        assertTrue(VoiceLock.steadiness(samples) > 0.8f)
    }
}
