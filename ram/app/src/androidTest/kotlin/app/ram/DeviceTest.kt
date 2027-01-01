package app.ram

import android.app.NotificationManager
import android.content.Intent
import android.media.AudioManager
import android.os.ParcelFileDescriptor
import android.os.PowerManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import app.ram.core.Category
import app.ram.core.RATE
import app.ram.core.VoiceLock
import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** What only a real Android can answer: do the native libraries load, may the services start, does an alarm fire. */
@RunWith(AndroidJUnit4::class)
class DeviceTest {
    @get:Rule val allow: GrantPermissionRule = GrantPermissionRule.grant(android.Manifest.permission.RECORD_AUDIO, android.Manifest.permission.POST_NOTIFICATIONS)
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val ctx = inst.targetContext

    private fun until(seconds: Int, what: String, ok: () -> Boolean) {
        repeat(seconds * 4) { if (ok()) return; Thread.sleep(250) }
        throw AssertionError("waited $seconds s: $what")
    }

    private fun pcm(name: String) = inst.context.assets.open(name).use { it.readBytes() }.let { b ->
        ShortArray((b.size - 44) / 2) { ((b[45 + it * 2].toInt() shl 8) or (b[44 + it * 2].toInt() and 255)).toShort() }
    }

    /** The whole way: taught voice, name, lock, sentence, ledger, answer. Another voice in between gets nothing. */
    @Test fun answersItsOwnerAndNobodyElse() {
        val voice = inst.context.assets.open("owner.voice").use { it.readBytes().decodeToString() }
        ctx.ram.prefs.prints = VoiceLock.read(voice)
        val spent = ctx.ram.book.add(Money(0, 50_000, true, "petrol", "petrol", null, Category.FUEL, LocalDate.now()))
        val quiet = ShortArray(RATE)
        var at = 0
        var speech = quiet
        fun say(name: String) { at = 0; speech = quiet + pcm(name) + quiet }
        Mic.tape = { f -> Thread.sleep(20); val n = f.size; if (at + n <= speech.size) { speech.copyInto(f, 0, at, at + n); at += n } else f.fill(1); n }
        try {
            ctx.ram.prefs.on = true
            ctx.startActivity(Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            until(300, "service did not wake") { Status.mood.value == Mood.WAITING }
            Status.lastCall = null
            say("stranger.wav")
            until(600, "stranger was not judged") { Status.lastCall != null }
            assertEquals("", Status.ramSaid.value)
            repeat(2) {
                Status.ramSaid.value = ""
                say("owner.wav")
                until(600, "owner got no answer, ${Status.lastCall}") { "500" in Status.ramSaid.value }
                until(60, "not waiting again") { Status.mood.value == Mood.WAITING }
            }
        } finally {
            Mic.tape = null
            ctx.ram.book.remove(Book.Table.MONEY, spent)
            ctx.ram.prefs.on = false
            RamService.stop(ctx)
        }
    }

    private fun shell(cmd: String) = ParcelFileDescriptor.AutoCloseInputStream(inst.uiAutomation.executeShellCommand(cmd)).use { it.readBytes().decodeToString() }

    @Test fun keepsListeningWithTheScreenOff() {
        ctx.ram.prefs.on = true
        ctx.startActivity(Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) // starts the service by itself
        until(300, "service did not wake") { Status.mood.value == Mood.WAITING }
        shell("input keyevent HOME")
        shell("input keyevent SLEEP")
        until(30, "screen stayed on") { !ctx.getSystemService(PowerManager::class.java).isInteractive }
        Thread.sleep(10_000)
        assertEquals(Mood.WAITING, Status.mood.value)
        val mine = ctx.getSystemService(AudioManager::class.java).activeRecordingConfigurations
        assertTrue("$mine", mine.isNotEmpty() && mine.none { it.isClientSilenced })
        assertTrue(ctx.getSystemService(NotificationManager::class.java).activeNotifications.any { it.notification.channelId == RamApp.LISTEN })
        shell("input keyevent WAKEUP")
        ctx.ram.prefs.on = false
        RamService.stop(ctx)
        until(20, "service did not stop") { Status.mood.value == Mood.ASLEEP }
        Thread.sleep(3000)
        assertEquals(Mood.ASLEEP, Status.mood.value)
    }

    @Test fun alarmRingsAndStops() {
        val a = Alarm(0, "test", "test", LocalDateTime.now().plusSeconds(8), null, false, 0, true)
        Alarms.arm(ctx, a.copy(id = ctx.ram.book.add(a)))
        until(90, "alarm did not ring") { RingService.ringing.value?.note == "test" }
        ctx.startService(Intent(ctx, RingService::class.java).setAction(RingService.STOP))
        until(20, "alarm did not stop") { RingService.ringing.value == null }
    }
}
