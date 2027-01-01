package app.ram.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import app.ram.Alarm
import app.ram.Book
import app.ram.Doer
import app.ram.Money
import app.ram.Mood
import app.ram.Work
import app.ram.core.Hindi
import app.ram.core.Show
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth

/** Everything the four tabs show. Plain data, so the screens can be drawn without a phone. */
data class HomeState(
    val now: LocalDateTime,
    val mood: Mood = Mood.ASLEEP,
    /** Changes twenty times a second, so it travels unread to the one place that draws it. */
    val level: State<Float> = mutableFloatStateOf(0f),
    val youSaid: String = "",
    val ramSaid: String = "",
    val locked: Boolean = false,
    val setupDone: Boolean = true,
    val money: List<Money> = emptyList(),
    val pending: List<Work> = emptyList(),
    val finished: List<Work> = emptyList(),
    val alarms: List<Alarm> = emptyList(),
)

interface HomeActions {
    fun talk(); fun wake(); fun sleep(); fun settings()
    fun finish(w: Work, done: Boolean); fun toggle(a: Alarm, on: Boolean); fun remove(t: Book.Table, id: Long)
}

enum class Tab(val label: String) { TODAY("Aaj"), MONEY("Paisa"), WORK("Kaam"), ALARMS("Alarm") }

@Composable
fun Home(s: HomeState, act: HomeActions, start: Tab = Tab.TODAY) {
    var tab by rememberSaveable { mutableStateOf(start) }
    var removing by remember { mutableStateOf<Triple<Book.Table, Long, String>?>(null) }
    val askRemove = { t: Book.Table, id: Long, what: String -> removing = Triple(t, id, what) }
    Column(Modifier.fillMaxSize().background(Ink.Carbon).statusBarsPadding().navigationBarsPadding()) {
        Box(Modifier.weight(1f)) {
            when (tab) {
                Tab.TODAY -> Today(s, act, askRemove)
                Tab.MONEY -> MoneyTab(s, askRemove)
                Tab.WORK -> WorkTab(s, act, askRemove)
                Tab.ALARMS -> AlarmTab(s, act, askRemove)
            }
        }
        Row(Modifier.fillMaxWidth().background(Ink.Obsidian)) {
            Tab.entries.forEach { t ->
                val on = t == tab
                Column(Modifier.weight(1f).selectable(on, role = Role.Tab) { tab = t }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.fillMaxWidth().height(3.dp).background(if (on) Ink.Clay else Color.Transparent))
                    Text(t.label, Modifier.padding(vertical = 15.dp), style = Type.Body.copy(fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal), color = if (on) Ink.Ivory else Ink.Steel)
                }
            }
        }
    }
    removing?.let { (t, id, what) ->
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text("Hata doon?", style = Type.Title) },
            text = { Text(what, style = Type.Body) },
            confirmButton = { QuietButton("Hatao", color = Ink.Error) { act.remove(t, id); removing = null } },
            dismissButton = { QuietButton("Rehne do") { removing = null } },
        )
    }
}

private val edge = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 32.dp)

@Composable
private fun Today(s: HomeState, act: HomeActions, remove: (Book.Table, Long, String) -> Unit) {
    val today = s.now.toLocalDate()
    val rows = s.money.filter { it.day == today }
    val alarms = s.alarms.filter { it.on && it.at.toLocalDate() == today }
    val work = s.pending.filter { it.due == null || !it.due.isAfter(today) }
    LazyColumn(contentPadding = edge) {
        item {
            Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("राम", style = Type.Display, modifier = Modifier.weight(1f).semantics { contentDescription = "Ram" })
                QuietButton("Setting", color = Ink.Steel, onClick = act::settings)
            }
        }
        item { Ear(s, act) }
        item {
            val got = rows.filter { !it.out }.sumOf { it.paise }
            val out = rows.filter { it.out }.sumOf { it.paise }
            Row(Modifier.fillMaxWidth().padding(top = 28.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Total("Aaya", Show.rupees(got), Ink.Success, Modifier.weight(1f))
                Total("Gaya", Show.rupees(out), Ink.Ivory, Modifier.weight(1f))
            }
        }
        item { Section("Aaj ke alarm") }
        if (alarms.isEmpty()) item { Text("Aaj aur koi alarm nahi. Boliye: “shaam 5 baje meeting hai.”", style = Type.Small) }
        items(alarms, { "a${it.id}" }) { a ->
            Rule()
            Line(a.title(), a.repeat?.let(Show::repeat), Modifier.clickable { remove(Book.Table.ALARM, a.id, a.title()) }) { Text(Show.clock(a.at.toLocalTime()) + " " + Show.half(a.at.toLocalTime()), style = Type.Figure, color = Ink.Gold) }
        }
        item { Section("Aaj ka kaam") }
        if (work.isEmpty()) item { Text("Koi kaam baaki nahi. Boliye: “Sharma ji ko call karna hai.”", style = Type.Small) }
        items(work, { "w${it.id}" }) { w -> Rule(); WorkLine(w, today, act, remove) }
        if (rows.isNotEmpty()) item { Section("Aaj ka paisa") }
        items(rows, { "m${it.id}" }) { m -> Rule(); MoneyLine(m, remove) }
    }
}

@Composable
private fun Ear(s: HomeState, act: HomeActions) {
    val awake = s.mood != Mood.ASLEEP
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(if (awake) Ink.Forest else Ink.Obsidian).padding(20.dp)) {
        val head = when {
            !s.setupDone -> "Pehle mujhe taiyaar karein."
            else -> when (s.mood) {
                Mood.ASLEEP -> "So raha hoon."
                Mood.WAKING -> "Jaag raha hoon."
                Mood.WAITING -> "“Ram” boliye."
                Mood.LISTENING -> "Boliye, sun raha hoon."
                Mood.THINKING -> "Likh raha hoon."
                Mood.TALKING -> "Ram bol raha hai."
                Mood.DEAF -> "Mic abhi vyast hai."
            }
        }
        Text(head, style = Type.Title, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        val sub = when {
            !s.setupDone -> "Mic ki ijazat, awaaz aur awaaz-taala. Do minute lagenge."
            s.mood == Mood.ASLEEP -> "Alarm phir bhi bajenge. Jagane par “Ram” bolte hi sununga."
            s.mood == Mood.DEAF -> "Call ya recording khatam hote hi phir sununga."
            s.mood == Mood.WAITING && s.locked -> "Screen band ho tab bhi. Sirf aapki awaaz par."
            s.mood == Mood.WAITING -> "Abhi har awaaz par jaagta hoon. Setting mein awaaz-taala lagaiye."
            else -> null
        }
        if (sub != null) Text(sub, Modifier.padding(top = 6.dp), style = Type.Small, color = Ink.Ivory)
        if (awake && s.setupDone) Level(s.level, Modifier.fillMaxWidth().padding(vertical = 18.dp).height(36.dp)) else Spacer(Modifier.height(18.dp))
        if (s.youSaid.isNotBlank()) Said("Aap", s.youSaid)
        if (s.ramSaid.isNotBlank()) Said("Ram", s.ramSaid)
        if (s.youSaid.isNotBlank() || s.ramSaid.isNotBlank()) Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            when {
                !s.setupDone -> MainButton("Taiyaar karein", onClick = act::settings)
                !awake -> MainButton("Jagao", onClick = act::wake)
                else -> { MainButton("Abhi bolo", enabled = s.mood == Mood.WAITING, onClick = act::talk); QuietButton("Sula do", onClick = act::sleep) }
            }
        }
    }
}

@Composable
private fun Said(who: String, what: String) = Row(Modifier.padding(bottom = 4.dp)) {
    Text(who, Modifier.width(44.dp), style = Type.Body.copy(fontWeight = FontWeight.SemiBold))
    Text(what, style = Type.Body)
}

/** Shows what the microphone hears, so it is plain that Ram is listening. */
@Composable
private fun Level(level: State<Float>, modifier: Modifier) {
    val v by animateFloatAsState(level.value, tween(140), label = "level")
    Canvas(modifier) {
        val n = 41
        val gap = size.width / n
        for (i in 0 until n) {
            val middle = 1f - kotlin.math.abs(i - n / 2) / (n / 2f)
            val wobble = 0.55f + 0.45f * kotlin.math.sin(i * 1.7f)
            val h = (4.dp.toPx() + (size.height - 4.dp.toPx()) * v * middle * wobble).coerceAtMost(size.height)
            drawRoundRect(Ink.Ivory.copy(alpha = 0.35f + 0.65f * middle), Offset(i * gap, (size.height - h) / 2), Size(gap * 0.4f, h), CornerRadius(gap))
        }
    }
}

@Composable
private fun Total(label: String, value: String, color: Color, modifier: Modifier) = Column(modifier) {
    Text(label, style = Type.Small)
    Text(value, style = Type.BigFigure.copy(fontSize = if (value.length > 9) Type.Figure.fontSize * 1.25f else Type.BigFigure.fontSize), color = color, maxLines = 1)
}

@Composable
private fun MoneyLine(m: Money, remove: (Book.Table, Long, String) -> Unit) {
    val amount = (if (m.out) "−" else "+") + Show.rupees(m.paise)
    Line(m.note.cap(), listOfNotNull(m.party?.takeIf { it != m.note }?.cap(), m.category.label.takeIf { !it.equals(m.note, true) }).joinToString(", ").ifEmpty { null }, Modifier.clickable { remove(Book.Table.MONEY, m.id, "${m.note.cap()}, $amount") }) {
        Text(amount, style = Type.Figure, color = if (m.out) Ink.Ivory else Ink.Success)
    }
}

@Composable
private fun MoneyTab(s: HomeState, remove: (Book.Table, Long, String) -> Unit) {
    val today = s.now.toLocalDate()
    var month by rememberSaveable { mutableStateOf(0) }
    val ym = YearMonth.from(today).plusMonths(month.toLong())
    val rows = s.money.filter { YearMonth.from(it.day) == ym }
    val out = rows.filter { it.out }
    val got = rows.filter { !it.out }.sumOf { it.paise }
    LazyColumn(contentPadding = edge) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(ym.month.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH) + if (ym.year != today.year) " ${ym.year}" else "", style = Type.Title, modifier = Modifier.weight(1f))
                QuietButton("Pichhla", color = Ink.Steel) { month-- }
                if (month < 0) QuietButton("Agla", color = Ink.Steel) { month++ }
            }
        }
        item {
            val spent = out.sumOf { it.paise }
            Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Total("Aaya", Show.rupees(got), Ink.Success, Modifier.weight(1f))
                Total("Gaya", Show.rupees(spent), Ink.Ivory, Modifier.weight(1f))
            }
            Text(if (got >= spent) "Bacha ${Show.rupees(got - spent)}" else "${Show.rupees(spent - got)} zyada kharch", Modifier.padding(top = 8.dp), style = Type.Figure, color = if (got >= spent) Ink.Ivory else Ink.Warning)
        }
        if (rows.isEmpty()) item { Text("Is mahine kuch nahi likha. Boliye: “500 rupaye petrol mein kharch.”", Modifier.padding(top = 28.dp), style = Type.Small) }
        if (out.isNotEmpty()) {
            val cats = Doer.byCategory(out)
            item { Section("Kahan gaya") }
            items(cats, { "c${it.first}" }) { (c, v) ->
                Column(Modifier.padding(vertical = 7.dp)) {
                    Row { Text(c.label, Modifier.weight(1f), style = Type.Body); Text(Show.rupees(v), style = Type.Figure) }
                    Box(Modifier.padding(top = 6.dp).fillMaxWidth(v.toFloat() / cats[0].second).height(6.dp).clip(RoundedCornerShape(3.dp)).background(Ink.Clay))
                }
            }
        }
        rows.groupBy { it.day }.forEach { (d, list) ->
            item("d$d") { Section(Show.day(d, today)) }
            items(list, { "m${it.id}" }) { m -> Rule(); MoneyLine(m, remove) }
        }
    }
}

@Composable
private fun WorkLine(w: Work, today: LocalDate, act: HomeActions, remove: (Book.Table, Long, String) -> Unit) {
    val done = w.doneAt != null
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(48.dp).toggleable(done, role = Role.Checkbox) { act.finish(w, it) }.semantics { contentDescription = w.note }, contentAlignment = Alignment.CenterStart) {
            Canvas(Modifier.size(24.dp)) {
                if (done) {
                    drawCircle(Ink.Success)
                    val p = androidx.compose.ui.graphics.Path().apply { moveTo(size.width * .28f, size.height * .52f); lineTo(size.width * .44f, size.height * .67f); lineTo(size.width * .73f, size.height * .35f) }
                    drawPath(p, Ink.Carbon, style = androidx.compose.ui.graphics.drawscope.Stroke(2.5.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round))
                } else drawCircle(Ink.Steel, radius = size.width / 2 - 1.dp.toPx(), style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
            }
        }
        Column(Modifier.weight(1f).clickable { remove(Book.Table.WORK, w.id, w.note.cap()) }.padding(vertical = 14.dp)) {
            Text(w.note.cap(), style = Type.Body, color = if (done) Ink.Steel else Ink.Ivory, textDecoration = if (done) TextDecoration.LineThrough else null)
            val late = !done && w.due != null && w.due.isBefore(today)
            val sub = if (done) Show.day(w.doneAt!!.toLocalDate(), today) else w.due?.let { Show.day(it, today) + if (late) ", der ho gayi" else "" }
            if (sub != null) Text(sub, style = Type.Small, color = if (late) Ink.Warning else Ink.Steel)
        }
    }
}

@Composable
private fun WorkTab(s: HomeState, act: HomeActions, remove: (Book.Table, Long, String) -> Unit) {
    val today = s.now.toLocalDate()
    LazyColumn(contentPadding = edge) {
        item { Text(if (s.pending.isEmpty()) "Sab kaam poora." else "${s.pending.size} kaam baaki", style = Type.Title, modifier = Modifier.padding(bottom = 12.dp)) }
        if (s.pending.isEmpty()) item { Text("Naya kaam jodne ke liye boliye: “Bijli ka bill bharna hai.”", style = Type.Small) }
        items(s.pending, { "p${it.id}" }) { w -> Rule(); WorkLine(w, today, act, remove) }
        if (s.finished.isNotEmpty()) item { Section("Poore hue") }
        items(s.finished, { "f${it.id}" }) { w -> Rule(); WorkLine(w, today, act, remove) }
    }
}

@Composable
private fun AlarmTab(s: HomeState, act: HomeActions, remove: (Book.Table, Long, String) -> Unit) {
    val today = s.now.toLocalDate()
    LazyColumn(contentPadding = edge) {
        item { Text("Alarm", style = Type.Title, modifier = Modifier.padding(bottom = 12.dp)) }
        if (s.alarms.isEmpty()) item { Text("Koi alarm nahi. Boliye: “kal subah 7 baje utha dena.”", style = Type.Small) }
        items(s.alarms, { "a${it.id}" }) { a ->
            val on = a.on
            Rule()
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).clickable { remove(Book.Table.ALARM, a.id, a.title()) }) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(Show.clock(a.at.toLocalTime()), style = Type.BigFigure, color = if (on) Ink.Ivory else Ink.Steel)
                        Text(Show.half(a.at.toLocalTime()), Modifier.padding(start = 8.dp, bottom = 4.dp), style = Type.Small)
                    }
                    Text(a.title(), style = Type.Body, color = if (on) Ink.Ivory else Ink.Steel)
                    Text(a.repeat?.let(Show::repeat) ?: Show.day(a.at.toLocalDate(), today), style = Type.Small)
                }
                Switch(on, { act.toggle(a, it) }, Modifier.semantics { contentDescription = a.title() }, colors = SwitchDefaults.colors(
                    checkedThumbColor = Ink.Ivory, checkedTrackColor = Ink.Clay, uncheckedThumbColor = Ink.Steel, uncheckedTrackColor = Ink.Obsidian, uncheckedBorderColor = Ink.Steel))
            }
        }
    }
}

fun String.cap() = replaceFirstChar { it.uppercase() }
fun Alarm.title() = note.cap().ifEmpty { if (waking) "Uthna hai" else "Alarm" }
