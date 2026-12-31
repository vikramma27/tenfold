package tenfold.app

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import tenfold.core.*
import java.io.File

class Sense(val pos: String, val en: String, val ta: String, val syn: List<String>, val ant: List<String>, /** 3 written by hand, 1 by machine */ val how: Int)
class Line(val sense: Int, val en: String, val ta: String, val src: String, val ref: String)
/** A word as a list shows it. */
class Item(val id: Int, val word: String, val zipf: Double, val act: String, val ta: String, val first: String)
class Entry(val id: Int, val word: String, val zipf: Double, val ipa: String, val say: String, val syl: String, val origin: String, val act: String, val ta: String, val how: Int, val mix: List<String>, val off: Int, val len: Int, val rec: String, val senses: List<Sense>, val lines: List<Line>) {
    val meaning get() = senses.firstOrNull()?.en.orEmpty(); val tamil get() = senses.firstOrNull()?.ta.orEmpty(); /** The shortest Tamil that helps. */ val short get() = ta.ifEmpty { tamil }
}

/** The dictionary, read only. It travels packed inside the app and is laid out once after each version that changed it. */
class Words(private val c: Context) {
    private lateinit var db: SQLiteDatabase; lateinit var core: List<Candidate>; private set; private val cache = android.util.LruCache<String, Entry>(80)
    fun open() { val tag = c.assets.open("words.tag").use { it.readBytes().decodeToString().trim() }; val dir = File(c.noBackupFilesDir, "words"); val f = File(dir, "$tag.db")
        if (!f.exists()) { dir.mkdirs(); val part = File(dir, "part"); c.assets.open("words.db").use { i -> part.outputStream().use { o -> i.copyTo(o, 1 shl 18); o.fd.sync() } }; if (!part.renameTo(f)) error("no room"); dir.listFiles()?.filter { it != f }?.forEach { it.delete() } }
        db = SQLiteDatabase.openDatabase(f.path, null, SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS)
        core = all("SELECT w,z,act,kind,core FROM word WHERE core>0") { Candidate(it.getString(0), it.getDouble(1), it.getString(2), it.getString(3), it.getInt(4) == 1) } }
    private fun <T> all(q: String, vararg a: String, f: (Cursor) -> T): List<T> = db.rawQuery(q, a).use { x -> val out = ArrayList<T>(x.count); while (x.moveToNext()) out += f(x); out }
    private fun list(s: String?) = s.orEmpty().split(", ").filter { it.isNotEmpty() }

    fun entry(word: String): Entry? = cache.get(word) ?: all("SELECT id,w,z,ipa,say,syl,orig,act,ta,how,mix,off,len,rec FROM word WHERE w=?", word) { x -> val id = x.getInt(0)
        Entry(id, x.getString(1), x.getDouble(2), x.getString(3), x.getString(4), x.getString(5), x.getString(6), x.getString(7), x.getString(8), x.getInt(9), x.getString(10).split('|').filter { it.isNotEmpty() }, x.getInt(11), x.getInt(12), x.getString(13),
            all("SELECT pos,en,ta,syn,ant,how FROM sense WHERE word=? ORDER BY n", "$id") { Sense(it.getString(0), it.getString(1), it.getString(2), list(it.getString(3)), list(it.getString(4)), it.getInt(5)) },
            all("SELECT s,en,ta,src,ref FROM line WHERE word=? ORDER BY n", "$id") { Line(it.getInt(0), it.getString(1), it.getString(2), it.getString(3), it.getString(4)) }) }.firstOrNull()?.also { cache.put(word, it) }

    /** The dictionary word behind something found in a text: "plummeted" is plummet. */
    fun base(found: String): String? { val w = found.trim().trim { !it.isLetter() }.lowercase().replace('’', '\''); if (w.isEmpty() || w.length > 40) return null
        fun has(q: String) = all("SELECT w FROM word WHERE w=?", q) { it.getString(0) }.firstOrNull()
        return has(w) ?: has(w.removeSuffix("'s")) ?: all("SELECT w FROM form WHERE f=?", w) { it.getString(0) }.firstOrNull() }
    fun zipf(word: String) = all("SELECT z FROM word WHERE w=?", word) { it.getDouble(0) }.firstOrNull()

    private val row = "SELECT id,w,z,act,ta,(SELECT en FROM sense WHERE word=word.id AND n=0) FROM word"; private fun row(x: Cursor) = Item(x.getInt(0), x.getString(1), x.getDouble(2), x.getString(3), x.getString(4), x.getString(5).orEmpty())
    /** English by its beginning, the exact word first; or Tamil by its beginning. */
    fun search(text: String, most: Int = 80): List<Item> { val t = text.trim().lowercase(); if (t.isEmpty()) return emptyList(); val end = t.dropLast(1) + (t.last() + 1)
        if (t.any { it in '\u0B80'..'\u0BFF' }) return all("$row WHERE id IN (SELECT word FROM tam WHERE t>=? AND t<? LIMIT 400) ORDER BY z DESC LIMIT $most", t, t + '\uFFFF', f = ::row)
        val l = all("$row WHERE w>=? AND w<? ORDER BY (w=?) DESC, z DESC LIMIT $most", t, end, t, f = ::row); val b = base(t); return if (b != null && l.none { it.word == b }) all("$row WHERE w=?", b, f = ::row) + l else l }
    /** Every word in the order of the alphabet, as light as it can be: its number, how common it is, its first letter. */
    class Index(val id: IntArray, val z: FloatArray, val first: CharArray)
    val index: Index by lazy { val l = all("SELECT id,z,substr(w,1,1) FROM word ORDER BY w") { Triple(it.getInt(0), it.getFloat(1), it.getString(2)[0]) }; Index(IntArray(l.size) { l[it].first }, FloatArray(l.size) { l[it].second }, CharArray(l.size) { l[it].third }) }
    fun id(word: String): Int? = all("SELECT id FROM word WHERE w=?", word) { it.getInt(0) }.firstOrNull()
    private val seen = android.util.LruCache<Int, Item>(400)
    fun item(id: Int): Item? = seen.get(id) ?: row(id)?.also { seen.put(id, it) }
    private fun row(id: Int): Item? = all("$row WHERE id=?", "$id", f = ::row).firstOrNull()
    /** How many words a person with this level probably knows. */
    val scale: IntArray by lazy { val h = IntArray(90); for (z in all("SELECT z FROM word") { it.getDouble(0) }) h[(z * 10).toInt().coerceIn(0, 89)]++; h }
    fun reach(at: Double) = scale.indices.sumOf { scale[it] * Level.chance(it / 10.0 + .05, at) }.toInt()
    val size by lazy { scale.sum() }
    /** Words for measuring somebody's level, one near each point asked for. */
    fun probe(z: Double, not: Set<String>): Candidate? = core.filter { it.word !in not && it.word.length in 4..11 }.minByOrNull { kotlin.math.abs(it.zipf - z) + (it.word.hashCode() and 31) / 160.0 }
}
