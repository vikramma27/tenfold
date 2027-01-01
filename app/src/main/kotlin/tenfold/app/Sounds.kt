package tenfold.app

import android.media.*
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.*
import kotlinx.serialization.builtins.serializer
import tenfold.core.json
import tenfold.voice.*
import java.io.*
import java.net.*
import java.security.MessageDigest
import java.util.*
import java.util.zip.GZIPInputStream

/** A part that is downloaded only when somebody wants it. */
enum class Pack(val folder: String, val title: String, val what: String, val bytes: Long) {
    ENGLISH("in", "Indian English voice", "Reads meanings and sentences aloud, with a natural voice", 91_015_147), TAMIL("ta", "Tamil voice", "Reads the Tamil meanings aloud", 91_113_601), EAR("ear", "Check my speaking", "Hears you say a word, and tells you how well it was", 34_138_702)
}
@Serializable class PackFile(val path: String, val url: String, val bytes: Long, val sha256: String)
@Serializable class PackList(val folder: String, val bytes: Long, val files: List<PackFile>)

/** Loads the packs, piece by piece; a broken line goes on where it stopped. Everything is checked against sums that came with the app. */
class Packs(private val a: App) {
    sealed interface State { data object Missing : State; data class Coming(val share: Float) : State; data object Here : State; data class Failed(val why: String) : State }
    val states = Pack.entries.associateWith { MutableStateFlow<State>(State.Missing) }; private val jobs = HashMap<Pack, Job>(); private val base = File(a.noBackupFilesDir, "packs")
    private val lists: Map<Pack, PackList> by lazy { val m = json.decodeFromString(MapSerializer(String.serializer(), PackList.serializer()), a.assets.open("packs.json").use { it.readBytes().decodeToString() }); mapOf(Pack.ENGLISH to m.getValue("indian"), Pack.TAMIL to m.getValue("tamil"), Pack.EAR to m.getValue("ear")) }
    fun dir(p: Pack) = File(base, p.folder); fun has(p: Pack) = states.getValue(p).value == State.Here
    fun look() { for (p in Pack.entries) if (File(dir(p), "ok").exists()) states.getValue(p).value = State.Here }
    /** What is still to load: both voices share one large part. */
    fun need(p: Pack): Long { val have = lists.filterKeys { has(it) }.values.flatMap { it.files }.map { it.sha256 }.toSet(); return lists.getValue(p).files.filter { it.sha256 !in have }.sumOf { it.bytes } }
    /** A part of it is here already. */ fun begun(p: Pack) = dir(p).let { d -> d.exists() && d.walk().any { it.isFile && it.length() > 0 } }
    fun remove(p: Pack) { jobs.remove(p)?.cancel(); states.getValue(p).value = State.Missing; a.scope.launch(Dispatchers.IO) { if (p == Pack.EAR) a.ear.close() else a.sounds.forget(); dir(p).deleteRecursively() } }
    fun stop(p: Pack) { jobs.remove(p)?.cancel(); states.getValue(p).value = State.Missing }
    @Synchronized fun get(p: Pack) { val s = states.getValue(p); if (s.value is State.Coming || s.value == State.Here) return; s.value = State.Coming(0f)
        jobs[p] = a.scope.launch(Dispatchers.IO) { val l = lists.getValue(p); val need = need(p).coerceAtLeast(1); var done = 0L
            try { val d = dir(p); d.mkdirs(); if (d.usableSpace < need * 2) throw IOException("There is not enough room on the phone")
                for (f in l.files) { val to = File(d, f.path); to.parentFile!!.mkdirs(); if (to.length() == f.bytes) { done += f.bytes; continue }
                    val twin = lists.entries.filter { it.key != p && has(it.key) }.firstNotNullOfOrNull { (q, x) -> x.files.firstOrNull { it.sha256 == f.sha256 }?.let { File(dir(q), it.path) } }
                    if (twin != null) { twin.copyTo(to, true); continue }
                    val part = File(d, f.path + ".part"); var tries = 0
                    while (true) try { fetch(f, part) { s.value = State.Coming(((done + it).toFloat() / need).coerceIn(0f, 1f)) }; break } catch (e: IOException) { if (++tries >= 6) throw e; delay(1500L * tries) }
                    if (sum(part) != f.sha256) { part.delete(); throw IOException("The file arrived damaged. Please try again") }; if (!part.renameTo(to)) throw IOException("The file could not be saved"); done += f.bytes }
                if (p == Pack.EAR) for (f in l.files) { val z = File(d, f.path); val out = File(d, f.path.removeSuffix(".gz")); GZIPInputStream(z.inputStream().buffered()).use { i -> File(d, "raw").outputStream().use { i.copyTo(it, 1 shl 18) } }; if (!File(d, "raw").renameTo(out)) throw IOException("The file could not be saved"); z.delete() }
                File(d, "ok").writeText("1"); s.value = State.Here; a.sounds.forget(); a.ear.look()
            } catch (e: CancellationException) { throw e } catch (e: Exception) { s.value = State.Failed(if (e is UnknownHostException || e is ConnectException || e is SocketTimeoutException) "No connection. Please try again later" else e.message ?: "It did not work") } } }
    private suspend fun fetch(f: PackFile, part: File, tell: (Long) -> Unit) { val have = part.length(); if (have >= f.bytes) { if (have > f.bytes) part.delete() else return }; val c = (URL(f.url).openConnection() as HttpURLConnection).apply { connectTimeout = 15_000; readTimeout = 30_000; setRequestProperty("User-Agent", "Tenfold"); setRequestProperty("Accept-Encoding", "identity"); if (have > 0) setRequestProperty("Range", "bytes=$have-") }
        try { val on = c.responseCode == 206; if (!on && c.responseCode != 200) throw IOException("The server answered ${c.responseCode}"); var n = if (on) have else 0L; var said = 0L
            c.inputStream.use { i -> FileOutputStream(part, on).use { o -> val b = ByteArray(1 shl 16); while (true) { currentCoroutineContext().ensureActive(); val k = i.read(b); if (k < 0) break; o.write(b, 0, k); n += k; if (n - said > 400_000) { said = n; tell(n) } } } }; if (n != f.bytes) throw IOException("The download broke off") } finally { c.disconnect() } }
    private fun sum(f: File): String { val d = MessageDigest.getInstance("SHA-256"); f.inputStream().use { s -> val b = ByteArray(1 shl 18); while (true) { val n = s.read(b); if (n < 0) break; d.update(b, 0, n) } }; return d.digest().joinToString("") { "%02x".format(it) } }
}

/** Says words and sentences: a person's recording of the word if there is one, else the app's own voices, else the phone's. */
class Sounds(private val a: App) {
    /** What is being said now, and how far. */ class Now(val key: String, val share: Float)
    val now = MutableStateFlow<Now?>(null); private var job: Job? = null; private val line = Dispatchers.IO.limitedParallelism(1); private val voices = HashMap<Pack, Voice>(); private var tts: TextToSpeech? = null; private var ttsOk: CompletableDeferred<Boolean>? = null
    private val how = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
    fun stop() { job?.cancel(); job = null; now.value = null }
    fun forget() { a.scope.launch(line) { voices.values.forEach { runCatching { it.close() } }; voices.clear() } }
    fun word(e: Entry) = start { say(e) }
    fun text(key: String, s: String) = start { read(key, s) }
    /** A lesson, or a talk about how a word was said: many sounds and silences in a row. Any other sound ends it. */
    fun lesson(f: suspend () -> Unit) = start { taught = true; val am = a.getSystemService(AudioManager::class.java); val q = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(how).build(); if (!silent()) am.requestAudioFocus(q); try { f() } finally { taught = false; am.abandonAudioFocusRequest(q) } }
    /** Two notes, up for right and down for not yet. */
    suspend fun chime(ok: Boolean) { if (silent()) return; val r = 22_050; val n = r * 42 / 100; val (f, g) = if (ok) 659.3 to 987.8 else 349.2 to 293.7; play(FloatArray(n) { i -> val t = i.toDouble() / r
        fun note(h: Double, at: Double) = if (t < at) 0.0 else (kotlin.math.sin(2 * Math.PI * h * (t - at)) + .3 * kotlin.math.sin(4 * Math.PI * h * (t - at))) * kotlin.math.exp(-(t - at) * 9) * ((t - at) * 200).coerceAtMost(1.0)
        (.16 * (note(f, 0.0) + note(g, .12))).toFloat() }, r) {} }
    /** Now it is your turn. */
    suspend fun tone() { if (silent()) return; val r = 22_050; play(FloatArray(r * 12 / 100) { i -> val t = i.toDouble() / r; (.14 * kotlin.math.sin(2 * Math.PI * 880 * t) * kotlin.math.sin(Math.PI * t / .12)).toFloat() }, r) {}; delay(120) }
    /** What the person said, as loud as the other voices. */
    fun mine(pcm: FloatArray) = start { var top = .02f; for (v in pcm) top = maxOf(top, kotlin.math.abs(v)); val k = minOf(.8f / top, 12f); play(FloatArray(pcm.size) { pcm[it] * k }, 16_000) {} }
    private var taught = false
    /** Whether anything can be heard at all. */
    fun silent() = a.getSystemService(AudioManager::class.java).getStreamVolume(AudioManager.STREAM_MUSIC) == 0
    /** Reads a text, or lets the light run over it for as long as reading takes. */
    suspend fun tell(key: String, s: String, f: (suspend () -> Unit)? = null) { val from = android.os.SystemClock.uptimeMillis(); val need = 500L + s.length * (if (Speech.isTamil(s)) 60 else 48); if (a.diary.taste.value.self && !silent()) (f ?: { read(key, s) })(); var gone = android.os.SystemClock.uptimeMillis() - from; if (gone < need * .6) { val t0 = gone; while (gone < need) { now.value = Now(key, (gone - t0).toFloat() / (need - t0)); delay(40); gone = android.os.SystemClock.uptimeMillis() - from }; now.value = null } }
    private fun start(f: suspend () -> Unit) { if (a.reel.on.value) a.reel.stop(true); job?.cancel(); job = a.scope.launch(Dispatchers.Default) { try { f() } catch (e: CancellationException) { throw e } catch (e: Exception) { android.util.Log.w("Tenfold", "sound", e) } finally { if (isActive) now.value = null } } }

    /** Whether the person would hear this word now. */
    fun can(e: Entry) = a.getSystemService(AudioManager::class.java).getStreamVolume(AudioManager.STREAM_MUSIC) > 0 && (e.len > 0 || a.packs.has(Pack.ENGLISH))
    private var told = 0L
    /** There is no voice for this: say so in words, but not at every touch. */
    private suspend fun mute(ta: Boolean) = withContext(Dispatchers.Main) { if (a.visible && !taught && !a.reel.on.value && System.currentTimeMillis() - told > 20_000) { told = System.currentTimeMillis(); android.widget.Toast.makeText(a, "This phone has no ${if (ta) "Tamil" else "English"} voice. You can get one under Settings, Voices and speaking.", android.widget.Toast.LENGTH_LONG).show() } }
    suspend fun say(e: Entry) { if (e.len > 0) recording(e) else read(e.word, e.word) }
    private suspend fun recording(e: Entry) = withContext(Dispatchers.IO) { val p = MediaPlayer(); try { a.assets.openFd("voices.bin").use { f -> p.setDataSource(f.fileDescriptor, f.startOffset + e.off, e.len.toLong()) }; p.setAudioAttributes(how); val end = CompletableDeferred<Unit>(); p.setOnCompletionListener { end.complete(Unit) }; p.setOnErrorListener { _, _, _ -> end.complete(Unit); true }; p.prepare(); val d = p.duration.coerceAtLeast(1); p.start()
        withTimeoutOrNull(d + 1500L) { while (!end.isCompleted) { now.value = Now(e.word, (p.currentPosition.toFloat() / d).coerceIn(0f, 1f)); delay(24) } }; now.value = null } finally { now.value = null; p.release() } }
    /** Tamil letters choose the Tamil voice. */
    suspend fun read(key: String, s: String, pause: Long = 0) { val ta = Speech.isTamil(s); val pack = if (ta) Pack.TAMIL else Pack.ENGLISH; if (a.packs.has(pack)) neural(key, s, pack) else phone(key, s, ta); if (pause > 0) delay(pause) }
    private suspend fun neural(key: String, s: String, pack: Pack) = withContext(line) { val v = voices.getOrPut(pack) { if (pack == Pack.TAMIL) TamilVoice(a.packs.dir(pack), 2) else IndianVoice(a.packs.dir(pack), 2) }; val who = if (a.diary.taste.value.man) "male" else "female"; val l = Speech.sentences(s); val scope = this; now.value = Now(key, 0f)
        for ((i, x) in l.withIndex()) { val pcm = v.speak(x, who, .96f) { !scope.isActive }; if (pcm.isEmpty()) continue; play(pcm, v.rate) { now.value = Now(key, (i + it) / l.size) } }; now.value = null }
    private suspend fun play(pcm: FloatArray, rate: Int, tell: (Float) -> Unit) { val t = AudioTrack.Builder().setAudioAttributes(how).setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build()).setBufferSizeInBytes(pcm.size * 2).setTransferMode(AudioTrack.MODE_STATIC).build()
        try { val s = ShortArray(pcm.size) { (pcm[it].coerceIn(-1f, 1f) * 32767).toInt().toShort() }; t.write(s, 0, s.size); t.play(); val end = System.nanoTime() + (pcm.size.toLong() * 1_000_000_000L / rate) + 1_500_000_000L; while (t.playbackHeadPosition < pcm.size - rate / 50 && System.nanoTime() < end) { tell(t.playbackHeadPosition.toFloat() / pcm.size); delay(30) } } finally { runCatching { t.stop() }; t.release() } }
    /** The phone's own voice. */
    private suspend fun phone(key: String, s: String, ta: Boolean) { val ok = withContext(Dispatchers.Main) { ttsOk ?: CompletableDeferred<Boolean>().also { d -> ttsOk = d; tts = TextToSpeech(a) { d.complete(it == TextToSpeech.SUCCESS) } } }; if (withTimeoutOrNull(6000) { ok.await() } != true) { ttsOk = null; mute(ta); return }; val t = tts ?: return
        val r = t.setLanguage(if (ta) Locale("ta", "IN") else Locale("en", "IN")); if (r < 0) { if (ta) { mute(true); return }; t.setLanguage(Locale.ENGLISH) }; t.setAudioAttributes(how); t.setSpeechRate(.9f); val end = CompletableDeferred<Unit>(); val id = UUID.randomUUID().toString()
        t.setOnUtteranceProgressListener(object : UtteranceProgressListener() { override fun onStart(i: String?) {}; override fun onDone(i: String?) { if (i == id) end.complete(Unit) }; @Deprecated("") override fun onError(i: String?) { end.complete(Unit) }; override fun onStop(i: String?, x: Boolean) { if (i == id) end.complete(Unit) }; override fun onRangeStart(i: String?, a: Int, b: Int, f: Int) { if (i == id) now.value = Now(key, a.toFloat() / s.length.coerceAtLeast(1)) } })
        try { now.value = Now(key, 0f); if (t.speak(s, TextToSpeech.QUEUE_FLUSH, null, id) == TextToSpeech.SUCCESS) withTimeoutOrNull(4000L + s.length * 130L) { end.await() } } catch (e: CancellationException) { t.stop(); throw e } finally { now.value = null } }
}
