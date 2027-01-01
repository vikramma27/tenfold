package tenfold.core

import kotlinx.serialization.Serializable

/** When the app may speak up by itself. Times are minutes after midnight. */
@Serializable data class Rhythm(val on: Boolean = true, val times: Int = 8, val wake: Int = 8 * 60, val sleep: Int = 22 * 60)

/** Finds the moments of a day for the app's own messages, and learns which hours suit the person. */
object Moments {
    /** [hours]: 24 numbers, how often the person came or answered at each hour. [ignored]: messages in a row nobody touched. */
    fun plan(r: Rhythm, hours: List<Int>, ignored: Int): List<Int> {
        if (!r.on || r.times <= 0) return emptyList()
        val end = if (r.sleep > r.wake) r.sleep else r.sleep + 1440; val length = end - r.wake; if (length < 60) return listOf(r.wake % 1440)
        // Nobody answers: fewer messages, but never silence. The last one of the evening always stays.
        val n = (if (ignored >= 12) 1 else if (ignored >= 6) (r.times + 1) / 2 else r.times).coerceAtMost(length / 45).coerceAtLeast(1)
        val evening = end - minOf(75, length / 4); if (n == 1) return listOf(evening % 1440)
        val step = (evening - r.wake - 20).toDouble() / (n - 1)
        return (0 until n - 1).map { i ->
            val plain = r.wake + 20 + (i * step).toInt(); val room = (step * 0.35).toInt()
            // Within its own stretch each message moves to the hour that was answered most.
            val best = (-room..room step 15).maxByOrNull { d -> hours.getOrElse(((plain + d) / 60) % 24) { 0 } * 10 - kotlin.math.abs(d) / 15 } ?: 0
            (plain + best) % 1440
        }.plus(evening % 1440)
    }
}
