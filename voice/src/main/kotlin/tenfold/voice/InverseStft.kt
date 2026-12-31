package tenfold.voice

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Spectrum to sound: periodic Hann window, frames centred on their time, [size] a power of two and [hop] a quarter of it or less. */
internal class InverseStft(private val size: Int, private val hop: Int) {
    private val half = size / 2
    private val window = DoubleArray(size) { 0.5 - 0.5 * cos(2 * PI * it / size) }
    private val cosines = DoubleArray(half) { cos(2 * PI * it / size) }
    private val sines = DoubleArray(half) { sin(2 * PI * it / size) }
    private val reversed = IntArray(size).also { table ->
        for (i in 1 until size) table[i] = (table[i shr 1] shr 1) or (if (i and 1 == 1) half else 0)
    }
    private val re = DoubleArray(size)
    private val im = DoubleArray(size)

    /** [real] and [imaginary] hold size/2+1 rows of [frames] numbers. */
    fun sound(real: FloatArray, imaginary: FloatArray, frames: Int): FloatArray {
        val total = size + hop * (frames - 1)
        val sum = DoubleArray(total)
        val weight = DoubleArray(total)
        var t = 0
        while (t < frames) {
            // Two real frames share one complex transform: the first ends in re, the second in im.
            val pair = t + 1 < frames
            for (k in 0..half) {
                val edge = k == 0 || k == half
                val a = k * frames + t
                val ar = real[a].toDouble()
                val ai = if (edge) 0.0 else imaginary[a].toDouble()
                val br = if (pair) real[a + 1].toDouble() else 0.0
                val bi = if (pair && !edge) imaginary[a + 1].toDouble() else 0.0
                re[k] = ar - bi
                im[k] = ai + br
                if (!edge) {
                    re[size - k] = ar + bi
                    im[size - k] = br - ai
                }
            }
            transform()
            add(re, sum, weight, t * hop)
            if (pair) add(im, sum, weight, (t + 1) * hop)
            t += 2
        }
        return FloatArray(total - size) { i ->
            val w = weight[i + half]
            if (w < 1e-11) 0f else (sum[i + half] / w).toFloat()
        }
    }

    private fun add(frame: DoubleArray, sum: DoubleArray, weight: DoubleArray, at: Int) {
        for (i in 0 until size) {
            val w = window[i]
            sum[at + i] += frame[i] * w / size
            weight[at + i] += w * w
        }
    }

    /** Inverse Fourier transform of re and im in place, without the division by size. */
    private fun transform() {
        for (i in 0 until size) {
            val j = reversed[i]
            if (j > i) {
                val r = re[i]; re[i] = re[j]; re[j] = r
                val m = im[i]; im[i] = im[j]; im[j] = m
            }
        }
        var length = 2
        while (length <= size) {
            val middle = length / 2
            val step = size / length
            var start = 0
            while (start < size) {
                for (k in 0 until middle) {
                    val c = cosines[k * step]
                    val s = sines[k * step]
                    val p = start + k
                    val q = p + middle
                    val r = re[q] * c - im[q] * s
                    val m = re[q] * s + im[q] * c
                    re[q] = re[p] - r
                    im[q] = im[p] - m
                    re[p] += r
                    im[p] += m
                }
                start += length
            }
            length *= 2
        }
    }
}
