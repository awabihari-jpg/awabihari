package app.ram.core

import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

enum class Part(val usual: LocalTime) {
    MORNING(LocalTime.of(8, 0)), NOON(LocalTime.of(13, 0)), EVENING(LocalTime.of(18, 0)), NIGHT(LocalTime.of(21, 0))
}

/** How a schedule repeats. Exactly one of the three is set. */
data class Repeat(val days: Set<DayOfWeek> = emptySet(), val monthDay: Int? = null, val everyMinutes: Int? = null) {
    /** First moment strictly after [after]. */
    fun next(after: LocalDateTime, time: LocalTime): LocalDateTime {
        everyMinutes?.let { return after.plusMinutes(it.toLong()) }
        var d = after.toLocalDate()
        repeat(800) {
            val ok = if (monthDay != null) d.dayOfMonth == minOf(monthDay, d.lengthOfMonth()) else d.dayOfWeek in days
            if (ok && d.atTime(time).isAfter(after)) return d.atTime(time)
            d = d.plusDays(1)
        }
        error("no next date for $this")
    }

    fun code(): String = when {
        everyMinutes != null -> "E$everyMinutes"
        monthDay != null -> "M$monthDay"
        else -> "W" + days.sorted().joinToString("") { it.value.toString() }
    }

    companion object {
        val DAILY = Repeat(DayOfWeek.entries.toSet())
        fun parse(code: String?): Repeat? = when (code?.firstOrNull()) {
            'E' -> Repeat(everyMinutes = code.drop(1).toInt())
            'M' -> Repeat(monthDay = code.drop(1).toInt())
            'W' -> Repeat(code.drop(1).map { DayOfWeek.of(it - '0') }.toSet())
            else -> null
        }
    }
}

/**
 * Everything a sentence says about time, before deciding which side of now it means: "kal" is
 * yesterday for money already spent and tomorrow for an alarm.
 */
data class When(
    val swing: Int? = null,
    val today: Boolean = false,
    val weekday: DayOfWeek? = null,
    val monthDay: Int? = null,
    val month: Int? = null,
    val plusDays: Int? = null,
    val plusMonths: Int? = null,
    val hour: Int? = null,
    val minute: Int = 0,
    /** true when am/pm or a 24-hour clock settled the half of the day. */
    val sure: Boolean = false,
    val part: Part? = null,
    val after: Duration? = null,
    val leadMinutes: Int = 0,
    val repeat: Repeat? = null,
    val used: Set<Int> = emptySet(),
) {
    val hasDay get() = swing != null || today || weekday != null || monthDay != null || plusDays != null || plusMonths != null
    val hasClock get() = hour != null || after != null || part != null
    val any get() = hasDay || hasClock || repeat != null

    /** The same sentence often names the day once: "kal 5 baje meeting aur 7 baje dinner". */
    fun withDayOf(o: When) = if (hasDay || after != null || repeat != null) this else copy(
        swing = o.swing, today = o.today, weekday = o.weekday, monthDay = o.monthDay, month = o.month,
        plusDays = o.plusDays, plusMonths = o.plusMonths,
    )

    fun pastDay(today: LocalDate): LocalDate = when {
        swing != null -> today.minusDays(swing.toLong())
        weekday != null -> today.with(TemporalAdjusters.previousOrSame(weekday))
        monthDay != null -> onDate(today).let { if (it.isAfter(today)) (if (month != null) it.minusYears(1) else it.minusMonths(1)) else it }
        else -> today
    }

    fun futureDay(today: LocalDate): LocalDate? = when {
        swing != null -> today.plusDays(swing.toLong())
        this.today -> today
        weekday != null -> today.with(TemporalAdjusters.nextOrSame(weekday))
        monthDay != null && plusMonths != null -> today.withDayOfMonth(1).plusMonths(plusMonths.toLong()).let { it.withDayOfMonth(minOf(monthDay, it.lengthOfMonth())) }
        monthDay != null -> onDate(today).let { if (it.isBefore(today)) (if (month != null) it.plusYears(1) else it.plusMonths(1)) else it }
        plusDays != null -> today.plusDays(plusDays.toLong())
        plusMonths != null -> today.plusMonths(plusMonths.toLong())
        else -> null
    }

    private fun onDate(today: LocalDate): LocalDate {
        val m = if (month != null) today.withDayOfMonth(1).withMonth(month) else today.withDayOfMonth(1)
        return m.withDayOfMonth(minOf(monthDay!!, m.lengthOfMonth()))
    }

    /** When to ring. Null if the words give no usable future moment. */
    fun ringAt(now: LocalDateTime, waking: Boolean = false): LocalDateTime? {
        val at = eventAt(now, waking) ?: return null
        val early = at.minusMinutes(leadMinutes.toLong())
        return if (early.isAfter(now)) early else at
    }

    /** Minutes between ringing and the event itself, when "15 minute pehle" was asked for and still fits. */
    fun leadAt(now: LocalDateTime): Int = eventAt(now, false)?.let { if (it.minusMinutes(leadMinutes.toLong()).isAfter(now)) leadMinutes else 0 } ?: 0

    private fun eventAt(now: LocalDateTime, waking: Boolean): LocalDateTime? {
        if (after != null) return now.plus(after).truncatedTo(ChronoUnit.SECONDS)
        if (repeat != null) return repeat.next(now, clock(waking, daily = true))
        val day = futureDay(now.toLocalDate())
        if (hour == null) {
            if (day == null && part == null) return null
            val t = part?.usual ?: USUAL
            val d = day ?: now.toLocalDate()
            val at = d.atTime(t)
            return if (at.isAfter(now)) at else if (day == null) at.plusDays(1) else null
        }
        if (settled || waking || (day != null && day != now.toLocalDate())) {
            val t = clock(waking, daily = false)
            val d = day ?: now.toLocalDate()
            // "aaj raat 2 baje" is after midnight, so it falls on the next date.
            val at = d.atTime(t).plusDays(if (part == Part.NIGHT && t.hour < 5) 1 else 0)
            return when {
                at.isAfter(now) -> at
                weekday != null -> at.plusDays(7)
                day == null || waking -> at.plusDays(1)
                else -> null
            }
        }
        // Only "5 baje": take the next one that falls in waking hours.
        val h = hour % 12
        val next = listOf(h, h + 12, h + 24, h + 36).map { now.toLocalDate().atStartOfDay().plusHours(it.toLong()).plusMinutes(minute.toLong()) }.filter { it.isAfter(now) }
        return next.firstOrNull { it.hour in 6..23 }
    }

    private val settled get() = sure || part != null || (hour ?: 0) > 12 || hour == 0

    private fun clock(waking: Boolean, daily: Boolean): LocalTime {
        val h = hour ?: return part?.usual ?: USUAL
        val hh = when {
            sure || h > 12 || h == 0 -> h
            part == Part.MORNING -> h
            part == Part.NOON -> if (h in 1..6) h + 12 else h
            part == Part.EVENING -> if (h in 1..11) h + 12 else h
            part == Part.NIGHT -> if (h in 6..11) h + 12 else if (h == 12) 0 else h
            waking -> h % 12
            daily -> if (h in 1..4) h + 12 else h
            else -> if (h in 1..6) h + 12 else h
        }
        return LocalTime.of(hh, minute)
    }

    companion object {
        /** A day without a clock time ("kal bill bharna hai") rings at nine in the morning. */
        val USUAL: LocalTime = LocalTime.of(9, 0)

        private val TODAY = words("आज aaj aj today")
        private val TOMORROW = words("कल kal")
        private val ONLY_TOMORROW = words("tomorrow")
        private val ONLY_YESTERDAY = words("yesterday")
        private val OVERMORROW = words("परसों परसो parso parson")
        private val CLOCK = words("बजे बजकर बज baje bajkar baj oclock o'clock बजें")
        private val PAST_HOUR = words("बजकर bajkar baj बज")
        private val AM = words("am"); private val PM = words("pm")
        private val MINUTE = words("मिनट minute minutes minat min mins")
        private val HOUR = words("घंटे घंटा घंटों घण्टे ghante ghanta ghanto hour hours")
        private val SECOND = words("सेकंड सेकेंड second seconds")
        private val DAY = words("दिन din day days"); private val WEEK = words("हफ्ते हफ़्ते हफ्ता सप्ताह hafte hafta week weeks")
        private val MONTH = words("महीने महीना mahine mahina month months")
        private val LATER = words("बाद baad bad later मे में mein me andar अंदर after")
        private val IN = words("in after within")
        private val BEFORE = words("पहले pehle pahle before")
        private val HALF = words("आधे आधा aadhe aadha half")
        private val EVERY = words("हर har every प्रति each")
        private val DAILY = words("रोज रोज़ रोजाना रोज़ाना roz roj rozana daily everyday प्रतिदिन")
        private val DATE = words("तारीख तारीख़ tarikh tareekh taareekh date")
        private val ORDINAL = words("th st nd rd")
        private val NEXT = words("अगले अगला agle agla next")
        private val AT = words("at by")
        private val PARTS = mapOf(
            Part.MORNING to words("सुबह सवेरे सुबे subah subha savere morning"),
            Part.NOON to words("दोपहर dopahar dopeher dopehar afternoon noon"),
            Part.EVENING to words("शाम shaam sham evening"),
            Part.NIGHT to words("रात raat night tonight"),
        )
        private val WEEKDAYS = mapOf(
            DayOfWeek.MONDAY to words("सोमवार मंडे somvar somwar monday"),
            DayOfWeek.TUESDAY to words("मंगलवार मंगल ट्यूजडे ट्यूसडे mangalvar mangalwar mangal tuesday"),
            DayOfWeek.WEDNESDAY to words("बुधवार वेडनेसडे budhvar budhwar wednesday"),
            DayOfWeek.THURSDAY to words("गुरुवार गुरूवार बृहस्पतिवार वीरवार थर्सडे guruvar guruwar thursday"),
            DayOfWeek.FRIDAY to words("शुक्रवार फ्राइडे shukravar shukrawar friday"),
            DayOfWeek.SATURDAY to words("शनिवार सैटरडे shanivar shaniwar saturday"),
            DayOfWeek.SUNDAY to words("रविवार इतवार संडे ravivar raviwar itvar itwar sunday"),
        )
        private val MONTHS = listOf(
            words("जनवरी january jan janvari"), words("फरवरी फ़रवरी february feb farvari"), words("मार्च march"), words("अप्रैल april"),
            words("मई may"), words("जून june"), words("जुलाई july"), words("अगस्त august"), words("सितंबर सितम्बर september sept"),
            words("अक्टूबर october oct"), words("नवंबर नवम्बर november nov"), words("दिसंबर दिसम्बर december dec"),
        )

        private fun part(k: String) = PARTS.entries.firstOrNull { k in it.value }?.key
        private fun weekday(k: String) = WEEKDAYS.entries.firstOrNull { k in it.value }?.key
        private fun month(k: String) = MONTHS.indexOfFirst { k in it }.takeIf { it >= 0 }?.plus(1)

        fun read(t: List<Tok>): When {
            var w = When()
            val used = HashSet<Int>()
            fun use(r: IntRange) { used.addAll(r) }
            var i = 0
            while (i < t.size) {
                val k = t[i].key
                val next = t.getOrNull(i + 1)?.key
                // har roz / har somvar / har 2 ghante / har subah / har mahine
                if (k in EVERY && next != null) {
                    val n = Numbers.at(t, i + 1)
                    val unitAt = n?.to ?: (i + 1)
                    val unit = t.getOrNull(unitAt)?.key
                    val per = when { unit == null -> 0; unit in MINUTE -> 1; unit in HOUR -> 60; else -> 0 }
                    val days = generateSequence(i + 1) { it + 1 }.takeWhile { t.getOrNull(it)?.key?.let { x -> weekday(x) != null || (x == "or" || x == "and") && t.getOrNull(it + 1)?.key?.let(::weekday) != null } == true }.toList()
                    when {
                        per > 0 -> { w = w.copy(repeat = Repeat(everyMinutes = ((n?.value ?: 1.0) * per).toInt().coerceAtLeast(1))); use(i..unitAt); i = unitAt + 1; continue }
                        days.isNotEmpty() -> { w = w.copy(repeat = Repeat(days.mapNotNull { weekday(t[it].key) }.toSet())); use(i..days.last()); i = days.last() + 1; continue }
                        next in DAY || next in DAILY -> { w = w.copy(repeat = Repeat.DAILY); use(i..i + 1); i += 2; continue }
                        next in MONTH -> { w = w.copy(repeat = Repeat(monthDay = 1)); use(i..i + 1); i += 2; continue }
                        part(next) != null -> { w = w.copy(repeat = Repeat.DAILY, part = part(next)); use(i..i + 1); i += 2; continue }
                    }
                }
                if (k in DAILY) { w = w.copy(repeat = Repeat.DAILY); use(i..i); i++; continue }
                if (k in HALF && next != null && next in HOUR) {
                    val tail = t.getOrNull(i + 2)?.key
                    val headIn = i > 0 && t[i - 1].key in IN
                    if (tail != null && tail in BEFORE) { w = w.copy(leadMinutes = 30); use(i..i + 2); i += 3; continue }
                    if (headIn || tail != null && tail in LATER) {
                        w = w.copy(after = Duration.ofMinutes(30)); if (headIn) use(i - 1..i + 1) else use(i..i + 2)
                        i += if (headIn) 2 else 3; continue
                    }
                }
                // 5:30, 5.30 baje
                if (':' in k || ('.' in k && next != null && (next in CLOCK || next in AM || next in PM))) {
                    val (h, m) = k.split(':', '.').map { it.toIntOrNull() ?: -1 }
                    if (h in 0..23 && m in 0..59) {
                        var e = i
                        var hh = h; var sure = h > 12 || h == 0
                        while (t.getOrNull(e + 1)?.key?.let { it in CLOCK || it in AM || it in PM } == true) {
                            e++
                            if (t[e].key in PM) { hh = h % 12 + 12; sure = true }
                            if (t[e].key in AM) { hh = h % 12; sure = true }
                        }
                        w = w.copy(hour = hh, minute = m, sure = sure); use(i..e); i = e + 1; continue
                    }
                }
                val n = Numbers.at(t, i)
                if (n != null) {
                    val u = t.getOrNull(n.to)?.key
                    val tail = t.getOrNull(n.to + 1)?.key
                    val headIn = i > 0 && t[i - 1].key in IN
                    val ap = u != null && (u in AM || u in PM)
                    val bareAt = i > 0 && t[i - 1].key in AT && !(u != null && u in Numbers.currency) && n.value in 1.0..12.0
                    if (u != null && (u in CLOCK || ap) || bareAt) {
                        val whole = n.value.toInt()
                        var hh = whole
                        var mm = Math.round((n.value - whole) * 60).toInt()
                        if (whole in 0..23) {
                            var e = if (bareAt && !(u != null && (u in CLOCK || ap))) n.to - 1 else n.to
                            var sure = false
                            if (u != null && u in PAST_HOUR) {
                                val m = Numbers.at(t, n.to + 1)
                                if (m != null && t.getOrNull(m.to)?.key?.let { it in MINUTE } == true) { mm = m.value.toInt(); e = m.to }
                            }
                            for (x in e..minOf(e + 1, t.size - 1)) {
                                if (t[x].key in PM) { hh = whole % 12 + 12; sure = true; e = x }
                                if (t[x].key in AM) { hh = whole % 12; sure = true; e = x }
                            }
                            w = w.copy(hour = hh, minute = mm.coerceIn(0, 59), sure = sure)
                            use((if (bareAt) i - 1 else i)..e); i = e + 1; continue
                        }
                    }
                    if (u != null && (u in MINUTE || u in HOUR || u in SECOND) ) {
                        val secs = (n.value * if (u in MINUTE) 60 else if (u in HOUR) 3600 else 1).toLong()
                        if (tail != null && tail in BEFORE) { w = w.copy(leadMinutes = (secs / 60).toInt()); use(i..n.to + 1); i = n.to + 2; continue }
                        if (headIn || tail != null && tail in LATER) {
                            w = w.copy(after = (w.after ?: Duration.ZERO).plusSeconds(secs)); if (headIn) use(i - 1..n.to) else use(i..n.to + 1)
                            i = if (headIn) n.to + 1 else n.to + 2; continue
                        }
                        // "1 ghante 20 minute baad"
                        val m = if (u in HOUR) Numbers.at(t, n.to + 1) else null
                        if (m != null && t.getOrNull(m.to)?.key?.let { it in MINUTE } == true && t.getOrNull(m.to + 1)?.key?.let { it in LATER } == true) {
                            w = w.copy(after = Duration.ofSeconds(secs + (m.value * 60).toLong())); use(i..m.to + 1); i = m.to + 2; continue
                        }
                    }
                    if (u != null && (u in DAY || u in WEEK || u in MONTH) && (headIn || tail != null && tail in LATER)) {
                        val c = n.value.toInt()
                        w = when { u in DAY -> w.copy(plusDays = c); u in WEEK -> w.copy(plusDays = 7 * c); else -> w.copy(plusMonths = c) }
                        if (headIn) use(i - 1..n.to) else use(i..n.to + 1)
                        i = if (headIn) n.to + 1 else n.to + 2; continue
                    }
                    if (n.value in 1.0..31.0 && n.value % 1.0 == 0.0) {
                        var e = n.to
                        if (t.getOrNull(e)?.key?.let { it in ORDINAL } == true) e++
                        val m = t.getOrNull(e)?.key?.let(::month)
                        if (m != null) { w = w.copy(monthDay = n.value.toInt(), month = m); use(i..e); i = e + 1; continue }
                        if (t.getOrNull(e)?.key?.let { it in DATE } == true) {
                            w = if (w.repeat?.monthDay != null) w.copy(repeat = Repeat(monthDay = n.value.toInt())) else w.copy(monthDay = n.value.toInt())
                            use(i..e); i = e + 1; continue
                        }
                    }
                    i = n.to; continue
                }
                val mo = month(k)
                if (mo != null && next != null) {
                    val d = Numbers.at(t, i + 1)
                    if (d != null && d.value in 1.0..31.0 && t.getOrNull(d.to)?.key?.let { it in Numbers.currency } != true) {
                        var e = d.to - 1
                        if (t.getOrNull(d.to)?.key?.let { it in ORDINAL } == true) e++
                        w = w.copy(monthDay = d.value.toInt(), month = mo); use(i..e); i = e + 1; continue
                    }
                }
                if (k in NEXT && next != null && (next in WEEK || next in MONTH)) {
                    w = if (next in WEEK) w.copy(plusDays = 7) else w.copy(plusMonths = 1); use(i..i + 1); i += 2; continue
                }
                when {
                    k in TODAY -> { w = w.copy(today = true); use(i..i) }
                    k in TOMORROW || k in ONLY_TOMORROW -> { w = w.copy(swing = 1); use(i..i) }
                    k in ONLY_YESTERDAY -> { w = w.copy(swing = 1); use(i..i) }
                    k in OVERMORROW -> { w = w.copy(swing = 2); use(i..i) }
                    weekday(k) != null -> { w = w.copy(weekday = weekday(k)); use(i..i) }
                    part(k) != null -> {
                        w = w.copy(part = part(k)); use(i..i)
                        if (k in words("tonight")) w = w.copy(today = true)
                    }
                }
                i++
            }
            // "subah ko", "kal ke liye": the little word belongs to the time, not to the note.
            for (u in used.toList()) t.getOrNull(u + 1)?.let { if (u + 1 !in used && it.key in GLUE) used += u + 1 }
            return w.copy(used = used)
        }

        private val GLUE = words("को ko का ka के ke की ki wala wali वाला वाली वाले तक tak on")
    }
}
