package tenfold.app

import android.content.*
import android.database.sqlite.*
import kotlinx.coroutines.flow.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import tenfold.core.*
import java.time.*

/** Ten words of one day. [done]: those recalled at least once that day. */
@Serializable data class Day(val date: String, val words: List<String>, val done: Set<String> = emptySet()) { val full get() = done.size >= Ten.SIZE; /** Nothing of this day is left to learn. */ val over get() = words.isNotEmpty() && done.size >= words.size }
/** A sentence the person made. */ @Serializable data class Own(val word: String, val text: String, val at: Long)
@Serializable data class Taste(val level: Double = Level.START, val ready: Boolean = false, val calm: Boolean = false, val self: Boolean = true, val hours: List<Int> = List(24) { 0 }, val ignored: Int = 0, val rhythm: Rhythm = Rhythm(), val man: Boolean = false, /** The app asks for each new word to be said. */ val talk: Boolean = true)
@Serializable private class Copy(val kind: String = "tenfold", val version: Int = 1, val marks: List<Mark>, val days: List<Day>, val own: List<Own>, val wishes: List<String>, val taste: Taste)

/** Everything the app knows about the person. It stays on the phone. */
class Diary(c: Context) {
    private val db = object : SQLiteOpenHelper(c, "diary.db", null, 1) {
        override fun onCreate(d: SQLiteDatabase) { d.execSQL("CREATE TABLE mark(word TEXT PRIMARY KEY, v TEXT NOT NULL)"); d.execSQL("CREATE TABLE day(date TEXT PRIMARY KEY, v TEXT NOT NULL)"); d.execSQL("CREATE TABLE own(id INTEGER PRIMARY KEY, v TEXT NOT NULL)"); d.execSQL("CREATE TABLE wish(word TEXT PRIMARY KEY, at INTEGER)") }
        override fun onUpgrade(d: SQLiteDatabase, a: Int, b: Int) {} }
    private val sp = c.getSharedPreferences("taste", 0)
    val marks = MutableStateFlow<Map<String, Mark>>(emptyMap()); val days = MutableStateFlow<Map<String, Day>>(emptyMap()); val own = MutableStateFlow<List<Own>>(emptyList()); /** Words met elsewhere that shall come soon. */ val wishes = MutableStateFlow<List<String>>(emptyList())
    val taste = MutableStateFlow(sp.getString("v", null)?.let { runCatching { json.decodeFromString(Taste.serializer(), it) }.getOrNull() } ?: Taste())
    init { turn = Moments.turn(taste.value.rhythm).toLong() }
    private fun <T> read(q: String, f: (String) -> T): List<T> = db.readableDatabase.rawQuery(q, null).use { x -> val o = ArrayList<T>(); while (x.moveToNext()) runCatching { o += f(x.getString(0)) }; o }
    fun open() { marks.value = read("SELECT v FROM mark") { json.decodeFromString(Mark.serializer(), it) }.associateBy { it.word }; days.value = read("SELECT v FROM day") { json.decodeFromString(Day.serializer(), it) }.associateBy { it.date }; own.value = read("SELECT v FROM own ORDER BY id") { json.decodeFromString(Own.serializer(), it) }; wishes.value = read("SELECT word FROM wish ORDER BY at") { it }; claims() }

    @Synchronized fun set(t: Taste) { taste.value = t; turn = Moments.turn(t.rhythm).toLong(); sp.edit().putString("v", json.encodeToString(Taste.serializer(), t)).apply() }
    @Synchronized fun taste(f: (Taste) -> Taste) = set(f(taste.value))
    @Synchronized fun put(m: Mark) { db.writableDatabase.insertWithOnConflict("mark", null, ContentValues().apply { put("word", m.word); put("v", json.encodeToString(Mark.serializer(), m)) }, SQLiteDatabase.CONFLICT_REPLACE); marks.value = marks.value + (m.word to m) }
    @Synchronized fun put(d: Day) { db.writableDatabase.insertWithOnConflict("day", null, ContentValues().apply { put("date", d.date); put("v", json.encodeToString(Day.serializer(), d)) }, SQLiteDatabase.CONFLICT_REPLACE); days.value = days.value + (d.date to d) }
    @Synchronized fun add(o: Own) { db.writableDatabase.insert("own", null, ContentValues().apply { put("v", json.encodeToString(Own.serializer(), o)) }); own.value = own.value + o }
    @Synchronized fun wish(w: String, on: Boolean = true) { if (on) { if (w in wishes.value) return; db.writableDatabase.insertWithOnConflict("wish", null, ContentValues().apply { put("word", w); put("at", System.currentTimeMillis()) }, SQLiteDatabase.CONFLICT_REPLACE); wishes.value = wishes.value + w } else { db.writableDatabase.delete("wish", "word=?", arrayOf(w)); wishes.value = wishes.value - w } }
    fun mark(w: String) = marks.value[w] ?: Mark(w)
    fun known(w: String, zipf: Double): Known = marks.value[w]?.known ?: Level.guess(zipf, taste.value.level)
    /** What the person says about a word. The same once more changes nothing. */
    @Synchronized fun say(w: String, k: Known) { val m = marks.value[w]; if (m?.known == k && (k != Known.KNOWN || m.asked)) return; put(Memory.say(m ?: Mark(w), k, System.currentTimeMillis())) }
    /** Earlier versions believed "I know this" for ever. */
    private fun claims() { val now = System.currentTimeMillis(); val l = marks.value.values.filter { it.known == Known.KNOWN && !it.asked }; if (l.isEmpty()) return; val d = db.writableDatabase; d.beginTransaction(); try { l.forEach { put(Memory.claim(it, now)) }; d.setTransactionSuccessful() } finally { d.endTransaction() } }
    fun due(now: Long = System.currentTimeMillis()) = marks.value.values.filter { Memory.isDue(it, now) }.sortedBy { Memory.chance(it, now) }

    @Synchronized fun copy(): String = json.encodeToString(Copy.serializer(), Copy(marks = marks.value.values.toList(), days = days.value.values.toList(), own = own.value, wishes = wishes.value, taste = taste.value))
    /** Lays a copy over what is here. False: this is not one of ours, and nothing was touched. */
    @Synchronized fun restore(text: String): Boolean { val k = runCatching { json.decodeFromString(Copy.serializer(), text) }.getOrNull()?.takeIf { it.kind == "tenfold" } ?: return false; val d = db.writableDatabase
        d.beginTransaction(); try { for (t in listOf("mark", "day", "own", "wish")) d.delete(t, null, null); d.setTransactionSuccessful() } finally { d.endTransaction() }; marks.value = emptyMap(); days.value = emptyMap(); own.value = emptyList(); wishes.value = emptyList()
        d.beginTransaction(); try { k.marks.forEach(::put); k.days.forEach(::put); k.own.forEach(::add); k.wishes.forEach { wish(it) }; d.setTransactionSuccessful() } finally { d.endTransaction() }; set(k.taste.copy(ready = true)); claims(); return true }
    @Synchronized fun wipe() { val d = db.writableDatabase; for (t in listOf("mark", "day", "own", "wish")) d.delete(t, null, null); sp.edit().clear().apply(); taste.value = Taste(); turn = 180; open() }
}

/** The day of a person who stays up late ends at three in the morning; for those who are awake then, while they sleep. */
@Volatile private var turn = 180L
fun dayOf(at: Long = System.currentTimeMillis()): LocalDate = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).minusMinutes(turn).toLocalDate()

/** Hands out the ten words of the day and keeps count. */
class Days(private val a: App) {
    private val d get() = a.diary
    val today: Flow<Day?> get() = d.days.map { it["${dayOf()}"] }
    @Synchronized fun today(): Day { val date = dayOf(); d.days.value["$date"]?.let { return it }; val w = pick(Ten.SIZE, date.toEpochDay(), emptyMap()); return Day("$date", w).also { d.put(it); w.forEach { x -> d.wish(x, false) } } }
    private fun taken() = d.marks.value.values.filter { it.met > 0 || it.known == Known.KNOWN }.map { it.word }.toSet() + d.days.value["${dayOf()}"]?.words.orEmpty()
    /** Handed out on the last days and never opened: they come again first, after the wishes. */
    private fun missed() = d.days.value.values.sortedByDescending { it.date }.take(7).flatMap { it.words }.filter { d.mark(it).met == 0L && d.mark(it).known != Known.KNOWN }.distinct()
    private fun pick(n: Int, seed: Long, acts: Map<String, Int>): List<String> { val by = a.words.core.associateBy { it.word }; val wanted = (d.wishes.value + missed()).distinct().mapNotNull { w -> by[w] ?: a.words.zipf(w)?.let { Candidate(w, it, "", "", false) } }; return Ten.pick(a.words.core, d.taste.value.level, taken(), wanted, n, seed, acts, d.marks.value.values.filter { it.met == 0L }.associate { it.word to it.known }).map { it.word } }
    /** As it was before the last "I knew this", to take that back. */ private var before: Triple<String, Double, Mark?>? = null
    /** Knew it already: it does not count, another one takes its place. Null when the dictionary has run out. */
    @Synchronized fun swap(w: String): String? { before = Triple(w, d.taste.value.level, d.marks.value[w]); d.say(w, Known.KNOWN); d.taste { it.copy(level = Level.knew(it.level, a.words.zipf(w) ?: it.level)) }; val t = today(); val i = t.words.indexOf(w); if (i < 0) return null; val acts = t.words.filter { it != w }.mapNotNull { x -> a.words.core.firstOrNull { it.word == x }?.act }.groupingBy { it }.eachCount()
        val n = pick(1, System.nanoTime(), acts).firstOrNull() ?: return null; d.wish(n, false); d.put(t.copy(words = t.words.toMutableList().also { it[i] = n }, done = t.done - w)); return n }
    /** It was not known after all: the word takes its old place again. */
    @Synchronized fun back(old: String, new: String?) { val b = before?.takeIf { it.first == old }; before = null; if (b != null) { d.put(b.third ?: Mark(old)); d.taste { it.copy(level = b.second) } } else d.say(old, Known.NEW); val t = today(); val i = if (new == null) t.words.indexOf(old) else t.words.indexOf(new); if (i >= 0 && old !in t.words) d.put(t.copy(words = t.words.toMutableList().also { it[i] = old })) }
    /** Ten were not enough. */
    @Synchronized fun more(n: Int = 3): Int { val t = today(); val acts = t.words.mapNotNull { x -> a.words.core.firstOrNull { it.word == x }?.act }.groupingBy { it }.eachCount(); val l = pick(n, System.nanoTime(), acts).filter { it !in t.words }; l.forEach { d.wish(it, false) }; d.put(t.copy(words = t.words + l)); return l.size }
    @Synchronized fun meet(w: String) { d.put(Memory.meet(d.mark(w), System.currentTimeMillis())); a.changed() }
    @Synchronized fun answer(w: String, g: Grade) { val now = System.currentTimeMillis(); val m = d.mark(w); if (g == Grade.FORGOT && !m.asked && d.days.value["${dayOf()}"]?.words?.contains(w) == true) d.taste { it.copy(level = Level.hard(it.level, a.words.zipf(w) ?: 0.0)) }; d.put(Memory.answer(Memory.meet(m, now), g, now)); val t = today().let { t -> if (w in t.words) t else d.days.value["${dayOf().minusDays(1)}"] ?: t }; if (g != Grade.FORGOT && w in t.words && w !in t.done) d.put(t.copy(done = t.done + w)); a.changed() }
}

/** What happens next in a sitting. */
sealed interface Step { val word: String }
data class Meet(override val word: String) : Step
enum class Kind { WORD, GAP, SOUND, TAMIL, SPELL, SPEAK }
data class Ask(override val word: String, val kind: Kind, val again: Boolean = false) : Step

/** One sitting: words that fade first, then the new ones, each asked again after a few others. */
class Sitting(private val a: App, words: List<String>? = null) { val only = words != null
    private val steps = ArrayDeque<Step>(); private var n = 0; var total = 0; private set; var past = 0; private set; val date = dayOf(); private val born = System.currentTimeMillis(); val won = ArrayList<String>()
    init { val t = a.days.today(); val m = a.diary.marks.value
        if (words != null) words.forEach { steps += Ask(it, kind(it)) } else {
            val (met, fresh) = t.words.filter { it !in t.done }.partition { (m[it]?.met ?: 0) > 0 }
            for (x in Course.plan(a.diary.due().map { it.word }.filter { it !in t.words }, met, fresh)) steps += if (x.teach) Meet(x.word) else Ask(x.word, kind(x.word)) }
        total = steps.size }
    private fun kind(w: String): Kind { val m = a.diary.mark(w); val e = a.words.entry(w); val i = n++; val easy = listOf(Kind.WORD, Kind.GAP, Kind.SOUND, Kind.TAMIL); val hard = listOf(Kind.SPELL, Kind.GAP, Kind.SPEAK, Kind.TAMIL, Kind.SOUND); val l = if (m.stability > 2 && m.tried) hard else easy
        for (k in 0..4) { val q = l[(i + k) % l.size]; if (when (q) { Kind.GAP -> e != null && gap(e) != null; Kind.TAMIL -> !e?.short.isNullOrEmpty(); Kind.SPEAK -> a.ear.ready.value; Kind.SOUND -> e != null && a.sounds.can(e); Kind.SPELL -> w.length in 3..12 && ' ' !in w; else -> true }) return q }; return Kind.WORD }
    /** Something was learnt elsewhere in the meantime, or the day is over. */
    fun stale(): Boolean { if (date != dayOf()) return true; val m = a.diary.marks.value; val t = a.days.today(); return steps.any { it is Meet && ((m[it.word]?.met ?: 0) > 0 || it.word !in t.words) || /* Answered in a message meanwhile. */ it is Ask && !it.again && m[it.word]?.let { x -> x.tried && x.last > born && x.due > System.currentTimeMillis() } == true } }
    val now: Step? get() = steps.firstOrNull(); val left get() = steps.size
    fun next() { if (steps.isNotEmpty()) { steps.removeFirst(); past++ } }
    /** A word that was known already makes room for another. */
    fun swap(new: String?) { val w = now?.word ?: return; val rest = steps.filter { it.word != w }; steps.clear(); if (new != null) { steps += Meet(new); steps += rest.take(2); steps += Ask(new, kind(new)); steps += rest.drop(2) } else steps += rest; total = past + steps.size }
    fun answered(ok: Boolean) { val q = now as? Ask ?: return; if (ok) won += q.word; next(); if (!ok) { val k = kind(q.word).let { if (it == Kind.SPEAK || it == Kind.SPELL) Kind.WORD else it }; steps.add(minOf(3, steps.size), Ask(q.word, k, true)); total = past + steps.size } }
    companion object {
    /** Wrong answers that are near, but not right. */
    fun others(a: App, e: Entry, count: Int = 3): List<Entry> { val pool = e.mix.shuffled() + a.words.core.asSequence().filter { it.word !in e.mix && kotlin.math.abs(it.zipf - e.zipf) < .5 }.shuffled().take(12).map { it.word }; val syn = e.senses.flatMap { it.syn }.toSet(); return pool.asSequence().filter { it != e.word && it !in syn }.distinct().mapNotNull(a.words::entry).filter { it.short.isNotEmpty() && it.ta != e.ta }.take(count).toList() }
 /** The sentence around the word: before, the word as it stands there, after. */
        fun gap(e: Entry): Triple<String, String, String>? { for (l in e.lines) { val r = Regex("(?i)\\b${Regex.escape(e.word.dropLast(if (e.word.length > 4 && e.word.last() in "ey") 1 else 0))}\\w{0,5}\\b").findAll(l.en).toList(); if (r.size == 1) return Triple(l.en.substring(0, r[0].range.first), r[0].value, l.en.substring(r[0].range.last + 1)) }; return null } }
}
