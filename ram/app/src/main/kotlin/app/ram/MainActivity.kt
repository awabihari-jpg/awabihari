package app.ram

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import app.ram.core.Offline
import app.ram.core.VoiceLock
import app.ram.core.WakeWord
import app.ram.ui.ENROLL
import app.ram.ui.Home
import app.ram.ui.HomeActions
import app.ram.ui.HomeState
import app.ram.ui.RamTheme
import app.ram.ui.Setup
import app.ram.ui.SetupActions
import app.ram.ui.SetupState
import app.ram.ui.VoiceChoice
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity(), HomeActions, SetupActions {
    private var inSetup by mutableStateOf(false)
    private var setup by mutableStateOf(SetupState())
    private var enrolling: Job? = null

    private val ask = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        refresh()
        if (!micAllowed() && !shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO)) autostart() // refused for good: only Settings can undo it
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        enableEdgeToEdge()
        refresh()
        lifecycleScope.launch { loadVoices() }
        setContent {
            RamTheme {
                if (inSetup) { BackHandler { back() }; Setup(setup, this) } else Home(state(), this)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refresh()
        // Every visit to the app is a chance to get the microphone back after Android or a battery saver took it.
        if (ram.prefs.on && micAllowed() && enrolling == null && Status.mood.value.let { it == Mood.ASLEEP || it == Mood.DEAF }) RamService.start(this)
        Alarms.armAll(this)
    }

    @androidx.compose.runtime.Composable
    private fun state(): HomeState {
        val book by ram.book.changes.collectAsState()
        val prefs by ram.prefs.changes.collectAsState()
        val minute by produceState(LocalDateTime.now()) { while (true) { delay(60_000L - System.currentTimeMillis() % 60_000L); value = LocalDateTime.now() } }
        val today = minute.toLocalDate()
        val data by produceState(HomeState(minute), book, today) {
            value = withContext(Dispatchers.IO) {
                HomeState(LocalDateTime.now(), money = ram.book.money(today.minusYears(2), today), pending = ram.book.pending(),
                    finished = ram.book.finished(today.minusDays(30), today), alarms = ram.book.alarms(onlyOn = false).filter { it.on || it.at.toLocalDate() >= today.minusDays(1) })
            }
        }
        val mood by Status.mood.collectAsState()
        val level by Status.level.collectAsState()
        val you by Status.youSaid.collectAsState()
        val said by Status.ramSaid.collectAsState()
        val locked = remember(prefs) { ram.prefs.prints.size >= 3 }
        return data.copy(now = minute, mood = mood, level = level, youSaid = you, ramSaid = said, locked = locked, setupDone = setup.allowed)
    }

    // ---- home ----
    override fun talk() = RamService.start(this, call = true)
    override fun wake() { if (!micAllowed()) { settings(); return }; ram.prefs.on = true; RamService.start(this) }
    override fun sleep() { ram.prefs.on = false; RamService.stop(this) }
    override fun settings() { inSetup = true }
    override fun finish(w: Work, done: Boolean) = ram.book.finish(w.id, if (done) LocalDateTime.now() else null)
    override fun toggle(a: Alarm, on: Boolean) {
        var x = a.copy(on = on)
        if (on && !x.at.isAfter(LocalDateTime.now())) {
            val t = x.at.toLocalTime()
            val r = x.repeat
            x = x.copy(at = if (r != null) r.next(LocalDateTime.now(), t) else LocalDate.now().atTime(t).let { if (it.isAfter(LocalDateTime.now())) it else it.plusDays(1) })
        }
        ram.book.save(x)
        Alarms.arm(this, x)
    }
    override fun remove(t: Book.Table, id: Long) { if (t == Book.Table.ALARM) Alarms.cancel(this, id); ram.book.remove(t, id) }

    // ---- setup ----
    private fun micAllowed() = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    private fun notifyAllowed() = Build.VERSION.SDK_INT < 33 || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun refresh() {
        val p = ram.prefs
        setup = setup.copy(
            allowed = micAllowed() && notifyAllowed(), name = p.name, voice = p.voice ?: setup.voice, pitch = p.pitch, rate = p.rate, enrolled = p.prints.size >= 3, strictness = p.strictness,
            lastCall = Status.lastCall, batteryFree = getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName),
            fullScreen = Build.VERSION.SDK_INT < 34 || getSystemService(NotificationManager::class.java).canUseFullScreenIntent(), language = p.language,
        )
    }

    private suspend fun loadVoices() {
        val all = ram.mouth.voices()
        val count = HashMap<Boolean, Int>()
        setup = setup.copy(voices = all.map { v ->
            val hindi = v.locale.language == "hi"
            val n = (count[hindi] ?: 0) + 1; count[hindi] = n
            VoiceChoice(v.name, (if (hindi) "Hindi" else "Indian English") + " awaaz $n", if (v.isNetworkConnectionRequired) "Internet chahiye" else "Bina internet ke chalti hai")
        }, voice = ram.prefs.voice ?: all.firstOrNull()?.name)
    }

    override fun back() {
        cancelEnroll()
        inSetup = false
        if (micAllowed()) { ram.prefs.on = true; if (Status.mood.value == Mood.ASLEEP) RamService.start(this) }
    }
    override fun allow() = ask.launch(buildList { add(Manifest.permission.RECORD_AUDIO); if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS) }.toTypedArray())
    override fun name(v: String) { ram.prefs.name = v }
    override fun voice(id: String) { ram.prefs.voice = id; setup = setup.copy(voice = id); sample() }
    override fun tune(pitch: Float, rate: Float) { ram.prefs.pitch = pitch; ram.prefs.rate = rate; setup = setup.copy(pitch = pitch, rate = rate); sample() }
    private fun sample() { lifecycleScope.launch { ram.mouth.say("जी ${ram.prefs.name}, मैं राम। शाम 5 बजे मीटिंग है।") } }
    override fun strictness(v: Float) { ram.prefs.strictness = v; refresh() ; restart() }
    override fun language(v: String) { ram.prefs.language = v; refresh() }
    private fun restart() { if (ram.prefs.on && Status.mood.value != Mood.ASLEEP) { RamService.stop(this); lifecycleScope.launch { delay(300); RamService.start(this@MainActivity) } } }

    @SuppressLint("BatteryLife") // Listening with the screen off is the whole purpose of the app.
    override fun battery() = open(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
    override fun autostart() = open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
    override fun fullScreen() { if (Build.VERSION.SDK_INT >= 34) open(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:$packageName"))) }
    override fun installVoices() = open(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA))
    private fun open(i: Intent) { runCatching { startActivity(i) } }

    override fun cancelEnroll() { enrolling?.cancel(); enrolling = null; setup = setup.copy(taken = null, hint = "") }

    override fun enroll() {
        RamService.stop(this)
        setup = setup.copy(taken = 0, hint = "Taiyaar ho raha hoon.")
        enrolling = lifecycleScope.launch {
            try {
                val (model, voices) = Models.get(this@MainActivity)
                val got = ArrayList<FloatArray>()
                Offline(model, voices).use { offline ->
                    setup = setup.copy(hint = "Normal awaaz mein, phone thoda door rakhkar.")
                    Mic { ram.mouth.talking }.until({}) { u ->
                        val v = WakeWord.find(offline.words(u), WakeWord.SURE)?.let { offline.caller(u, it) }
                        if (v != null) got += v
                        withContext(Dispatchers.Main) { setup = setup.copy(taken = got.size, hint = if (v != null) "Mil gaya." else "Saaf nahi suna. Phir se boliye.") }
                        if (got.size == ENROLL) Unit else null
                    }
                }
                ram.prefs.prints = got
                val steady = VoiceLock.steadiness(got) > 0.4f
                setup = setup.copy(taken = null, hint = if (steady) "" else "Awaaz har baar alag aayi. Shaant jagah mein ek baar phir sikhaiye.")
            } catch (e: MicBusy) {
                setup = setup.copy(taken = null, hint = "Mic kisi aur app ke paas hai. Use band karke phir sikhaiye.")
            } finally {
                enrolling = null
                refresh()
            }
        }
    }
}
