package tenfold.core

import kotlin.math.exp
import kotlin.math.ln

/**
 * Guesses which words a person knows from a few answers. Words are measured by how often people write them (the Zipf scale:
 * 7 "the", 4 "gravel", 2 "perfidy"). [at] is the point where the person knows every second word.
 */
object Level {
    private const val SLOPE = 2.4
    const val START = 3.4
    private val GRID = DoubleArray(61) { 1.0 + it * 0.08 }

    fun chance(zipf: Double, at: Double) = 1 / (1 + exp(-SLOPE * (zipf - at)))

    /** The most likely point after these answers: the word's zipf, and what was said. */
    fun estimate(answers: List<Pair<Double, Known>>): Double {
        val log = DoubleArray(GRID.size) { i -> val x = GRID[i] - START; -x * x / 1.6 }
        for ((z, k) in answers) for (i in GRID.indices) {
            val p = chance(z, GRID[i]).coerceIn(0.03, 0.97)
            log[i] += when (k) { Known.KNOWN -> ln(p); Known.NEW -> ln(1 - p); Known.HALF -> ln(4 * p * (1 - p)) / 2 }
        }
        val top = log.max(); var sum = 0.0; var mean = 0.0
        for (i in GRID.indices) { val w = exp(log[i] - top); sum += w; mean += w * GRID[i] }
        return mean / sum
    }

    /** A word that was to be taught was known: the next ones are rarer. The more surprising it is, the further. */
    fun knew(at: Double, zipf: Double) = (at - .08 * (1 - chance(zipf, at))).coerceIn(1.2, 5.5)
    /** A new word did not stay even for minutes: a little more common ones. */
    fun hard(at: Double, zipf: Double) = (at + .06 * chance(zipf, at)).coerceIn(1.2, 5.5)

    /** The app's belief about a word nobody spoke about yet. */
    fun guess(zipf: Double, at: Double): Known = when { zipf >= at + EDGE -> Known.KNOWN; zipf >= at - EDGE -> Known.HALF; else -> Known.NEW }
    /** Four in five on either side. */
    const val EDGE = 0.58
}
