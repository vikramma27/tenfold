package tenfold.core

/** Compares what was heard with what should have been said, by sound and not by spelling. */
object Heard {
    class Result(/** 0 to 1 */ val share: Double, /** For each letter of the word: was it there? */ val letters: BooleanArray, val best: String) { val good get() = share >= 0.78 }

    /** [heard] may hold several words; the stretch that is closest to [word] counts. */
    fun compare(word: String, heard: String): Result {
        val words = heard.lowercase().replace(Regex("[^a-z' ]"), " ").split(' ').filter { it.isNotEmpty() }
        var best = Result(0.0, BooleanArray(word.length), "")
        for (i in words.indices) for (n in 1..3) if (i + n <= words.size) { val r = one(word, words.subList(i, i + n).joinToString(""), words.subList(i, i + n).joinToString(" ")); if (r.share > best.share) best = r }
        return best
    }

    private class Key(val sound: Char, val at: Int, val to: Int)
    private val PAIRS = listOf("tion" to "Sn", "sion" to "Sn", "cious" to "Ss", "tious" to "Ss", "ough" to "o", "augh" to "o", "eigh" to "a", "igh" to "i", "tch" to "C", "sch" to "sk", "ch" to "C", "sh" to "S", "ph" to "f", "gh" to "", "th" to "T", "ck" to "k", "qu" to "kw", "wh" to "w", "wr" to "r", "kn" to "n", "gn" to "n", "mb" to "m", "dge" to "j", "ce" to "s", "ci" to "si", "cy" to "si", "ge" to "j", "gi" to "ji", "gy" to "ji", "x" to "ks", "c" to "k", "q" to "k", "z" to "s", "v" to "v", "y" to "i", "ee" to "i", "ea" to "i", "oo" to "u", "ou" to "u", "ow" to "o", "oa" to "o", "ai" to "a", "ay" to "a", "ie" to "i", "ei" to "i", "au" to "o", "aw" to "o", "ew" to "u", "ue" to "u")
    private fun keys(w: String): List<Key> {
        val out = ArrayList<Key>(); var i = 0
        while (i < w.length) {
            val p = PAIRS.firstOrNull { w.startsWith(it.first, i) }; val from = i
            if (p != null && !(i > 0 && p.first == "y" && i == w.length)) { i += p.first.length; p.second.forEach { add(out, it, from, i) } }
            else { i++; val c = w[from]; if (!(c == 'e' && i == w.length && out.size > 1) && c.isLetter()) add(out, c, from, i) }
        }
        return out
    }
    private fun add(l: ArrayList<Key>, c: Char, a: Int, b: Int) { if (l.lastOrNull()?.sound != c) l += Key(c, a, b) else l[l.size - 1] = Key(c, l.last().at, b) }
    private const val VOWELS = "aeiou"
    private val NEAR = setOf("sT", "Tt", "td", "bp", "gk", "fv", "SC", "Cj", "Sj", "Ss", "sj", "mn", "vw", "dT")
    private fun cost(a: Char, b: Char): Double = when { a == b -> 0.0; a in VOWELS && b in VOWELS -> 0.35; "$a$b" in NEAR || "$b$a" in NEAR -> 0.4; else -> 1.0 }

    private fun one(word: String, said: String, shown: String): Result {
        val a = keys(word); val b = keys(said); if (a.isEmpty()) return Result(0.0, BooleanArray(word.length), shown)
        fun gap(k: Key) = if (k.sound in VOWELS) 0.5 else 1.0
        val d = Array(a.size + 1) { DoubleArray(b.size + 1) }
        for (i in 1..a.size) d[i][0] = d[i - 1][0] + gap(a[i - 1])
        for (j in 1..b.size) d[0][j] = d[0][j - 1] + gap(b[j - 1])
        for (i in 1..a.size) for (j in 1..b.size) d[i][j] = minOf(d[i - 1][j - 1] + cost(a[i - 1].sound, b[j - 1].sound), d[i - 1][j] + gap(a[i - 1]), d[i][j - 1] + gap(b[j - 1]))
        val ok = BooleanArray(word.length); var i = a.size; var j = b.size
        while (i > 0) {
            if (j > 0 && d[i][j] == d[i - 1][j - 1] + cost(a[i - 1].sound, b[j - 1].sound)) { if (cost(a[i - 1].sound, b[j - 1].sound) < 0.5) for (k in a[i - 1].at until a[i - 1].to) ok[k] = true; i--; j-- }
            else if (d[i][j] == d[i - 1][j] + gap(a[i - 1])) i-- else j--
        }
        if (ok.isNotEmpty() && word.last() == 'e' && ok.size > 1 && ok[ok.size - 2]) ok[ok.size - 1] = true
        return Result((1 - d[a.size][b.size] / maxOf(a.sumOf(::gap), b.sumOf(::gap))).coerceIn(0.0, 1.0), ok, shown)
    }
}
