package app.ram

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context

class RamApp : Application() {
    val prefs by lazy { Prefs(this) }
    val book by lazy { Book(this) }
    val mouth by lazy { Mouth(this, prefs) }
    val doer by lazy { Doer(this, book, prefs) }

    override fun onCreate() {
        super.onCreate()
        // Only a build made for one person carries a voice; the file is never in the repository.
        runCatching { assets.open("owner/voice").use { it.readBytes().decodeToString() } }.getOrNull()?.let(prefs::builtIn)
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(LISTEN, "Ram sun raha hai", NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) })
        // RingService makes the sound itself, as an alarm, so the channel stays silent.
        nm.createNotificationChannel(NotificationChannel(RING, "Alarm", NotificationManager.IMPORTANCE_HIGH).apply { setSound(null, null); setBypassDnd(true) })
        nm.createNotificationChannel(NotificationChannel(NUDGE, "Ram ko aapki zaroorat", NotificationManager.IMPORTANCE_DEFAULT))
    }

    companion object { const val LISTEN = "listen"; const val RING = "ring"; const val NUDGE = "nudge" }
}

val Context.ram: RamApp get() = applicationContext as RamApp
