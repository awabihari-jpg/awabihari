package app.ram

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import app.ram.core.Category
import app.ram.core.Repeat
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

data class Money(val id: Long, val paise: Long, val out: Boolean, val note: String, val spoken: String, val party: String?, val category: Category, val day: LocalDate)
data class Work(val id: Long, val note: String, val spoken: String, val due: LocalDate?, val doneAt: LocalDateTime?)
data class Alarm(val id: Long, val note: String, val spoken: String, val at: LocalDateTime, val repeat: Repeat?, val waking: Boolean, val lead: Int, val on: Boolean)

fun LocalDateTime.millis() = atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
fun Long.local(): LocalDateTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(this), ZoneId.systemDefault())

/** Everything Ram has written down. Lives only on this phone. */
class Book(ctx: Context, file: String? = "ram.db") : SQLiteOpenHelper(ctx, file, null, 1) {
    val changes = MutableStateFlow(0)

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE money(id INTEGER PRIMARY KEY AUTOINCREMENT, paise INTEGER NOT NULL, out INTEGER NOT NULL, note TEXT NOT NULL, spoken TEXT NOT NULL, party TEXT, category TEXT NOT NULL, day INTEGER NOT NULL)")
        db.execSQL("CREATE INDEX money_day ON money(day)")
        db.execSQL("CREATE TABLE work(id INTEGER PRIMARY KEY AUTOINCREMENT, note TEXT NOT NULL, spoken TEXT NOT NULL, due INTEGER, done_at INTEGER)")
        db.execSQL("CREATE TABLE alarm(id INTEGER PRIMARY KEY AUTOINCREMENT, note TEXT NOT NULL, spoken TEXT NOT NULL, at INTEGER NOT NULL, repeat TEXT, waking INTEGER NOT NULL, lead INTEGER NOT NULL, is_on INTEGER NOT NULL)")
    }

    override fun onUpgrade(db: SQLiteDatabase, from: Int, to: Int) {}

    private fun changed() { changes.update { it + 1 } }
    private fun <T> rows(sql: String, vararg args: Any, read: Cursor.() -> T): List<T> =
        readableDatabase.rawQuery(sql, args.map { it.toString() }.toTypedArray()).use { c -> List(c.count) { c.moveToNext(); c.read() } }

    // money
    private fun Cursor.money() = Money(getLong(0), getLong(1), getInt(2) == 1, getString(3), getString(4), getString(5), Category.entries.firstOrNull { it.name == getString(6) } ?: Category.OTHER, LocalDate.ofEpochDay(getLong(7)))
    fun add(m: Money): Long = writableDatabase.insertOrThrow("money", null, ContentValues().apply {
        put("paise", m.paise); put("out", m.out); put("note", m.note); put("spoken", m.spoken); put("party", m.party); put("category", m.category.name); put("day", m.day.toEpochDay())
    }).also { changed() }
    fun money(from: LocalDate, to: LocalDate) = rows("SELECT id,paise,out,note,spoken,party,category,day FROM money WHERE day BETWEEN ? AND ? ORDER BY day DESC, id DESC", from.toEpochDay(), to.toEpochDay()) { money() }
    fun recentMoney(n: Int) = rows("SELECT id,paise,out,note,spoken,party,category,day FROM money ORDER BY id DESC LIMIT ?", n) { money() }

    // work
    private fun Cursor.work() = Work(getLong(0), getString(1), getString(2), if (isNull(3)) null else LocalDate.ofEpochDay(getLong(3)), if (isNull(4)) null else getLong(4).local())
    fun add(w: Work): Long = writableDatabase.insertOrThrow("work", null, ContentValues().apply {
        put("note", w.note); put("spoken", w.spoken); put("due", w.due?.toEpochDay()); put("done_at", w.doneAt?.millis())
    }).also { changed() }
    fun pending() = rows("SELECT id,note,spoken,due,done_at FROM work WHERE done_at IS NULL ORDER BY due IS NULL, due, id") { work() }
    fun finished(from: LocalDate, to: LocalDate) = rows("SELECT id,note,spoken,due,done_at FROM work WHERE done_at >= ? AND done_at < ? ORDER BY done_at DESC", from.atStartOfDay().millis(), to.plusDays(1).atStartOfDay().millis()) { work() }
    fun finish(id: Long, at: LocalDateTime?) { writableDatabase.update("work", ContentValues().apply { put("done_at", at?.millis()) }, "id=?", arrayOf("$id")); changed() }

    // alarms
    private fun Cursor.alarm() = Alarm(getLong(0), getString(1), getString(2), getLong(3).local(), Repeat.parse(getString(4)), getInt(5) == 1, getInt(6), getInt(7) == 1)
    fun add(a: Alarm): Long = writableDatabase.insertOrThrow("alarm", null, values(a)).also { changed() }
    fun save(a: Alarm) { writableDatabase.update("alarm", values(a), "id=?", arrayOf("${a.id}")); changed() }
    private fun values(a: Alarm) = ContentValues().apply {
        put("note", a.note); put("spoken", a.spoken); put("at", a.at.millis()); put("repeat", a.repeat?.code()); put("waking", a.waking); put("lead", a.lead); put("is_on", a.on)
    }
    fun alarm(id: Long) = rows("SELECT id,note,spoken,at,repeat,waking,lead,is_on FROM alarm WHERE id=?", id) { alarm() }.firstOrNull()
    fun alarms(onlyOn: Boolean = true) = rows("SELECT id,note,spoken,at,repeat,waking,lead,is_on FROM alarm" + (if (onlyOn) " WHERE is_on=1" else "") + " ORDER BY is_on DESC, at") { alarm() }

    enum class Table { MONEY, WORK, ALARM }
    fun remove(t: Table, id: Long) { writableDatabase.delete(t.name.lowercase(), "id=?", arrayOf("$id")); changed() }
}
