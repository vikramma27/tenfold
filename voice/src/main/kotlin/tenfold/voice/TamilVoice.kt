package tenfold.voice

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.util.Random
import kotlin.math.ceil
import kotlin.math.exp

/** Tamil speech; voices "female" and "male". [dir] holds the "tamil" files of models.json. */
class TamilVoice(dir: File, threads: Int) : TinyVoice(dir, threads, { letters -> TamilText(letters, Tables.lexicon(File(dir, LEXICON)))::normalize }) {
    private companion object { const val LEXICON = "indic_tiny_tts/textnorm/_translit/lexicon/ta.tsv.gz" }
}

/** English as it is spoken in India; voices "female" and "male". [dir] holds the "indian" files of models.json. */
class IndianVoice(dir: File, threads: Int) : TinyVoice(dir, threads, { letters -> { text -> IndianText.normalize(text, letters) } })

/** Indic Tiny TTS: one small model per language, all built alike. [reader] gets the letters a model knows and turns written text into them. */
abstract class TinyVoice internal constructor(dir: File, threads: Int, reader: (Set<Char>) -> (String) -> String) : Voice {
    private val config = Json.parseToJsonElement(File(dir, "config.json").readText()).jsonObject
    override val rate: Int = config.number("sample_rate").toInt()

    private val symbols: Map<Char, Long>
    private val language = config.child("ids").number("language").toLong()
    private val speakers = config.child("ids").child("speakers")
    private val names = config.child("voices")
    private val style = config.child("ids").child("styles").number("read").toLong()
    private val scales = config.child("synthesis").child("length_scale")
    private val steps = config.child("synthesis").number("n_timesteps").toInt()
    private val temperature = config.child("synthesis").number("temperature").toFloat()
    private val pause = (config.child("synthesis").number("sentence_pause_s") * rate).toInt()
    private val mean = config.getValue("mel_stats").jsonArray[0].jsonPrimitive.content.toFloat()
    private val deviation = config.getValue("mel_stats").jsonArray[1].jsonPrimitive.content.toFloat()
    private val stft = config.child("vocoder").child("head").let { InverseStft(it.number("n_fft").toInt(), it.number("hop_length").toInt()) }

    internal val read: (String) -> String
    private val encoder: Graph
    private val decoder: Graph
    private val vocoder: Graph

    init {
        val table = HashMap<Char, Long>()
        config.child("vocab").getValue("symbols").jsonArray.forEachIndexed { i, symbol ->
            val s = symbol.jsonPrimitive.content
            if (s.length == 3 && s.startsWith("c:")) table[s[2]] = i.toLong()
        }
        symbols = table
        read = reader(table.keys)
        encoder = Graph(File(dir, "onnx/text_encoder.onnx"), threads)
        decoder = Graph(File(dir, "onnx/flow_decoder.onnx"), threads)
        vocoder = Graph(File(dir, "onnx/vocoder.onnx"), threads)
    }

    override fun speak(sentence: String, voice: String, speed: Float, stop: () -> Boolean): FloatArray {
        val parts = ArrayList<FloatArray>()
        for (piece in Speech.wrap(read(sentence), LONGEST)) {
            if (piece.none { it.isLetter() }) continue
            // The same words always sound the same.
            val mel = mel(ids(piece), voice, speed, Random(SEED), stop) ?: return FloatArray(0)
            if (mel.frames < 2) continue
            val audio = sound(mel, stop) ?: return FloatArray(0)
            if (parts.isNotEmpty()) parts += FloatArray(pause)
            parts += audio
        }
        return if (stop()) FloatArray(0) else Sound.level(Sound.concat(parts))
    }

    /** One number per letter with the blank 0 around each. */
    internal fun ids(normalized: String): LongArray {
        val out = LongArray(2 * normalized.length + 1)
        for (i in normalized.indices) out[2 * i + 1] = symbols[normalized[i]] ?: 1L
        return out
    }

    /** [BANDS] rows of [frames] numbers. [lengths]: frames per letter before rounding. */
    internal class Mel(val data: FloatArray, val frames: Int, val lengths: FloatArray)

    internal fun mel(ids: LongArray, voice: String, speed: Float, noise: Random, stop: () -> Boolean): Mel? {
        val speaker = names[voice]?.jsonPrimitive?.content ?: names.getValue("female").jsonPrimitive.content
        val scale = (scales.number(speaker) / speed.coerceIn(0.5f, 2f)).toFloat()
        val n = ids.size
        val inputs = mapOf(
            "tokens" to Graph.Longs(ids, 1, n.toLong()),
            "token_lengths" to Graph.Longs(longArrayOf(n.toLong()), 1),
            "language" to Graph.Longs(longArrayOf(language), 1),
            "speaker" to Graph.Longs(longArrayOf(speakers.number(speaker).toLong()), 1),
            "style" to Graph.Longs(longArrayOf(style), 1),
        )
        val encoded = encoder.run(inputs, stop) { Triple(it.floats(0), it.floats(1), it.floats(2)) } ?: return null
        val (means, logs, condition) = encoded

        val lengths = FloatArray(n) { ceil(exp(logs[it])) * scale }
        val ends = FloatArray(n)
        var sum = 0.0
        for (i in 0 until n) {
            sum += lengths[i].toDouble()
            ends[i] = sum.toFloat()
        }
        val frames = maxOf(sum.toFloat(), 1f).toInt()
        val padded = frames + frames % 2
        // Every frame takes the numbers of the letter that is spoken then.
        val mu = FloatArray(BANDS * padded)
        val mask = FloatArray(padded)
        var letter = 0
        for (f in 0 until frames) {
            while (letter < n && ends[letter] <= f) letter++
            if (letter == n) break
            mask[f] = 1f
            for (b in 0 until BANDS) mu[b * padded + f] = means[b * n + letter]
        }

        val x = FloatArray(BANDS * padded) { noise.nextGaussian().toFloat() * temperature }
        val shape = longArrayOf(1, BANDS.toLong(), padded.toLong())
        for (step in 0 until steps) {
            val slope = decoder.run(
                mapOf(
                    "x" to Graph.Floats(x, *shape),
                    "mask" to Graph.Floats(mask, 1, 1, padded.toLong()),
                    "mu" to Graph.Floats(mu, *shape),
                    "t" to Graph.Floats(floatArrayOf(step.toFloat() / steps), 1),
                    "cond" to Graph.Floats(condition, 1, condition.size.toLong()),
                ),
                stop,
            ) { it.floats(0) } ?: return null
            val dt = 1f / steps
            for (i in x.indices) x[i] += dt * slope[i]
        }
        val data = FloatArray(BANDS * frames)
        for (b in 0 until BANDS) for (f in 0 until frames) data[b * frames + f] = x[b * padded + f] * deviation + mean
        return Mel(data, frames, lengths)
    }

    internal fun sound(mel: Mel, stop: () -> Boolean): FloatArray? {
        val input = mapOf("mel" to Graph.Floats(mel.data, 1, BANDS.toLong(), mel.frames.toLong()))
        val (real, imaginary) = vocoder.run(input, stop) { Pair(it.floats(0), it.floats(1)) } ?: return null
        val out = stft.sound(real, imaginary, mel.frames)
        for (i in out.indices) out[i] = out[i].coerceIn(-1f, 1f)
        return out
    }

    override fun close() {
        encoder.close()
        decoder.close()
        vocoder.close()
    }

    private fun JsonObject.child(name: String): JsonObject = getValue(name).jsonObject
    private fun JsonObject.number(name: String): Double = getValue(name).jsonPrimitive.content.toDouble()

    internal companion object {
        const val BANDS = 100
        /** The model takes 2048 numbers, about 1000 letters; short pieces answer sooner. */
        private const val LONGEST = 250
        private const val SEED = 1L
    }
}
