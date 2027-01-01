package app.ram

import android.content.Context
import android.content.Intent
import app.ram.core.Act
import app.ram.core.Brain
import app.ram.core.Category
import app.ram.core.Say
import app.ram.core.Show
import java.time.LocalDate
import java.time.LocalDateTime

/** Carries out what was understood and words the answer. */
class Doer(private val ctx: Context, private val book: Book, private val prefs: Prefs) {
    private class Undo(val spoken: String, val run: () -> Unit)
    private var last: List<Undo> = emptyList()

    fun run(acts: List<Act>, now: LocalDateTime = LocalDateTime.now()): String {
        val undo = ArrayList<Undo>()
        val said = acts.mapNotNull { act(it, now, undo) }.joinToString(" ")
        if (undo.isNotEmpty()) last = undo
        return said
    }

    private fun act(a: Act, now: LocalDateTime, undo: MutableList<Undo>): String? {
        val today = now.toLocalDate()
        return when (a) {
            is Act.Money -> {
                val id = book.add(Money(0, a.paise, a.out, a.note, a.spoken, a.party, a.category, a.day))
                undo += Undo("${a.spoken} ${Say.rupees(a.paise)}") { book.remove(Book.Table.MONEY, id) }
                Say.saved(a, today)
            }
            is Act.Todo -> {
                val id = book.add(Work(0, a.note, a.spoken, a.due, null))
                undo += Undo(a.spoken) { book.remove(Book.Table.WORK, id) }
                Say.saved(a, today)
            }
            is Act.Done -> {
                val hit = book.pending().map { it to Brain.match(a.keys, it.note) }.filter { it.second >= 0.5 }.maxByOrNull { it.second }?.first
                if (hit != null) {
                    book.finish(hit.id, now)
                    undo += Undo(hit.spoken) { book.finish(hit.id, null) }
                    Say.done(hit.spoken, book.pending().size)
                } else {
                    val id = book.add(Work(0, a.note, a.spoken, null, now))
                    undo += Undo(a.spoken) { book.remove(Book.Table.WORK, id) }
                    Say.logged(a.spoken)
                }
            }
            is Act.Alarm -> {
                val alarm = Alarm(0, a.note, a.spoken, a.at, a.repeat, a.waking, a.lead, true)
                val id = book.add(alarm)
                Alarms.arm(ctx, alarm.copy(id = id))
                undo += Undo(a.spoken.ifEmpty { "अलार्म" }) { Alarms.cancel(ctx, id); book.remove(Book.Table.ALARM, id) }
                Say.saved(a, now)
            }
            is Act.Ask -> answer(a, now)
            is Act.Remove -> remove(a, now)
            is Act.Snooze -> {
                ctx.sendBroadcastToRing(RingService.SNOOZE, a.minutes)
                Say.snoozed(a.minutes)
            }
            Act.Stop -> { ctx.sendBroadcastToRing(RingService.STOP); null }
            Act.Unclear -> Say.UNCLEAR
        }
    }

    private fun Context.sendBroadcastToRing(action: String, minutes: Int = 0) {
        if (RingService.ringing.value != null) startService(Intent(this, RingService::class.java).setAction(action).putExtra("minutes", minutes))
    }

    private fun answer(a: Act.Ask, now: LocalDateTime): String {
        val today = now.toLocalDate()
        return when (a.about) {
            Act.About.SPENT -> {
                val rows = book.money(a.from, a.to).filter { it.out && (a.category == null || it.category == a.category) }
                Say.spent(a, rows.sumOf { it.paise }, byCategory(rows), today)
            }
            Act.About.RECEIVED -> Say.received(a, book.money(a.from, a.to).filter { !it.out && (a.category == null || a.category == Category.INCOME || it.category == a.category) }.sumOf { it.paise }, today)
            Act.About.BALANCE -> book.money(a.from, a.to).let { m -> Say.balance(a, m.filter { !it.out }.sumOf { it.paise }, m.filter { it.out }.sumOf { it.paise }, today) }
            Act.About.TASKS -> Say.tasks(a, tasks(a.from, a.to, a.span == Act.Span.ALL, today), today)
            Act.About.DONE -> Say.finished(a, book.finished(a.from, a.to).map { it.spoken }, today)
            Act.About.ALARMS -> Say.alarms(a, alarms(a.from, a.to), now)
            Act.About.TIME -> Say.time(now)
            Act.About.DAY -> Say.alarms(a, alarms(a.from, a.to), now) + " " + Say.tasks(a, tasks(a.from, a.to, false, today), today) +
                if (!a.from.isAfter(today)) " " + Say.spent(a, book.money(a.from, a.to).filter { it.out }.sumOf { it.paise }, emptyList(), today) else ""
        }
    }

    /** Undated and overdue work counts as today's. */
    private fun tasks(from: LocalDate, to: LocalDate, all: Boolean, today: LocalDate) = book.pending().filter {
        val due = it.due ?: today
        all || !due.isBefore(from) && !due.isAfter(to) || from <= today && today <= to && due.isBefore(today)
    }.map { it.spoken }

    private fun alarms(from: LocalDate, to: LocalDate) = book.alarms().filter { it.at.toLocalDate() in from..to }.map { it.at to it.spoken }

    private fun remove(a: Act.Remove, now: LocalDateTime): String {
        if (a.keys.isEmpty() && a.paise == null && a.time == null) {
            if (a.kind == Act.Kind.ANY) {
                if (last.isEmpty()) return Say.NOTHING_TO_REMOVE
                val what = last.joinToString(" और ") { it.spoken }
                last.forEach { it.run() }
                last = emptyList()
                return Say.removed(what)
            }
        }
        if (a.kind == Act.Kind.MONEY || a.paise != null) {
            val m = book.recentMoney(200).firstOrNull { it.paise == a.paise && (a.keys.isEmpty() || Brain.match(a.keys, it.note) > 0) } ?: return Say.NOTHING_TO_REMOVE
            book.remove(Book.Table.MONEY, m.id)
            return Say.removed("${m.spoken} ${Say.rupees(m.paise)}")
        }
        if (a.kind != Act.Kind.TASK) {
            val at = a.time?.ringAt(now)
            val alarm = book.alarms().filter { x ->
                (at == null || if (a.time?.hour != null) x.at.toLocalTime() == at.toLocalTime() else x.at.toLocalDate() == at.toLocalDate()) &&
                    (a.keys.isEmpty() || Brain.match(a.keys, x.note) >= 0.5)
            }.let { found -> if (a.keys.isEmpty() && at == null && found.size > 1) emptyList() else found }.firstOrNull()
            if (alarm != null) {
                Alarms.cancel(ctx, alarm.id)
                book.remove(Book.Table.ALARM, alarm.id)
                return Say.removed(Say.clock(alarm.at.toLocalTime()) + " " + alarm.spoken.ifEmpty { "अलार्म" })
            }
            if (a.kind == Act.Kind.ALARM && a.keys.isEmpty()) return Say.NOTHING_TO_REMOVE
        }
        val w = book.pending().map { it to Brain.match(a.keys, it.note) }.filter { it.second >= 0.5 }.maxByOrNull { it.second }?.first ?: return Say.NOTHING_TO_REMOVE
        book.remove(Book.Table.WORK, w.id)
        return Say.removed(w.spoken)
    }

    companion object {
        fun byCategory(rows: List<Money>): List<Pair<Category, Long>> =
            rows.groupBy { it.category }.map { (c, m) -> c to m.sumOf { it.paise } }.sortedByDescending { it.second }
    }
}
