package app.ram

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import app.ram.core.Say
import app.ram.core.Show
import java.time.LocalDateTime
import java.time.LocalTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/** Rings an alarm: a short tone, then Ram says what it is for, then quiet so he can hear "band karo". */
class RingService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val queue = ArrayDeque<Alarm>()
    private var job: Job? = null
    private var tone: Ringtone? = null
    private var focus: AudioFocusRequest? = null
    private var wake: PowerManager.WakeLock? = null

    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, flags: Int, startId: Int): Int {
        when (i?.action) {
            STOP -> next()
            SNOOZE -> { ringing.value?.let { snooze(it, i.getIntExtra("minutes", 10).coerceAtLeast(1)) }; next() }
            else -> {
                val a = ram.book.alarm(i?.getLongExtra("id", -1) ?: -1)
                // startForegroundService() must always be answered, even if the alarm was deleted a moment ago.
                show(ringing.value ?: a)
                if (a != null) { if (ringing.value == null) ring(a) else queue.addLast(a) }
                if (ringing.value == null) finish()
            }
        }
        return START_NOT_STICKY
    }

    private fun show(a: Alarm?) {
        val n = notification(a)
        if (Build.VERSION.SDK_INT >= 29) startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK) else startForeground(ID, n)
    }

    private fun ring(a: Alarm) {
        ringing.value = a
        show(a)
        if (wake == null) wake = getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ram:ring").apply { acquire(12 * 60_000L) }
        val alarmSound = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
        if (focus == null) focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT).setAudioAttributes(alarmSound).build()
            .also { getSystemService(AudioManager::class.java).requestAudioFocus(it) }
        tone = RingtoneManager.getRingtone(this, RingtoneManager.getActualDefaultRingtoneUri(this, RingtoneManager.TYPE_ALARM) ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))
            ?.apply { audioAttributes = alarmSound }
        job = scope.launch {
            repeat(ROUNDS) {
                toneOn = true
                runCatching { tone?.play() }
                buzz()
                delay(if (a.waking) 6000 else 3000)
                runCatching { tone?.stop() }
                toneOn = false
                ram.mouth.say(Say.ring(a.spoken, a.waking, a.lead, ram.prefs.name, LocalTime.now()), alarm = true)
                delay(9000)
            }
            Alarms.missed(this@RingService, a)
            next()
        }
    }

    @Suppress("DEPRECATION")
    private fun buzz() = (getSystemService(Context.VIBRATOR_SERVICE) as Vibrator).vibrate(VibrationEffect.createWaveform(longArrayOf(0, 500, 300, 500, 300, 500), -1))

    private fun snooze(a: Alarm, minutes: Int) {
        val again = a.copy(id = 0, at = LocalDateTime.now().plusMinutes(minutes.toLong()), repeat = null, lead = 0, on = true)
        Alarms.arm(this, again.copy(id = ram.book.add(again)))
    }

    private fun next() {
        job?.cancel()
        runCatching { tone?.stop() }
        toneOn = false
        ram.mouth.hush()
        ringing.value = null
        val a = queue.removeFirstOrNull()
        if (a != null) ring(a) else finish()
    }

    private fun finish() {
        focus?.let { getSystemService(AudioManager::class.java).abandonAudioFocusRequest(it) }
        focus = null
        wake?.let { if (it.isHeld) it.release() }
        wake = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() { ringing.value = null; toneOn = false; scope.cancel(); super.onDestroy() }

    private fun notification(a: Alarm?): Notification {
        fun act(action: String) = PendingIntent.getService(this, action.hashCode(), Intent(this, RingService::class.java).setAction(action), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val full = PendingIntent.getActivity(this, 1, Intent(this, RingActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE)
        val now = LocalTime.now()
        return Notification.Builder(this, RamApp.RING).setSmallIcon(R.drawable.ic_ram)
            .setContentTitle(a?.note?.ifEmpty { null } ?: if (a?.waking == true) "Uth jaiye" else "Alarm")
            .setContentText(Show.half(now).replaceFirstChar { it.uppercase() } + " " + Show.clock(now))
            .setCategory(Notification.CATEGORY_ALARM).setOngoing(true).setVisibility(Notification.VISIBILITY_PUBLIC)
            .setFullScreenIntent(full, true).setContentIntent(full)
            .addAction(Notification.Action.Builder(null, "Band karo", act(STOP)).build())
            .addAction(Notification.Action.Builder(null, "10 minute baad", act(SNOOZE)).build())
            .build()
    }

    companion object {
        const val STOP = "stop"; const val SNOOZE = "snooze"
        private const val ID = 2
        private const val ROUNDS = 25 // about six minutes
        val ringing = MutableStateFlow<Alarm?>(null)
        /** The microphone ignores everything while the tone plays. */
        @Volatile var toneOn = false; private set
    }
}
