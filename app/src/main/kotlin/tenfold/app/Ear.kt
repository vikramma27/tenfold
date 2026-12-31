package tenfold.app

import android.annotation.SuppressLint
import android.media.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.serialization.json.*
import tenfold.core.json
import java.io.File
import kotlin.math.sqrt

/** Hears a word: TinyASR on the phone. The sound is never stored and never leaves. */
class Ear(private val a: App) {
    val ready = MutableStateFlow(false); /** How loud it is right now, 0 to 1. */ val level = MutableStateFlow(0f); private var model = 0L; private val line = Dispatchers.Default.limitedParallelism(1)
    fun look() { ready.value = a.packs.has(Pack.EAR) && lib }
    fun close() { ready.value = false; a.scope.launch(line) { if (model != 0L) { close(model); model = 0 } } }

    /** Listens until the person stops speaking, at most [most] seconds. Null: nothing was said, or the microphone is taken. */
    @SuppressLint("MissingPermission") suspend fun listen(most: Int = 5): FloatArray? = withContext(Dispatchers.IO) { a.sounds.stop(); val rate = 16_000; val min = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT); if (min <= 0) return@withContext null
        val r = try { AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(min, 6400)) } catch (e: Exception) { return@withContext null }
        try { if (r.state != AudioRecord.STATE_INITIALIZED) return@withContext null; r.startRecording(); val out = FloatArray(rate * most); val b = ShortArray(800); var n = 0; var floor = .01f; var spoke = 0; var quiet = 0
            while (n < out.size) { ensureActive(); val k = r.read(b, 0, minOf(b.size, out.size - n)); if (k <= 0) break; var s = 0f; for (i in 0 until k) { val v = b[i] / 32768f; out[n + i] = v; s += v * v }; n += k; val loud = sqrt(s / k); level.value = (loud * 9).coerceIn(0f, 1f)
                if (n < 4800) floor = maxOf(.004f, minOf(floor, loud)); if (loud > maxOf(.014f, floor * 3)) { spoke++; quiet = 0 } else if (spoke > 2) { quiet++; if (quiet > 15) break } }
            if (spoke < 2) null else out.copyOf(n) } catch (e: CancellationException) { throw e } catch (e: Exception) { null } finally { level.value = 0f; runCatching { r.stop() }; r.release() } }
    suspend fun understand(pcm: FloatArray): String = withContext(line) { if (!ready.value) return@withContext ""; if (model == 0L) { val d = a.packs.dir(Pack.EAR); model = open(File(d, "en.tzf").path, File(d, "vad.onnx").path, 2) }; if (model == 0L) return@withContext ""
        // One short word is over before the listener has woken up. Then it gets the word again, three times in a row, and any of the three counts.
        read(line(pcm, 1)).ifEmpty { read(line(pcm, 3)) } }
    /** Evenly loud, with a little silence on both sides, or the first sound is lost. */
    private fun line(pcm: FloatArray, times: Int): FloatArray { var top = .02f; for (v in pcm) top = maxOf(top, kotlin.math.abs(v)); val k = minOf(.7f / top, 12f); val gap = 3_200; val x = FloatArray(16_000 + (pcm.size + gap) * times); repeat(times) { t -> val at = 8_000 + t * (pcm.size + gap); for (i in pcm.indices) x[at + i] = pcm[i] * k }; return x }
    private fun read(x: FloatArray): String = hear(model, x).orEmpty().lineSequence().filter { it.startsWith("[") }.flatMap { l -> runCatching { json.parseToJsonElement(l).jsonArray.map { it.jsonObject["text"]?.jsonPrimitive?.content.orEmpty() } }.getOrDefault(emptyList()) }.joinToString(" ").trim()
    companion object { private val lib = runCatching { System.loadLibrary("ear") }.isSuccess
        @JvmStatic private external fun open(asr: String, vad: String, threads: Int): Long; @JvmStatic private external fun hear(model: Long, pcm: FloatArray): String?; @JvmStatic private external fun close(model: Long) }
}
