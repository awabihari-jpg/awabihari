package app.ram

import android.app.NotificationManager
import android.content.Intent
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import app.ram.core.Cutter
import app.ram.core.Offline
import app.ram.core.WakeWord
import java.time.LocalDateTime
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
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

    @Test fun hearsItsNameOffline() = runBlocking {
        val (model, voices) = Models.get(ctx)
        val b = inst.context.assets.open("hey_ram.wav").use { it.readBytes() }
        val pcm = ShortArray((b.size - 44) / 2) { ((b[45 + it * 2].toInt() shl 8) or (b[44 + it * 2].toInt() and 255)).toShort() } + ShortArray(16000)
        Offline(model, voices).use { o ->
            val cut = Cutter()
            val u = (0..pcm.size - Cutter.FRAME step Cutter.FRAME).firstNotNullOf { cut.push(pcm.copyOfRange(it, it + Cutter.FRAME)) }
            val hit = WakeWord.find(o.words(u), WakeWord.SURE)
            assertNotNull(hit)
            assertEquals(512, o.caller(u, hit!!)!!.size)
        }
    }

    @Test fun keepsListeningAfterTheAppIsLeft() {
        ActivityScenario.launch(MainActivity::class.java).use { a ->
            a.onActivity { ctx.ram.prefs.on = true; RamService.start(it) }
            until(240, "service awake, mood ${Status.mood.value}") { Status.mood.value == Mood.WAITING || Status.mood.value == Mood.DEAF }
        }
        Thread.sleep(3000)
        assertTrue(ctx.getSystemService(NotificationManager::class.java).activeNotifications.any { it.notification.channelId == RamApp.LISTEN })
        ctx.ram.prefs.on = false
        RamService.stop(ctx)
    }

    @Test fun alarmRingsAndStops() {
        val a = Alarm(0, "test", "test", LocalDateTime.now().plusSeconds(8), null, false, 0, true)
        Alarms.arm(ctx, a.copy(id = ctx.ram.book.add(a)))
        until(90, "alarm did not ring") { RingService.ringing.value?.note == "test" }
        ctx.startService(Intent(ctx, RingService::class.java).setAction(RingService.STOP))
        until(20, "alarm did not stop") { RingService.ringing.value == null }
    }
}
