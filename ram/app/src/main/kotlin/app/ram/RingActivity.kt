package app.ram

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.ram.core.Show
import app.ram.ui.Ink
import app.ram.ui.MainButton
import app.ram.ui.QuietButton
import app.ram.ui.RamTheme
import app.ram.ui.Type
import app.ram.ui.title
import java.time.LocalTime

/** Shown over the lock screen while an alarm rings. */
class RingActivity : ComponentActivity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent {
            val a by RingService.ringing.collectAsState()
            LaunchedEffect(a) { if (a == null) finish() }
            a?.let { RamTheme { Ring(it, LocalTime.now(), { send(RingService.STOP) }, { send(RingService.SNOOZE) }) } }
        }
    }

    private fun send(action: String) { startService(Intent(this, RingService::class.java).setAction(action).putExtra("minutes", 10)) }
}

@Composable
fun Ring(a: Alarm, now: LocalTime, stop: () -> Unit, snooze: () -> Unit) = Column(
    Modifier.fillMaxSize().background(Ink.Forest).statusBarsPadding().navigationBarsPadding().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally,
) {
    Spacer(Modifier.weight(1f))
    Text(Show.half(now).replaceFirstChar { it.uppercase() }, style = Type.Body)
    Text(Show.clock(now), style = Type.BigFigure.copy(fontSize = 84.sp, lineHeight = 92.sp))
    Text(a.title(), Modifier.padding(top = 20.dp), style = Type.Display, textAlign = TextAlign.Center)
    Spacer(Modifier.weight(1.4f))
    Text("“Band karo” boliye, ya", style = Type.Body)
    MainButton("Band karo", Modifier.fillMaxWidth().padding(top = 12.dp), onClick = stop)
    QuietButton("10 minute baad", Modifier.fillMaxWidth().padding(top = 8.dp), onClick = snooze)
}
