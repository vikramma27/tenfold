package tenfold.core

import kotlinx.serialization.Serializable
import kotlin.math.exp
import kotlin.math.pow

/** What a person says, or the app believes, about a word. */
enum class Known { NEW, HALF, KNOWN }

/** How a recall went. */
enum class Grade { FORGOT, HARD, GOOD, EASY }

/**
 * What the app remembers about one word of one person. Times are milliseconds since 1970.
 * [stability]: days after which the chance to recall it has dropped to nine in ten. 0: met, never asked.
 */
@Serializable data class Mark(
    val word: String, val known: Known = Known.NEW, val met: Long = 0, val last: Long = 0, val due: Long = 0,
    val stability: Double = 0.0, val difficulty: Double = 5.0, val right: Int = 0, val wrong: Int = 0,
) {
    val asked get() = stability > 0
    val learning get() = met > 0
    /** Really recalled or missed at least once, not only said to be known. */ val tried get() = right + wrong > 0
}

/** When to bring a word back: just before it would be forgotten. The formulas and numbers are those of FSRS 4.5 (open-spaced-repetition, MIT). */
object Memory {
    const val DAY = 86_400_000L
    private val W = doubleArrayOf(0.4872, 1.4003, 3.7145, 13.8206, 5.1618, 1.2298, 0.8975, 0.031, 1.6474, 0.1367, 1.0461, 2.1072, 0.0793, 0.3246, 1.587, 0.2272, 2.8755)
    private const val FACTOR = 19.0 / 81
    /** From three weeks on a word counts as known. */
    const val KNOWN_AFTER = 21.0

    /** The chance to recall the word now, 0 to 1. */
    fun chance(m: Mark, now: Long): Double {
        if (m.known == Known.KNOWN && !m.asked) return 1.0
        if (!m.asked) return if (m.met == 0L) 0.0 else (1 + FACTOR * days(m.met, now) / 0.4).pow(-0.5)
        return (1 + FACTOR * days(m.last, now) / m.stability).pow(-0.5)
    }

    private fun days(from: Long, now: Long) = ((now - from).coerceAtLeast(0)).toDouble() / DAY

    fun meet(m: Mark, now: Long): Mark = if (m.met > 0) m else m.copy(met = now, last = now, due = now + 10 * 60_000, known = if (m.known == Known.KNOWN) Known.HALF else m.known)

    /** "I know this": believed, and looked at once more after two weeks or so. Not all on the same day. */
    fun claim(m: Mark, now: Long): Mark { val s = maxOf(m.stability, 12.0 + Math.floorMod(m.word.hashCode(), 9)); return m.copy(known = Known.KNOWN, met = if (m.met == 0L) now else m.met, last = now, stability = s, due = now + (s * DAY).toLong()) }

    /** What the person says about a word counts at once, also for when it comes back. */
    fun say(m: Mark, k: Known, now: Long): Mark = when {
        k == Known.KNOWN -> claim(m, now)
        // Only said to be known until now: as if it had never been.
        !m.tried && m.asked -> Mark(m.word, k)
        !m.tried -> m.copy(known = k)
        k == Known.NEW -> m.copy(known = k, stability = minOf(m.stability, 0.5), due = now)
        else -> m.copy(known = k, stability = minOf(m.stability, 3.0), due = minOf(m.due, now + DAY / 2))
    }

    /** Time to bring it back. A clock that was set back must not hide a word for months. */
    fun isDue(m: Mark, now: Long) = m.met > 0 && (m.due <= now || m.last > now + DAY) && !(m.known == Known.KNOWN && !m.asked)

    /** The mark after an answer. */
    fun answer(m: Mark, g: Grade, now: Long): Mark {
        // Missed again a moment after it was missed: one gap in the memory, not two.
        if (g == Grade.FORGOT && m.asked && m.wrong > 0 && m.due - m.last <= 10 * 60_000L && now - m.last in 0..30 * 60_000L) return m.copy(last = now, due = now + 10 * 60_000L)
        val n = g.ordinal + 1
        val s: Double; val d: Double
        if (!m.asked) { s = W[g.ordinal]; d = first(n) } else {
            val r = chance(m, now)
            d = (W[7] * first(4) + (1 - W[7]) * (m.difficulty - W[6] * (n - 3))).coerceIn(1.0, 10.0)
            s = if (g == Grade.FORGOT) minOf(m.stability, W[11] * m.difficulty.pow(-W[12]) * ((m.stability + 1).pow(W[13]) - 1) * exp(W[14] * (1 - r)))
            else m.stability * (1 + exp(W[8]) * (11 - m.difficulty) * m.stability.pow(-W[9]) * (exp(W[10] * (1 - r)) - 1) * (if (g == Grade.HARD) W[15] else 1.0) * (if (g == Grade.EASY) W[16] else 1.0))
        }
        val safe = s.coerceIn(0.1, 3650.0)
        // A forgotten word comes back within the same sitting or soon after; the others when nine in ten is reached.
        val wait = if (g == Grade.FORGOT) 10 * 60_000L else (safe.coerceAtLeast(0.35) * DAY).toLong()
        val known = when { g == Grade.FORGOT && m.known == Known.KNOWN -> Known.HALF; g != Grade.FORGOT && safe >= KNOWN_AFTER -> Known.KNOWN; m.known == Known.NEW && g != Grade.FORGOT -> Known.HALF; else -> m.known }
        return m.copy(met = if (m.met == 0L) now else m.met, last = now, due = now + wait, stability = safe, difficulty = d, known = known, right = m.right + if (g == Grade.FORGOT) 0 else 1, wrong = m.wrong + if (g == Grade.FORGOT) 1 else 0)
    }

    private fun first(n: Int) = (W[4] - (n - 3) * W[5]).coerceIn(1.0, 10.0)
}
