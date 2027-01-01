package tenfold.app

import android.app.*
import android.content.*
import android.content.pm.ServiceInfo
import android.media.*
import android.media.session.*
import android.os.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow

/** The words one after another for the ears only: the word twice, its meaning, its Tamil, a sentence. For the bus, the kitchen, the last minutes of the day. */
class Reel(private val a: App) {
    val on = MutableStateFlow(false); val now = MutableStateFlow<Entry?>(null); val at = MutableStateFlow(0); var words = emptyList<String>(); private set; private var job: Job? = null; internal var tell: () -> Unit = {}
    /** Today's ten, then those that fade soonest. */
    fun play(from: Int = 0) { val t = a.days.today(); /* After a pause it is the same row of words. */ if (now.value == null || from !in words.indices) words = (t.words + a.diary.marks.value.values.filter { it.met > 0 && it.word !in t.words }.sortedBy { it.due }.take(20).map { it.word }).distinct(); if (words.isEmpty()) return; a.sounds.stop(); on.value = true; runCatching { a.startForegroundService(Intent(a, Player::class.java)) }; go(from) }
    fun skip(by: Int) { if (words.isNotEmpty()) go((at.value + by + words.size) % words.size) }
    private fun go(from: Int) { job?.cancel(); job = a.scope.launch(Dispatchers.Default) { try { for (i in from until words.size) { at.value = i; val e = a.words.entry(words[i]) ?: continue; now.value = e; tell(); delay(500); a.sounds.say(e); delay(900); a.sounds.say(e); delay(700); a.sounds.read("en", e.meaning); delay(600); if (e.short.isNotEmpty()) { a.sounds.read("ta", e.short); delay(600) }
        e.lines.firstOrNull()?.let { a.sounds.read("line", it.en) }; delay(1200); a.sounds.say(e); delay(1800) }; } catch (e: CancellationException) { throw e } catch (e: Exception) { android.util.Log.w("Tenfold", "reel", e) }; withContext(Dispatchers.Main) { stop() } } }
    /** [keep]: only a pause, it can go on with the same word. */
    fun stop(keep: Boolean = false) { job?.cancel(); job = null; on.value = false; if (!keep) now.value = null; a.sounds.stop(); /* One that is still coming up ends itself. */ if (Player.up) a.stopService(Intent(a, Player::class.java)) }
}
class Player : Service() {
    private var session: MediaSession? = null; private var focus: AudioFocusRequest? = null; private var lock: PowerManager.WakeLock? = null; companion object { @Volatile var up = false }
    /** The headphones were pulled out: silence, not the whole bus. */ private val pulled = object : BroadcastReceiver() { override fun onReceive(c: Context, i: Intent) { app.reel.stop(true) } }
    override fun onBind(i: Intent?) = null
    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int { val r = app.reel; when (i?.getStringExtra("do")) { "stop" -> { r.stop(true); return START_NOT_STICKY }; "next" -> { r.skip(1); return START_NOT_STICKY } }
        getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel("reel", "Listening", NotificationManager.IMPORTANCE_LOW))
        if (session == null) session = MediaSession(this, "Tenfold").apply { setCallback(object : MediaSession.Callback() { override fun onPause() = r.stop(true); override fun onStop() = r.stop(); override fun onSkipToNext() = r.skip(1); override fun onSkipToPrevious() = r.skip(-1) }); isActive = true }
        show(); if (!up) { up = true; registerReceiver(pulled, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)); lock = getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "tenfold:reel").apply { acquire(60 * 60_000L) } }; r.tell = { Handler(Looper.getMainLooper()).post { if (session != null) show() } }; if (!r.on.value) { r.stop(true); stopSelf(); return START_NOT_STICKY }
        if (focus == null) { val q = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()).setOnAudioFocusChangeListener { if (it == AudioManager.AUDIOFOCUS_LOSS || it == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) r.stop(true) }.build(); focus = q; getSystemService(AudioManager::class.java).requestAudioFocus(q) }
        return START_NOT_STICKY }
    private fun act(label: String, what: String, icon: Int) = Notification.Action.Builder(android.graphics.drawable.Icon.createWithResource(this, icon), label, PendingIntent.getService(this, what.hashCode(), Intent(this, Player::class.java).putExtra("do", what), PendingIntent.FLAG_IMMUTABLE)).build()
    private fun show() { val r = app.reel; val e = r.now.value; val s = session ?: return; s.setPlaybackState(PlaybackState.Builder().setState(PlaybackState.STATE_PLAYING, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 1f).setActions(PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_STOP or PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS).build()); s.setMetadata(MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE, e?.word ?: "Tenfold").putString(MediaMetadata.METADATA_KEY_ARTIST, e?.meaning.orEmpty()).build())
        val n = Notification.Builder(this, "reel").setSmallIcon(R.drawable.mark).setContentTitle(e?.word ?: "Listening").setContentText(e?.meaning).setOngoing(true).setContentIntent(Poster.open(this, null)).addAction(act("Next", "next", android.R.drawable.ic_media_next)).addAction(act("Pause", "stop", android.R.drawable.ic_media_pause)).setStyle(Notification.MediaStyle().setMediaSession(s.sessionToken).setShowActionsInCompactView(0, 1)).build()
        if (Build.VERSION.SDK_INT >= 29) startForeground(5, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK) else startForeground(5, n) }
    override fun onTaskRemoved(i: Intent?) { app.reel.stop() }
    override fun onDestroy() { app.reel.tell = {}; if (up) { up = false; runCatching { unregisterReceiver(pulled) } }; lock?.takeIf { it.isHeld }?.release(); lock = null; focus?.let { getSystemService(AudioManager::class.java).abandonAudioFocusRequest(it) }; session?.release(); session = null }
}
