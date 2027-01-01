package app.ram

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.ram.core.Show
import java.time.LocalDateTime

object Alarms {
    private const val LATE_MINUTES = 30L

    private fun fire(ctx: Context, id: Long) = PendingIntent.getBroadcast(
        ctx, id.toInt(), Intent(ctx, AlarmReceiver::class.java).putExtra("id", id), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    /** setAlarmClock is the one kind of alarm Android never delays, even in deep sleep. */
    fun arm(ctx: Context, a: Alarm) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        if (!a.on) { am.cancel(fire(ctx, a.id)); return }
        val open = PendingIntent.getActivity(ctx, 0, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        am.setAlarmClock(AlarmManager.AlarmClockInfo(a.at.millis(), open), fire(ctx, a.id))
    }

    fun cancel(ctx: Context, id: Long) = ctx.getSystemService(AlarmManager::class.java).cancel(fire(ctx, id))

    /** Called when one rings: moves a repeating alarm to its next time, retires a single one. */
    fun advance(ctx: Context, a: Alarm, now: LocalDateTime = LocalDateTime.now()) {
        val r = a.repeat
        if (r == null) { ctx.ram.book.save(a.copy(on = false)); return }
        var next = r.next(a.at, a.at.toLocalTime())
        while (!next.isAfter(now)) next = r.next(next, a.at.toLocalTime())
        a.copy(at = next).let { ctx.ram.book.save(it); arm(ctx, it) }
    }

    /** After a restart or a clock change Android has forgotten every alarm, so set them again. */
    fun armAll(ctx: Context, now: LocalDateTime = LocalDateTime.now()) {
        for (a in ctx.ram.book.alarms()) {
            if (a.at.isAfter(now)) { arm(ctx, a); continue }
            // A little late is still worth ringing. It goes through the alarm clock because a boot receiver may not start sound itself.
            if (a.at.plusMinutes(LATE_MINUTES).isAfter(now)) arm(ctx, a.copy(at = now.plusSeconds(5)))
            else { missed(ctx, a); advance(ctx, a, now) }
        }
    }

    fun missed(ctx: Context, a: Alarm) {
        val n = Notification.Builder(ctx, RamApp.NUDGE).setSmallIcon(R.drawable.ic_ram)
            .setContentTitle("Chhoot gaya: " + a.note.ifEmpty { "Alarm" })
            .setContentText(Show.day(a.at.toLocalDate(), LocalDateTime.now().toLocalDate()) + ", " + Show.half(a.at.toLocalTime()) + " " + Show.clock(a.at.toLocalTime()))
            .setContentIntent(PendingIntent.getActivity(ctx, 0, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)).setAutoCancel(true).build()
        ctx.getSystemService(NotificationManager::class.java).notify(1000 + a.id.toInt(), n)
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, i: Intent) {
        val a = ctx.ram.book.alarm(i.getLongExtra("id", -1)) ?: return
        if (!a.on) return
        Alarms.advance(ctx, a)
        ctx.startForegroundService(Intent(ctx, RingService::class.java).putExtra("id", a.id))
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, i: Intent) {
        Alarms.armAll(ctx)
        val restarted = i.action == Intent.ACTION_BOOT_COMPLETED || i.action == Intent.ACTION_MY_PACKAGE_REPLACED
        // Android lets no app open the microphone by itself after a restart; one tap is required.
        if (restarted && ctx.ram.prefs.on) RamService.nudge(ctx, "Phone dobara chalu hua. Ram ko jagane ke liye tap karein.")
    }
}
