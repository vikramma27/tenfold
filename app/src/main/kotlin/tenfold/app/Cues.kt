package tenfold.app

import android.app.*
import android.content.*
import kotlinx.coroutines.*
import tenfold.core.*
import java.time.*

/** The app speaks up by itself: a new word, a word about to fade, and the evening's look back. It learns when it is welcome, and grows quiet when it is not. */
class Cues(private val a: App) {
    private val nm get() = a.getSystemService(NotificationManager::class.java); private val am get() = a.getSystemService(AlarmManager::class.java); private val sp = a.getSharedPreferences("cues", 0); private var leftAt = 0L
    enum class What { WORD, QUIZ, EVENING }
    fun allowed() = nm.areNotificationsEnabled() && nm.getNotificationChannel("cues")?.importance != NotificationManager.IMPORTANCE_NONE
    /** Nothing of the old words stays in the messages. */ fun clear() = nm.cancel(CUE)
    /** Asked whether messages may come, and answered with not now: a few days of peace. */
    fun asks() = !allowed() && System.currentTimeMillis() > sp.getLong("later", 0); fun later() = sp.edit().putLong("later", System.currentTimeMillis() + 5 * 86_400_000L).apply()
    init { channel() }
    private fun channel() = nm.createNotificationChannel(NotificationChannel("cues", "Words through the day", NotificationManager.IMPORTANCE_DEFAULT).apply { description = "A new word, a word that is fading, and the look back in the evening" })
    /** Sets the alarm for the next moment. */
    fun plan() { val t = a.diary.taste.value; fun pi(evening: Boolean) = PendingIntent.getBroadcast(a, 1, Intent(a, Alarm::class.java).putExtra("evening", evening), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        if (!t.ready || !t.rhythm.on) { am.cancel(pi(false)); return }; channel()
        val m = Moments.plan(t.rhythm, t.hours, t.ignored); if (m.isEmpty()) return; val now = ZonedDateTime.now(); var best: ZonedDateTime? = null
        for (d in 0L..1L) for (x in m) { val z = now.toLocalDate().plusDays(d).atTime(x / 60, x % 60).atZone(now.zone); if (z > now.plusMinutes(1) && (best == null || z < best)) best = z }
        best?.let { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, it.toInstant().toEpochMilli(), pi(it.hour * 60 + it.minute == m.last())) } }
    /** The person opened the app: this is an hour that suits. */
    fun came() { a.diary.taste { t -> val h = LocalTime.now().hour; t.copy(ignored = 0, hours = t.hours.mapIndexed { i, n -> if (i == h) n + 1 else n }.let { l -> if (l.max() > 40) l.map { it / 2 } else l }) }; nm.cancel(CUE) }
    fun left() { leftAt = System.currentTimeMillis(); plan() }
    /** A moment has come. */ suspend fun rang(evening: Boolean) { try { if (!a.diary.taste.value.rhythm.on) return; if (nm.activeNotifications.any { it.id == CUE }) a.diary.taste { it.copy(ignored = it.ignored + 1) }; if (!a.visible && System.currentTimeMillis() - leftAt > 30 * 60_000L && allowed()) withContext(Dispatchers.Default) { fire(if (evening) What.EVENING else null) }; Poster.widgets(a) } finally { plan() } }
    /** Decides what is worth saying now, and says it. */
    fun fire(what: What? = null) { channel(); /* One that replaces another would come without a sound. */ nm.cancel(CUE); val t = a.days.today(); val m = a.diary.marks.value; val n = sp.getInt("n", 0); sp.edit().putInt("n", n + 1).apply()
        val fresh = t.words.filter { (m[it]?.met ?: 0) == 0L }; val fading = t.words.filter { (m[it]?.met ?: 0) > 0 && it !in t.done } + a.diary.due().map { it.word }.filter { it !in t.words }
        when { what == What.EVENING -> evening(t, fresh); what == What.QUIZ || what == null && fading.isNotEmpty() && (n % 2 == 1 || fresh.isEmpty()) && fresh.size <= slots() * 2 -> Course.turn(fading, sp.getString("asked", null))?.let(::quiz); fresh.isNotEmpty() -> word(/* Not touched does not mean not seen: the next message brings another one. */ Course.turn(fresh, sp.getString("shown", null))!!, many = kotlin.math.ceil(fresh.size / slots().toDouble()).toInt().coerceIn(1, 4)) } }
    /** How many messages with new words are still to come today, this one included. */
    private fun slots(): Int { val t = a.diary.taste.value; val n = LocalTime.now().let { it.hour * 60 + it.minute }; return Moments.ahead(Moments.plan(t.rhythm, t.hours, t.ignored), n, Moments.turn(t.rhythm)) + 1 }
    private fun base(title: String, text: CharSequence, open: PendingIntent) = Notification.Builder(a, "cues").setSmallIcon(R.drawable.mark).setColor(0xFFFF6B3A.toInt()).setContentTitle(title).setContentText(text).setContentIntent(open).setAutoCancel(true).setCategory(Notification.CATEGORY_RECOMMENDATION).setVisibility(Notification.VISIBILITY_PUBLIC)
    private fun act(label: String, what: String, word: String, extra: String = ""): Notification.Action = Notification.Action.Builder(null, label, PendingIntent.getBroadcast(a, (what + word + extra).hashCode(), Intent(a, Touched::class.java).setAction("$what:$word:$extra").putExtra("what", what).putExtra("word", word).putExtra("extra", extra), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)).build()
    /** [many]: how many new words come one after another in this message. */
    fun word(w: String, lead: String = "", many: Int = 1) { val e = a.words.entry(w) ?: return; sp.edit().putString("shown", w).apply(); val text = lead + listOf(e.meaning, e.short).filter { it.isNotEmpty() }.joinToString("  ·  ")
        nm.notify(CUE, base(if (e.say.isEmpty()) w else "$w  ·  ${e.say}", text, Poster.open(a, w)).setStyle(Notification.BigPictureStyle().bigPicture(Poster.draw(a, e, 1000, 480)).setSummaryText(text)).setOnlyAlertOnce(true).addAction(act("Hear it", "hear", w)).addAction(act("Knew it", "known", w, "$many")).addAction(act(if (many > 1) "Got it, next" else "Got it", "met", w, "$many")).build()) }
    /** The answer is given right in the message. */
    fun quiz(w: String) { val e = a.words.entry(w) ?: return; sp.edit().putString("asked", w).apply(); val l = (listOf(e) + others(e)).map { it.word }.shuffled(); val text = listOf(e.meaning, e.short).filter { it.isNotEmpty() }.joinToString("\n")
        nm.notify(CUE, base("Which word was this?", text, Poster.open(a, null, true)).setStyle(Notification.BigTextStyle().bigText(text)).also { b -> l.forEach { b.addAction(act(it, "pick", w, it)) } }.build()) }
    /** What could be asked after [w]. */ private fun more(w: String): List<String> { val t = a.days.today(); val m = a.diary.marks.value; return (t.words.filter { (m[it]?.met ?: 0) > 0 && it !in t.done } + a.diary.due().map { it.word }).distinct().filter { it != w } }
    private fun others(e: Entry) = Sitting.others(a, e, 2)
    private fun evening(t: Day, fresh: List<String>) { val left = t.words.size - t.done.size
        val due = a.diary.due().map { it.word }.filter { it !in t.words }
        if (left <= 0 && due.size >= 3) { val text = "Your words of today are learnt. ${due.take(3).joinToString(", ")}${if (due.size > 3) " and ${due.size - 3} more" else ""} would be gone soon. A few minutes save them."; nm.notify(CUE, base("${due.size} older words are fading", text, Poster.open(a, null, true)).setStyle(Notification.BigTextStyle().bigText(text)).build()) }
        else if (left <= 0) { val next = "Tonight they settle. Tomorrow ten more."; val text = t.words.joinToString(", ") + ".\n" + next; nm.notify(CUE, base(if (t.words.size == 10) "Ten of ten" else "All ${t.words.size} learnt", text, Poster.open(a, null)).setStyle(Notification.BigTextStyle().bigText(text)).build()) }
        else { val min = (left * .6 + fresh.size * .4).toInt().coerceAtLeast(1); val names = t.words.filter { it !in t.done }; val text = "About $min min for " + names.take(3).joinToString(", ") + if (names.size > 3) " and ${names.size - 3} more" else ""; nm.notify(CUE, base(if (t.done.isEmpty()) "Your ten words are waiting" else "$left of your ten are left", text, Poster.open(a, null, true)).setStyle(Notification.BigTextStyle().bigText(text)).build()) } }
    suspend fun touched(what: String, w: String, extra: String) { a.diary.taste { it.copy(ignored = 0, hours = it.hours.mapIndexed { i, n -> if (i == LocalTime.now().hour) n + 2 else n }.let { l -> if (l.max() > 40) l.map { n -> n / 2 } else l }) }; val e = a.words.entry(w) ?: return
        when (what) {
            "hear" -> { withTimeoutOrNull(8000) { withContext(Dispatchers.Default) { a.sounds.say(e) } } }
            "known" -> { val n = withContext(Dispatchers.Default) { a.days.swap(w) }; if (n != null) withContext(Dispatchers.Default) { word(n, "Then take this one: ", extra.toIntOrNull() ?: 1) } else nm.cancel(CUE) }
            "met" -> { a.days.meet(w); val left = (extra.toIntOrNull() ?: 1) - 1; val n = if (left > 0) a.days.today().words.firstOrNull { (a.diary.marks.value[it]?.met ?: 0) == 0L } else null; if (n != null) withContext(Dispatchers.Default) { word(n, many = left) } else nm.cancel(CUE) }
            "pick" -> { val ok = extra == w; a.days.answer(w, if (ok) Grade.GOOD else Grade.FORGOT); val text = e.meaning; nm.notify(CUE, base(if (ok) "Yes, $w" else "It was $w", text, Poster.open(a, w)).setStyle(Notification.BigPictureStyle().bigPicture(withContext(Dispatchers.Default) { Poster.draw(a, e, 1000, 480) }).setSummaryText(text)).setOnlyAlertOnce(true).setTimeoutAfter(120_000).also { b -> if (more(w).isNotEmpty()) b.addAction(act("Another one", "next", w)) }.build()) }
            "next" -> withContext(Dispatchers.Default) { val n = Course.turn(more(w), sp.getString("asked", null)); if (n != null) quiz(n) else nm.cancel(CUE) }
        }; Poster.widgets(a) }
    companion object { const val CUE = 3 }
}
private fun BroadcastReceiver.work(c: Context, f: suspend (App) -> Unit) { val r = goAsync(); val a = c.app; a.scope.launch { try { withTimeoutOrNull(9500) { if (a.ready()) f(a) else /* The chain of messages never breaks. */ a.cues.plan() } } catch (e: CancellationException) { throw e } catch (e: Exception) { android.util.Log.e("Tenfold", "cue", e) } finally { runCatching { r.finish() } } } }
class Alarm : BroadcastReceiver() { override fun onReceive(c: Context, i: Intent) { val evening = i.getBooleanExtra("evening", false); work(c) { it.cues.rang(evening) } } }
class Touched : BroadcastReceiver() { override fun onReceive(c: Context, i: Intent) { val what = i.getStringExtra("what") ?: return; val w = i.getStringExtra("word") ?: return; work(c) { it.cues.touched(what, w, i.getStringExtra("extra").orEmpty()) } } }
/** After a restart, a new version or another time zone the alarm has to be set again. */
class Boot : BroadcastReceiver() { override fun onReceive(c: Context, i: Intent) = work(c) { it.cues.plan() } }
