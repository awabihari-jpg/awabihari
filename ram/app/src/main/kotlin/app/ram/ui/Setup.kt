package app.ram.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

data class VoiceChoice(val id: String, val label: String, val detail: String)

data class SetupState(
    val allowed: Boolean = false,
    val name: String = "",
    val voices: List<VoiceChoice>? = null,
    val voice: String? = null,
    val pitch: Float = 1f,
    val rate: Float = 1f,
    val enrolled: Boolean = false,
    /** Recordings taken so far, or null when not recording. */
    val taken: Int? = null,
    val hint: String = "",
    val strictness: Float = 0.5f,
    val lastCall: String? = null,
    val batteryFree: Boolean = false,
    val fullScreen: Boolean = true,
    val language: String = "hi-IN",
)

interface SetupActions {
    fun back(); fun allow(); fun name(v: String); fun voice(id: String); fun tune(pitch: Float, rate: Float)
    fun enroll(); fun cancelEnroll(); fun strictness(v: Float); fun battery(); fun autostart(); fun fullScreen(); fun language(v: String); fun installVoices()
}

const val ENROLL = 8
/** Both ways of calling him, so the lock knows the owner saying either. */
fun enrollWord(taken: Int) = if (taken < 5) "“Hey Ram” boliye" else "Ab sirf “Ram” boliye"

@Composable
fun Setup(s: SetupState, act: SetupActions) = Column(Modifier.fillMaxSize().background(Ink.Carbon).statusBarsPadding().navigationBarsPadding().imePadding()) {
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Ram ki setting", style = Type.Title, modifier = Modifier.weight(1f))
        QuietButton("Ho gaya", onClick = act::back)
    }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 40.dp)) {
        Section("Ijazat")
        if (s.allowed) Done("Mic aur notification mil gaye.")
        else { Note("Ram ko sunne ke liye mic chahiye, aur alarm dikhane ke liye notification."); MainButton("Ijazat dein", Modifier.padding(top = 12.dp), onClick = act::allow) }

        Section("Aapka naam")
        var name by remember { mutableStateOf(s.name) }
        OutlinedTextField(name, { name = it; act.name(it) }, Modifier.fillMaxWidth(), textStyle = Type.Body, singleLine = true, label = { Text("Ram aapko kya kehkar bulaye", style = Type.Small) })

        Section("Ram ki awaaz")
        Note("Awaaz par tap karke suniye. Jo pasand aaye, wahi rahegi.")
        when {
            s.voices == null -> Note("Awaazein dhoondh raha hoon.")
            s.voices.isEmpty() -> { Note("Phone mein Hindi awaaz nahi hai."); MainButton("Hindi awaaz install karein", Modifier.padding(top = 12.dp), onClick = act::installVoices) }
            else -> {
                s.voices.forEach { v ->
                    Row(Modifier.fillMaxWidth().selectable(v.id == s.voice, role = Role.RadioButton) { act.voice(v.id) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(v.id == s.voice, null, Modifier.padding(end = 12.dp))
                        Column { Text(v.label, style = Type.Body); Text(v.detail, style = Type.Small) }
                    }
                }
                Tune("Awaaz", "bhaari", "patli", s.pitch, 0.6f..1.4f) { act.tune(it, s.rate) }
                Tune("Raftaar", "dheere", "tez", s.rate, 0.6f..1.5f) { act.tune(s.pitch, it) }
            }
        }

        Section("Awaaz-taala")
        if (s.taken != null) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Ink.Forest).padding(20.dp)) {
                Text(enrollWord(s.taken), style = Type.Title)
                Row(Modifier.padding(vertical = 16.dp).semantics { contentDescription = "${s.taken} mein se $ENROLL" }, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    repeat(ENROLL) { Box(Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(4.dp)).background(if (it < s.taken) Ink.Ivory else Ink.Ivory.copy(alpha = .2f))) }
                }
                Text(s.hint, style = Type.Body, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                QuietButton("Ruk jao", Modifier.padding(top = 8.dp), onClick = act::cancelEnroll)
            }
        } else {
            if (s.enrolled) Done("Ram sirf aapki awaaz par jaagta hai.") else Note("$ENROLL baar Ram ko bulaiye. Iske baad woh sirf aapki awaaz par jaagega.")
            if (s.hint.isNotEmpty()) Text(s.hint, Modifier.padding(top = 4.dp), style = Type.Small, color = Ink.Warning)
            MainButton(if (s.enrolled) "Dobara sikhaiye" else "Awaaz sikhaiye", Modifier.padding(top = 12.dp), color = if (s.enrolled) Ink.Forest else Ink.Clay, enabled = s.allowed, onClick = act::enroll)
            if (s.enrolled) {
                Tune("Sakhti", "jaldi maane", "pakka pehchane", s.strictness, 0f..1f, act::strictness)
                if (s.lastCall != null) Note(s.lastCall)
            }
        }

        Section("Aap kaise bolte hain")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((id, label) in listOf("hi-IN" to "Hindi, Hinglish", "en-IN" to "English"))
                MainButton(label, color = if (s.language == id) Ink.Forest else Ink.Obsidian) { act.language(id) }
        }

        Section("Screen band hone par")
        if (s.batteryFree) Done("Battery saver Ram ko nahi rokega.")
        else { Note("Battery saver Ram ko sula deta hai. Ram ko chhoot dein."); MainButton("Chhoot dein", Modifier.padding(top = 12.dp), onClick = act::battery) }
        Note("Xiaomi, Realme, Oppo ya Vivo mein Autostart bhi on karein.")
        QuietButton("App ki setting kholein", onClick = act::autostart)
        if (!s.fullScreen) { Note("Alarm poori screen par dikhe, iski ijazat dein."); MainButton("Ijazat dein", Modifier.padding(top = 12.dp), onClick = act::fullScreen) }
    }
}

@Composable private fun Note(t: String) = Text(t, Modifier.padding(top = 4.dp), style = Type.Small)
@Composable private fun Done(t: String) = Text(t, Modifier.padding(top = 4.dp), style = Type.Small, color = Ink.Success)

@Composable
private fun Tune(label: String, low: String, high: String, value: Float, range: ClosedFloatingPointRange<Float>, set: (Float) -> Unit) {
    var v by remember(value) { mutableFloatStateOf(value) }
    Column(Modifier.padding(top = 14.dp)) {
        Text(label, style = Type.Body)
        Slider(v, { v = it }, Modifier.semantics { contentDescription = label }, valueRange = range, onValueChangeFinished = { set(v) },
            colors = SliderDefaults.colors(thumbColor = Ink.Ivory, activeTrackColor = Ink.Clay, inactiveTrackColor = Ink.Rule))
        Row { Text(low, Modifier.weight(1f), style = Type.Small); Text(high, style = Type.Small) }
    }
}
