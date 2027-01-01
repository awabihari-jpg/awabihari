package app.ram

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.ram.core.Category
import app.ram.core.Repeat
import app.ram.ui.Home
import app.ram.ui.HomeActions
import app.ram.ui.HomeState
import app.ram.ui.RamTheme
import app.ram.ui.Setup
import app.ram.ui.SetupActions
import app.ram.ui.SetupState
import app.ram.ui.Tab
import app.ram.ui.VoiceChoice
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.test.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Draws each screen to build/screens so it can be looked at. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w393dp-h851dp-420dpi", application = android.app.Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreensTest {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()

    private val now = LocalDateTime.of(2027, 1, 1, 15, 0)
    private val d: LocalDate = now.toLocalDate()
    private var id = 0L
    private fun m(r: Long, out: Boolean, note: String, c: Category, day: LocalDate = d, who: String? = null) = Money(++id, r * 100, out, note, note, who, c, day)
    private fun a(note: String, at: LocalDateTime, r: Repeat? = null, wake: Boolean = false, on: Boolean = true) = Alarm(++id, note, note, at, r, wake, 0, on)

    private val full = HomeState(
        now, Mood.WAITING, mutableFloatStateOf(0.6f), "500 petrol mein aur 200 chai mein kharch", "petrol, 500 rupaye kharch. chai, 200 rupaye kharch.", locked = true,
        money = listOf(m(200, true, "chai", Category.FOOD), m(500, true, "petrol", Category.FUEL), m(5000, false, "Ramesh ji", Category.INCOME, who = "Ramesh ji"),
            m(24500, true, "site par cement", Category.SITE, d.minusDays(0)), m(1200, true, "bijli ka bill", Category.BILLS, d), m(125000, false, "plot ka commission", Category.INCOME, d)),
        pending = listOf(Work(++id, "bijli ka bill bharna", "", d.minusDays(1), null), Work(++id, "Suresh ji ko call karna", "", null, null), Work(++id, "site ka naksha banwana", "", d.plusDays(3), null)),
        finished = listOf(Work(++id, "site visit", "", null, now.minusHours(2))),
        alarms = listOf(a("meeting Ramesh ji ke saath", d.atTime(17, 0)), a("", d.plusDays(1).atTime(6, 0), Repeat.DAILY, true), a("site visit", d.plusDays(3).atTime(10, 30), Repeat(setOf(DayOfWeek.MONDAY))), a("dawai", d.atTime(21, 0), on = false)),
    )

    private object NoHome : HomeActions {
        var talked = 0; var removed: Long? = null
        override fun talk() { talked++ }; override fun wake() {}; override fun sleep() {}; override fun settings() {}
        override fun finish(w: Work, done: Boolean) {}; override fun toggle(a: Alarm, on: Boolean) {}; override fun remove(t: Book.Table, id: Long) { removed = id }
    }
    private object NoSetup : SetupActions {
        override fun back() {}; override fun allow() {}; override fun name(v: String) {}; override fun voice(id: String) {}; override fun tune(pitch: Float, rate: Float) {}
        override fun enroll() {}; override fun cancelEnroll() {}; override fun strictness(v: Float) {}; override fun battery() {}; override fun autostart() {}
        override fun fullScreen() {}; override fun language(v: String) {}; override fun installVoices() {}
    }

    private fun shot(name: String, content: @Composable () -> Unit) {
        ui.setContent { RamTheme { content() } }
        ui.waitForIdle()
        save(name)
    }
    private fun save(name: String) {
        val f = File("build/screens/$name.png").apply { parentFile!!.mkdirs() }
        val v = ui.activity.window.decorView
        val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        ui.runOnUiThread { v.draw(Canvas(b)) }
        f.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun today() = shot("1-aaj") { Home(full, NoHome) }
    @Test fun money() = shot("2-paisa") { Home(full, NoHome, Tab.MONEY) }
    @Test fun work() = shot("3-kaam") { Home(full, NoHome, Tab.WORK) }
    @Test fun alarms() = shot("4-alarm") { Home(full, NoHome, Tab.ALARMS) }
    @Test fun empty() = shot("5-pehla-din") { Home(HomeState(now, setupDone = false), NoHome) }
    @Test fun setup() = shot("6-setting") {
        Setup(SetupState(allowed = true, voices = listOf(VoiceChoice("a", "Hindi awaaz 1", "Bina internet ke chalti hai"), VoiceChoice("b", "Hindi awaaz 2", "Bina internet ke chalti hai")), voice = "a", taken = 3, hint = "Mil gaya."), NoSetup)
    }
    @Test fun ring() = shot("7-alarm-bajta") { Ring(full.alarms[0], LocalTime.of(17, 0), {}, {}) }

    @Test fun tappingWorks() {
        ui.setContent { RamTheme { Home(full, NoHome) } }
        ui.onNodeWithText("Abhi bolo").performClick()
        assertEquals(1, NoHome.talked)
        ui.onNodeWithText("Kaam").performClick()
        ui.onNode(hasText("3 kaam baaki")).assertExists()
        ui.onNodeWithText("Site ka naksha banwana").performClick()
        ui.onNodeWithText("Hatao").performClick()
        assertEquals(full.pending[2].id, NoHome.removed)
    }
}
