package app.ram

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import app.ram.core.Brain
import app.ram.core.Category
import app.ram.core.VoiceLock
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** From the words heard to what is stored, armed and answered. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DoerTest {
    private val ctx = ApplicationProvider.getApplicationContext<Context>()
    private val book get() = ctx.ram.book
    private val clock get() = shadowOf(ctx.getSystemService(AlarmManager::class.java))
    private val now: LocalDateTime = LocalDate.now().plusDays(1).atTime(15, 0)
    private val today = now.toLocalDate()
    private fun say(s: String, at: LocalDateTime = now) = ctx.ram.doer.run(Brain.understand(s, at), at)

    @Before fun fresh() { ctx.ram.prefs.name = "" }

    /** ONNX Runtime ships a usage reporter that starts by itself. An update of the library must not bring it back. */
    @Test fun nothingInsideReportsToAnyone() {
        val p = ctx.packageManager.getPackageInfo(ctx.packageName, PackageManager.GET_PROVIDERS or PackageManager.GET_PERMISSIONS)
        assertEquals(emptyList(), p.providers.orEmpty().map { it.name }.filterNot { it.startsWith("androidx.") })
        assertFalse(android.Manifest.permission.ACCESS_NETWORK_STATE in p.requestedPermissions.orEmpty())
    }

    @Test fun builtInVoiceIsTakenOnceAndTeachingOnThePhoneWins() {
        fun voice(x: Float) = List(5) { FloatArray(512) { x } }
        ctx.ram.prefs.builtIn(VoiceLock.write(voice(1f)))
        assertEquals(1f, ctx.ram.prefs.prints[4][511])
        ctx.ram.prefs.prints = voice(2f)
        ctx.ram.prefs.builtIn(VoiceLock.write(voice(1f)))
        assertEquals(2f, ctx.ram.prefs.prints[0][0])
        ctx.ram.prefs.builtIn(VoiceLock.write(voice(3f)))
        assertEquals(3f, ctx.ram.prefs.prints[0][0])
    }

    @Test fun moneyIsWrittenAndAnswered() {
        assertEquals("पेट्रोल, 500 रुपये खर्च। चाय, 200 रुपये खर्च।", say("पेट्रोल में 500 और चाय में 200 खर्च हुए"))
        say("शर्मा जी से 5000 मिले")
        val rows = book.money(today, today)
        assertEquals(listOf(Category.INCOME, Category.FOOD, Category.FUEL), rows.map { it.category })
        assertEquals("आज 700 रुपये खर्च। सबसे ज़्यादा पेट्रोल में, 500 रुपये।", say("आज कितना खर्च हुआ"))
        assertEquals("अब तक आए 5 हज़ार रुपये, गए 700 रुपये। बचे 4 हज़ार 300 रुपये।", say("balance kitna hai"))
        assertEquals("इस महीने पेट्रोल में 500 रुपये खर्च।", say("is mahine petrol mein kitna kharch hua"))
    }

    @Test fun wrongEntryIsTakenBackWhole() {
        say("petrol 500 chai 50")
        assertEquals(2, book.money(today, today).size)
        say("galat hai")
        assertEquals(0, book.money(today, today).size)
        assertEquals("ऐसा कुछ नहीं मिला।", say("undo"))
    }

    @Test fun workGoesFromPendingToDone() {
        say("bijli bill bharna hai aur Sharma ji ko call karna hai")
        assertEquals("बढ़िया। bijli bill bharna, पूरा हुआ। 1 काम बाकी।", say("bijli bill ho gaya"))
        assertEquals(listOf("Sharma ji ko call karna"), book.pending().map { it.note })
        say("undo")
        assertEquals(2, book.pending().size)
        say("site visit complete")
        assertEquals(listOf("site visit"), book.finished(today, today).map { it.note })
    }

    @Test fun scheduleArmsTheClock() {
        assertEquals("शाम 5 बजे याद दिलाऊँगा: मीटिंग।", say("शाम 5 बजे मीटिंग है"))
        assertEquals(today.atTime(17, 0).millis(), clock.peekNextScheduledAlarm()!!.alarmClockInfo!!.triggerTime)
        assertEquals("आज 1 अलार्म। शाम 5 बजे मीटिंग।", say("aaj ka schedule kya hai"))
        say("5 baje wala alarm hatao")
        assertNull(clock.peekNextScheduledAlarm())
        assertTrue(book.alarms().isEmpty())
    }

    @Test fun repeatingAlarmMovesOn() {
        val a = Alarm(0, "walk", "walk", LocalDateTime.now().minusMinutes(1).withNano(0), app.ram.core.Repeat.DAILY, false, 0, true)
        val id = book.add(a)
        AlarmReceiver().onReceive(ctx, Intent().putExtra("id", id))
        val next = book.alarm(id)!!
        assertEquals(a.at.plusDays(1).withSecond(0).withNano(0), next.at.withSecond(0).withNano(0))
        assertTrue(next.on)
        assertEquals(next.at.millis(), clock.peekNextScheduledAlarm()!!.alarmClockInfo!!.triggerTime)
        assertEquals(RingService::class.java.name, shadowOf(ctx as android.app.Application).nextStartedService.component!!.className)
    }

    @Test fun singleAlarmRingsOnce() {
        val id = book.add(Alarm(0, "call", "call", LocalDateTime.now(), null, false, 0, true))
        AlarmReceiver().onReceive(ctx, Intent().putExtra("id", id))
        assertFalse(book.alarm(id)!!.on)
        shadowOf(ctx as android.app.Application).clearStartedServices()
        AlarmReceiver().onReceive(ctx, Intent().putExtra("id", id))
        assertNull(ctx.let { shadowOf(it as android.app.Application).nextStartedService })
    }

    @Test fun restartSetsEveryAlarmAgain() {
        val t = LocalDateTime.now().withNano(0)
        book.add(Alarm(0, "future", "future", t.plusHours(3), null, false, 0, true))
        val late = book.add(Alarm(0, "just missed", "just missed", t.minusMinutes(10), null, false, 0, true))
        val old = book.add(Alarm(0, "long gone", "long gone", t.minusHours(5), null, false, 0, true))
        Alarms.armAll(ctx)
        assertEquals(2, clock.scheduledAlarms.size)
        assertTrue(clock.peekNextScheduledAlarm()!!.alarmClockInfo!!.triggerTime <= t.plusMinutes(1).millis())
        assertTrue(book.alarm(late)!!.on)
        assertFalse(book.alarm(old)!!.on)
    }

    @Test fun voicePrintSurvivesStorage() {
        val p = List(3) { i -> FloatArray(512) { (it + i) / 512f } }
        ctx.ram.prefs.prints = p
        assertEquals(p.map { it.toList() }, ctx.ram.prefs.prints.map { it.toList() })
    }
}
