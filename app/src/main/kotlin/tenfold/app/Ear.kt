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
    val ready = MutableStateFlow(false); /** How loud it is right now, 0 to 1. */ val level = MutableStateFlow(0f); /** How often in a row nobody answered when the app listened by itself. */ var shy = 0; /** The microphone or the listener itself failed: that is not the fault of the person. */ var broken = false; private set; private var model = 0L; private val line = Dispatchers.Default.limitedParallelism(1)
    /** Instead of the microphone, for the tests. */ internal var fake: (suspend () -> FloatArray?)? = null
    fun look() { ready.value = a.packs.has(Pack.EAR) && lib }
    fun close() { ready.value = false; a.scope.launch(line) { if (model != 0L) { close(model); model = 0 } } }

    /** Listens until the person stops speaking, at most [most] seconds. Null: nothing was said, or the microphone is taken. */
    @SuppressLint("MissingPermission") suspend fun listen(most: Int = 7): FloatArray? = withContext(Dispatchers.IO) { broken = false; fake?.let { delay(900); return@withContext it() }; val rate = 16_000; val min = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT); if (min <= 0) { broken = true; return@withContext null }
        val r = try { AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(min, 6400)) } catch (e: Exception) { broken = true; return@withContext null }
        try { if (r.state != AudioRecord.STATE_INITIALIZED) { broken = true; return@withContext null }; r.startRecording(); val out = FloatArray(rate * most); val b = ShortArray(800); var n = 0; var floor = .02f; var spoke = 0; var quiet = 0; var top = 0f
            while (n < out.size) { ensureActive(); val k = r.read(b, 0, minOf(b.size, out.size - n)); if (k <= 0) { broken = n == 0; break }; var s = 0f; for (i in 0 until k) { val v = b[i] / 32768f; out[n + i] = v; s += v * v }; n += k; val loud = sqrt(s / k); level.value = (loud * 9).coerceIn(0f, 1f)
                top = maxOf(top, loud)
                // How quiet the room is, followed all the time: somebody may begin at once, and phones differ a lot in how loud they record.
                floor = if (loud < floor) maxOf(.0015f, loud) else minOf(.03f, floor * 1.01f); if (loud > maxOf(.006f, floor * 3)) { spoke++; quiet = 0 } else if (spoke > 2) { quiet++; if (quiet > 14) break } }
            if (spoke < 2 && top < .012f) null else out.copyOf(n) } catch (e: CancellationException) { throw e } catch (e: Exception) { broken = true; null } finally { level.value = 0f; runCatching { r.stop() }; r.release() } }
    /** [hint]: the word to lean towards, to tell "said, but not clearly" from "said something else". */
    suspend fun understand(pcm: FloatArray, hint: String? = null): String = withContext(line) { if (!ready.value) return@withContext ""; if (model == 0L) { val d = a.packs.dir(Pack.EAR); model = open(File(d, "en.tzf").path, File(d, "vad.onnx").path, 2) }; if (model == 0L) { broken = true; return@withContext "" }
        // One short word is over before the listener has woken up. Then it gets the word again, three times in a row, and any of the three counts.
        read(line(pcm, 1), hint).ifEmpty { read(line(pcm, 3), hint) } }
    /** Evenly loud, with a little silence on both sides, or the first sound is lost. */
    private fun line(pcm: FloatArray, times: Int): FloatArray { var top = .02f; for (v in pcm) top = maxOf(top, kotlin.math.abs(v)); val k = minOf(.7f / top, 12f); val gap = 3_200; val x = FloatArray(16_000 + (pcm.size + gap) * times); repeat(times) { t -> val at = 8_000 + t * (pcm.size + gap); for (i in pcm.indices) x[at + i] = pcm[i] * k }; return x }
    private fun read(x: FloatArray, hint: String?): String = hear(model, x, hint).orEmpty().lineSequence().filter { it.startsWith("[") }.flatMap { l -> runCatching { json.parseToJsonElement(l).jsonArray.map { it.jsonObject["text"]?.jsonPrimitive?.content.orEmpty() } }.getOrDefault(emptyList()) }.joinToString(" ").trim()
    companion object { private val lib = runCatching { System.loadLibrary("ear") }.isSuccess
        @JvmStatic private external fun open(asr: String, vad: String, threads: Int): Long; @JvmStatic private external fun hear(model: Long, pcm: FloatArray, hint: String?): String?; @JvmStatic private external fun close(model: Long) }
}
