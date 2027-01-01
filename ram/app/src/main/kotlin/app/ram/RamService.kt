package app.ram

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import app.ram.core.Act
import app.ram.core.Brain
import app.ram.core.Hindi
import app.ram.core.Offline
import app.ram.core.Say
import app.ram.core.Utterance
import app.ram.core.VoiceLock
import app.ram.core.WakeWord
import java.time.LocalDateTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Keeps the microphone open with the screen off and waits for "Ram" or "Hey Ram" in the owner's voice.
 * Must be started while the app is on screen: Android gives a service started in the background no microphone.
 */
class RamService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var loop: Job? = null
    private var wake: PowerManager.WakeLock? = null
    @Volatile private var callNow = false
    /** Tries in a row without the microphone. */
    private var waits = 0

    private var alive = true

    override fun onBind(i: Intent?): IBinder? = null

    /** The listening loop ends a moment after the service does. Its last word must not be "awake", or nothing would ever wake him again. */
    private fun show(m: Mood, level: Float? = null) = synchronized(Status) { if (alive) { Status.mood.value = m; if (level != null) Status.level.value = level } }

    override fun onStartCommand(i: Intent?, flags: Int, startId: Int): Int {
        if (i?.action == OFF) { ram.prefs.on = false; stopSelf(); return START_NOT_STICKY }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) { stopSelf(); return START_NOT_STICKY }
        try {
            if (Build.VERSION.SDK_INT >= 30) startForeground(ID, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE) else startForeground(ID, notification())
        } catch (e: Exception) { // Android 12+: not allowed from the background
            Log.w(TAG, "cannot listen from the background", e)
            nudge(this, "Ram so gaya hai. Jagane ke liye tap karein.")
            stopSelf()
            return START_NOT_STICKY
        }
        getSystemService(NotificationManager::class.java).cancel(NUDGE_ID)
        if (i?.action == CALL) callNow = true
        if (loop?.isActive != true) {
            if (wake == null) wake = getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ram:listen")
            @Suppress("WakelockTimeout") wake?.acquire()
            loop = scope.launch { live() }
        }
        return START_STICKY
    }

    private suspend fun live() {
        show(Mood.WAKING)
        val (model, voices) = Models.get(this)
        val ears = Ears(this, ram.prefs)
        Offline(model, voices).let { offline ->
            while (scope.isActive) {
                try {
                    val call = waitForName(offline)
                    converse(call, offline, ears)
                } catch (e: MicBusy) {
                    // A phone call or another recorder has the microphone. Try again, less and less often.
                    show(Mood.DEAF)
                    val inCall = getSystemService(AudioManager::class.java).mode != AudioManager.MODE_NORMAL
                    if (!inCall && ++waits == 12) nudge(this, "Ram ko mic nahi mil raha. Ek baar tap karein.")
                    delay(5000)
                }
            }
        }
    }

    /** [rest] is what followed the name in the same breath, [text] what the offline model made of it. */
    private class Call(val rest: ShortArray?, val text: String?)

    private suspend fun waitForName(offline: Offline): Call {
        val lock = ram.prefs.lock()
        val mic = Mic { ram.mouth.talking || RingService.toneOn }
        return mic.until({ show(Mood.WAITING, it); waits = 0 }, { if (callNow) Call(null, null).also { callNow = false } else null }) { u ->
            val words = offline.words(u)
            // While an alarm rings, a plain "band karo" is enough, from anyone in the room.
            if (RingService.ringing.value != null && words.zipWithNext().any { (a, b) -> a.text == "बंद" && b.text == "करो" }) return@until Call(null, "बंद करो")
            val hit = WakeWord.find(words, WakeWord.SURE) ?: return@until null
            if (lock != null && !isOwner(offline, lock, u, hit)) return@until null
            val rest = if (u.seconds - hit.to > 0.7f) u.part(hit.to) else null
            Call(rest, rest?.let(offline::sentence)?.ifBlank { null })
        }
    }

    private fun isOwner(offline: Offline, lock: VoiceLock, u: Utterance, hit: WakeWord.Hit): Boolean {
        val v = offline.caller(u, hit) ?: return false
        val score = lock.score(v)
        Status.lastCall = "Pichhli pukaar: ${(score * 100).toInt()}% mili, ${(lock.threshold * 100).toInt()}% chahiye thi."
        return score >= lock.threshold
    }

    private suspend fun converse(call: Call, offline: Offline, ears: Ears) {
        val now = LocalDateTime.now()
        val ringing = RingService.ringing.value != null
        // "Ram, band karo" or "Ram, kitne baje hain" in one breath: the offline model is good enough, nothing gets written down.
        val quick = call.text?.let { Brain.understand(it, now, ringing) }
        if (quick != null && quick.all { it is Act.Stop || it is Act.Snooze || it is Act.Ask || it is Act.Remove && it.keys.isEmpty() && it.paise == null }) {
            answer(call.text, quick)
            return
        }
        var heard: String? = if (!ears.available) call.text else null
        if (heard == null) { talk(Say.yes(ram.prefs.name)); heard = listen(offline, ears) }
        repeat(3) { turn ->
            val text = heard ?: return
            val acts = Brain.understand(text, LocalDateTime.now(), ringing)
            if (acts.singleOrNull() != Act.Unclear) { answer(text, acts); return }
            Status.youSaid.value = Hindi.latin(text)
            if (turn == 2) { talk(Say.GAVE_UP); return }
            talk(Say.UNCLEAR)
            heard = listen(offline, ears)
        }
    }

    private suspend fun listen(offline: Offline, ears: Ears): String? {
        show(Mood.LISTENING)
        Status.youSaid.value = ""
        Status.ramSaid.value = ""
        return when (val h = ears.listen { Status.youSaid.value = Hindi.latin(it) }) {
            is Heard.Words -> h.text
            Heard.Silence -> null
            is Heard.Failed -> {
                Log.w(TAG, "phone recogniser failed: ${h.code}; listening offline")
                talk(OFFLINE)
                show(Mood.LISTENING)
                withTimeoutOrNull(12_000) {
                    Mic { ram.mouth.talking || RingService.toneOn }.until({ Status.level.value = it }) { u -> offline.sentence(u.all).ifBlank { null } }
                }
            }
        }
    }

    private suspend fun answer(text: String?, acts: List<Act>) {
        show(Mood.THINKING)
        Status.youSaid.value = Hindi.latin(text.orEmpty())
        val reply = ram.doer.run(acts)
        Status.ramSaid.value = Hindi.latin(reply)
        talk(reply)
    }

    private suspend fun talk(s: String) { show(Mood.TALKING); ram.mouth.say(s) }

    override fun onDestroy() {
        scope.cancel()
        wake?.let { if (it.isHeld) it.release() }
        synchronized(Status) { alive = false; Status.mood.value = Mood.ASLEEP; Status.level.value = 0f }
        super.onDestroy()
    }

    private fun notification(): Notification = Notification.Builder(this, RamApp.LISTEN).setSmallIcon(R.drawable.ic_ram)
        .setContentTitle("Ram sun raha hai").setContentText("\"Ram\" ya \"Hey Ram\" boliye").setOngoing(true)
        .setContentIntent(PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
        .addAction(Notification.Action.Builder(null, "Sula do", PendingIntent.getService(this, 3, Intent(this, RamService::class.java).setAction(OFF), PendingIntent.FLAG_IMMUTABLE)).build())
        .build()

    companion object {
        private const val TAG = "Ram"
        private const val ID = 1
        private const val NUDGE_ID = 3
        private const val OFF = "off"
        private const val CALL = "call"
        private const val OFFLINE = "इंटरनेट नहीं है। धीरे से बोलिए।"

        fun start(ctx: Context, call: Boolean = false) {
            // Without the permission the service could not go to the foreground, and Android closes an app that breaks that promise.
            if (ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) return
            ctx.startForegroundService(Intent(ctx, RamService::class.java).setAction(if (call) CALL else null))
        }
        fun stop(ctx: Context) = ctx.stopService(Intent(ctx, RamService::class.java))

        fun nudge(ctx: Context, text: String) = ctx.getSystemService(NotificationManager::class.java).notify(NUDGE_ID,
            Notification.Builder(ctx, RamApp.NUDGE).setSmallIcon(R.drawable.ic_ram).setContentTitle("Ram").setContentText(text).setAutoCancel(true)
                .setContentIntent(PendingIntent.getActivity(ctx, 2, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)).build())
    }
}
