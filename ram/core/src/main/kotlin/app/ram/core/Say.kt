package app.ram.core

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * What Ram says back. Written in Devanagari, because Hindi voices pronounce it properly;
 * the screen shows the same line through [Hindi.latin].
 */
object Say {
    fun rupees(paise: Long): String {
        var r = Math.abs(paise) / 100
        val p = Math.abs(paise) % 100
        if (r == 0L) return if (p == 0L) "0 रुपये" else "$p पैसे"
        val out = ArrayList<String>()
        for ((unit, name) in listOf(10_000_000L to "करोड़", 100_000L to "लाख", 1_000L to "हज़ार")) {
            if (r >= unit) { out += "${r / unit} $name"; r %= unit }
        }
        if (r > 0) out += r.toString()
        return out.joinToString(" ") + " रुपये" + if (p > 0) " $p पैसे" else ""
    }

    private fun part(t: LocalTime) = when (t.hour) {
        in 4..11 -> "सुबह"; in 12..15 -> "दोपहर"; in 16..19 -> "शाम"; else -> "रात"
    }

    /** "शाम साढ़े 5 बजे" */
    fun clock(t: LocalTime): String {
        val h = (t.hour + 11) % 12 + 1
        val next = h % 12 + 1
        return part(t) + " " + when (t.minute) {
            0 -> "$h बजे"
            15 -> "सवा $h बजे"
            30 -> when (h) { 1 -> "डेढ़ बजे"; 2 -> "ढाई बजे"; else -> "साढ़े $h बजे" }
            45 -> if (next == 1) "पौन बजे" else "पौने $next बजे"
            else -> "$h बजकर ${t.minute} मिनट पर"
        }
    }

    private val weekdays = listOf("सोमवार", "मंगलवार", "बुधवार", "गुरुवार", "शुक्रवार", "शनिवार", "रविवार")
    private val months = listOf("जनवरी", "फ़रवरी", "मार्च", "अप्रैल", "मई", "जून", "जुलाई", "अगस्त", "सितंबर", "अक्टूबर", "नवंबर", "दिसंबर")
    fun weekday(d: DayOfWeek) = weekdays[d.value - 1]

    fun day(d: LocalDate, today: LocalDate): String = when (val n = d.toEpochDay() - today.toEpochDay()) {
        0L -> "आज"; 1L, -1L -> "कल"; 2L, -2L -> "परसों"
        else -> if (n in 3..6) weekday(d.dayOfWeek) else "${d.dayOfMonth} ${months[d.monthValue - 1]}"
    }

    fun moment(at: LocalDateTime, now: LocalDateTime): String {
        val mins = java.time.Duration.between(now, at).toMinutes()
        if (mins in 0..59 && at.toLocalTime().minute % 15 != 0) return "${mins.coerceAtLeast(1)} मिनट में"
        val d = day(at.toLocalDate(), now.toLocalDate())
        return (if (d == "आज") "" else "$d ") + clock(at.toLocalTime())
    }

    fun repeat(r: Repeat, at: LocalTime): String = when {
        r.everyMinutes != null -> if (r.everyMinutes % 60 == 0) (if (r.everyMinutes == 60) "हर घंटे" else "हर ${r.everyMinutes / 60} घंटे में") else "हर ${r.everyMinutes} मिनट में"
        r.monthDay != null -> "हर महीने ${r.monthDay} तारीख को ${clock(at)}"
        r.days.size == 7 -> "रोज़ ${clock(at)}"
        else -> "हर ${r.days.sorted().joinToString(" और ") { weekday(it) }} ${clock(at)}"
    }

    // ---- confirmations ----

    fun saved(a: Act.Money, today: LocalDate): String {
        val amount = rupees(a.paise)
        val whose = a.party?.let { _ -> a.spoken.takeIf { a.note == a.party } }
        val day = if (a.day == today) "" else day(a.day, today) + " "
        return day + when {
            whose != null -> if (a.out) "$whose को $amount दिए" else "$whose से $amount आए"
            a.party != null -> if (a.out) "${a.party} को $amount दिए, ${a.spoken}" else "${a.party} से $amount आए, ${a.spoken}"
            a.spoken.isEmpty() -> if (a.out) "$amount खर्च" else "$amount आए"
            else -> if (a.out) "${a.spoken}, $amount खर्च" else "${a.spoken}, $amount आए"
        } + "।"
    }

    fun saved(a: Act.Todo, today: LocalDate): String =
        "काम में जोड़ दिया" + (a.due?.let { ", ${day(it, today)} के लिए" } ?: "") + ": ${a.spoken}।"

    fun saved(a: Act.Alarm, now: LocalDateTime): String {
        val at = a.repeat?.let { repeat(it, a.at.toLocalTime()) } ?: moment(a.at, now)
        return if (a.waking && a.spoken.isEmpty()) "$at जगाऊँगा।" else "$at याद दिलाऊँगा" + (if (a.spoken.isEmpty()) "।" else ": ${a.spoken}।")
    }

    fun done(spoken: String, left: Int) = "बढ़िया। $spoken, पूरा हुआ। " + if (left == 0) "अब कोई काम बाकी नहीं।" else "$left काम बाकी।"
    fun logged(spoken: String) = "लिख लिया, काम पूरा: $spoken।"
    fun removed(what: String) = "हटा दिया: $what।"
    const val NOTHING_TO_REMOVE = "ऐसा कुछ नहीं मिला।"
    const val UNCLEAR = "समझ नहीं आया। फिर से बोलिए।"
    const val GAVE_UP = "ठीक है, बाद में बोलिए।"
    fun snoozed(min: Int) = "ठीक है, $min मिनट बाद फिर बोलूँगा।"
    fun yes(name: String) = if (name.isBlank()) "जी, बोलिए" else "जी $name"

    // ---- what the alarm says ----

    fun ring(spoken: String, waking: Boolean, lead: Int, name: String, now: LocalTime): String {
        val who = if (name.isBlank()) "" else "$name, "
        val time = clock(now).replace(" पर", "").replace("बजे", "बज गए").replace("बजकर", "बजकर")
        return when {
            waking -> "$who$time। उठ जाइए।" + if (spoken.isEmpty()) "" else " $spoken।"
            lead > 0 -> "$who$lead मिनट में: ${spoken.ifEmpty { "समय हो जाएगा" }}।"
            spoken.isEmpty() -> "$who$time।"
            else -> "$who$time। $spoken।"
        }
    }

    // ---- answers ----

    private fun span(a: Act.Ask, today: LocalDate) = when (a.span) {
        Act.Span.TODAY -> "आज"; Act.Span.YESTERDAY, Act.Span.TOMORROW -> "कल"; Act.Span.WEEK -> "इस हफ्ते"
        Act.Span.MONTH -> "इस महीने"; Act.Span.LAST_MONTH -> "पिछले महीने"; Act.Span.YEAR -> "इस साल"
        Act.Span.DAY -> day(a.from, today); Act.Span.ALL -> "अब तक"
    }

    fun spent(a: Act.Ask, out: Long, top: List<Pair<Category, Long>>, today: LocalDate): String {
        val s = span(a, today)
        if (a.category != null) return "$s ${a.category.spoken} में ${rupees(out)} खर्च।"
        if (out == 0L) return "$s कोई खर्च नहीं लिखा।"
        val most = top.firstOrNull()?.takeIf { top.size > 1 }?.let { " सबसे ज़्यादा ${it.first.spoken} में, ${rupees(it.second)}।" } ?: ""
        return "$s ${rupees(out)} खर्च।$most"
    }

    fun received(a: Act.Ask, got: Long, today: LocalDate): String {
        val from = a.category?.takeIf { it != Category.INCOME }?.let { " ${it.spoken} के" } ?: ""
        return if (got == 0L) "${span(a, today)}$from कुछ नहीं आया।".replace("के कुछ", "से कुछ") else "${span(a, today)}$from ${rupees(got)} आए।"
    }

    fun balance(a: Act.Ask, got: Long, out: Long, today: LocalDate): String {
        val left = got - out
        return "${span(a, today)} आए ${rupees(got)}, गए ${rupees(out)}। " + if (left >= 0) "बचे ${rupees(left)}।" else "${rupees(left)} ज़्यादा खर्च हुआ।"
    }

    fun tasks(a: Act.Ask, items: List<String>, today: LocalDate): String {
        val s = if (a.span == Act.Span.ALL) "" else span(a, today) + " "
        return if (items.isEmpty()) "${s}कोई काम बाकी नहीं।" else "$s${items.size} काम। " + list(items)
    }

    fun finished(a: Act.Ask, items: List<String>, today: LocalDate) =
        if (items.isEmpty()) "${span(a, today)} कोई पूरा काम नहीं लिखा।" else "${span(a, today)} ${items.size} काम पूरे हुए। " + list(items)

    fun alarms(a: Act.Ask, items: List<Pair<LocalDateTime, String>>, now: LocalDateTime): String {
        if (items.isEmpty()) return (if (a.span == Act.Span.ALL) "" else span(a, now.toLocalDate()) + " ") + "कोई अलार्म नहीं है।"
        val one = a.span != Act.Span.ALL && a.from == a.to
        return (if (one) span(a, now.toLocalDate()) + " ${items.size} अलार्म। " else "") +
            list(items.map { (at, note) -> (if (one) clock(at.toLocalTime()) else moment(at, now)) + " " + note.ifEmpty { "जगाना" } })
    }

    fun time(now: LocalDateTime) = clock(now.toLocalTime()).replace(" पर", "").replace("बजे", "बजे हैं").let { if ("मिनट" in it) "$it हुए हैं।" else "$it।" }

    private fun list(items: List<String>): String {
        val some = items.take(5)
        return some.joinToString("। ") + "।" + if (items.size > 5) " और ${items.size - 5}।" else ""
    }
}

/** Numbers and times for the screen. */
object Show {
    fun rupees(paise: Long): String {
        val n = (Math.abs(paise) / 100).toString()
        val head = n.dropLast(3)
        val s = if (head.isEmpty()) n else head.reversed().chunked(2).joinToString(",").reversed() + "," + n.takeLast(3)
        val p = Math.abs(paise) % 100
        return (if (paise < 0) "−" else "") + "₹" + s + if (p > 0) "." + p.toString().padStart(2, '0') else ""
    }

    fun clock(t: LocalTime) = "${(t.hour + 11) % 12 + 1}:${t.minute.toString().padStart(2, '0')}"
    fun half(t: LocalTime) = Hindi.latin(Say.clock(t.withMinute(0))).substringBefore(' ')
    fun day(d: LocalDate, today: LocalDate) = Hindi.latin(Say.day(d, today)).replaceFirstChar { it.uppercase() }
    fun repeat(r: Repeat): String = when {
        r.everyMinutes != null -> if (r.everyMinutes % 60 == 0) "Har ${r.everyMinutes / 60} ghante" else "Har ${r.everyMinutes} minute"
        r.monthDay != null -> "Har mahine ${r.monthDay} tareekh"
        r.days.size == 7 -> "Roz"
        else -> "Har " + r.days.sorted().joinToString(", ") { Hindi.latin(Say.weekday(it)) }
    }
}
