package tenfold.core

import kotlin.math.abs
import kotlin.random.Random

/** A word that could be taught: how common it is and how it performs. */
class Candidate(val word: String, val zipf: Double, val act: String, val kind: String, val hand: Boolean)

/** Picks the ten words of a day. */
object Ten {
    const val SIZE = 10

    /**
     * [count] words the person most likely does not know yet, but could use soon: a little beyond their level, no two days alike,
     * and not three words in a row that perform the same way. [wanted] (words the person met elsewhere) go first, but leave room for others.
     */
    fun pick(all: List<Candidate>, at: Double, taken: Set<String>, wanted: List<Candidate>, count: Int, seed: Long, acts: Map<String, Int> = emptyMap(), /** What the person said about words that were not taught yet. */ said: Map<String, Known> = emptyMap()): List<Candidate> {
        val out = ArrayList<Candidate>(); val used = HashMap(acts)
        fun take(c: Candidate) { out += c; used.merge(c.act, 1, Int::plus) }
        wanted.filter { it.word !in taken }.distinctBy { it.word }.take(if (count > 3) count * 2 / 5 else count).forEach(::take)
        val r = Random(seed); val aim = at - 0.45
        val pool = all.filter { it.word !in taken && out.none { o -> o.word == it.word } }.map { c ->
            c to (abs(c.zipf - aim) * (if (c.zipf > aim) 1.5 else 1.0) - (if (c.hand) 0.55 else 0.0) - (when (said[c.word]) { Known.HALF -> .9; Known.NEW -> .5; else -> .0 }) + r.nextDouble() * 0.5)
        }.sortedBy { it.second }.map { it.first }.toMutableList()
        while (out.size < count && pool.isNotEmpty()) {
            val i = pool.take(60).indexOfFirst { (used[it.act] ?: 0) < 2 && out.count { o -> o.kind == it.kind } < count * 0.6 + 1 }.coerceAtLeast(0)
            take(pool.removeAt(i))
        }
        return out
    }
}
