package tenfold.app

import android.app.PendingIntent
import android.appwidget.*
import android.content.*
import android.graphics.*
import android.net.Uri
import android.os.Bundle
import android.text.*
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.res.ResourcesCompat
import kotlinx.coroutines.*
import tenfold.app.ui.gradeOf

/** Draws a word as a small film poster, for messages, the home screen and sharing. */
object Poster {
    fun draw(c: Context, e: Entry, w: Int, h: Int, title: String? = null): Bitmap { val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); val k = Canvas(b); val g = gradeOf(e.act); val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG); k.drawColor(g.deep.toArgb())
        fun lamp(color: Int, x: Float, y: Float, r: Float, a: Int) { p.shader = RadialGradient(x, y, r, Color.argb(a, Color.red(color), Color.green(color), Color.blue(color)), Color.argb(0, Color.red(color), Color.green(color), Color.blue(color)), Shader.TileMode.CLAMP); k.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p) }
        lamp(g.body.toArgb(), w * .3f, h * .1f, w * .95f, 255); lamp(g.high.toArgb(), w * .95f, h * -.1f, w * .6f, 110); lamp(g.body.toArgb(), w * .9f, h * 1.1f, w * .6f, 150); p.shader = null
        val pad = minOf(w * .055f, h * .11f); val loud = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = ResourcesCompat.getFont(c, R.font.anybody); color = g.ink.toArgb() }; val room = w - 2 * pad; var size = h * .42f; loud.textSize = size
        var wide = 50; for (x in 150 downTo 50 step 5) { loud.fontVariationSettings = "'wght' 800, 'wdth' $x"; wide = x; if (loud.measureText(e.word) <= room) break }; if (loud.measureText(e.word) > room) { size *= room / loud.measureText(e.word); loud.textSize = size }
        fun text(s: String, font: Int, sz: Float, color: Int, lines: Int): StaticLayout { val t = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = ResourcesCompat.getFont(c, font); textSize = sz; this.color = color; fontVariationSettings = "'wght' 520" }; return StaticLayout.Builder.obtain(s, 0, s.length, t, room.toInt()).setMaxLines(lines).setEllipsize(TextUtils.TruncateAt.END).setIncludePad(false).build() }
        val soft = g.ink.copy(alpha = .8f).toArgb(); val small = h * .094f; var y = pad + size * .74f; k.drawText(e.word, pad - size * .03f, y, loud); y += h * .05f
        val l = listOfNotNull(e.say.ifEmpty { null }?.let { text(it, R.font.anek_latin, small, g.high.toArgb(), 1) }, text(title ?: e.meaning, R.font.anek_latin, small * 1.04f, soft, 2), e.short.ifEmpty { null }?.takeIf { title == null }?.let { text(if (it.length > 30) it.split(',', ';')[0] else it, R.font.anek_tamil, small, g.ink.toArgb(), 2) }).toMutableList(); val gap = h * .02f; fun high() = l.sumOf { it.height } + gap * (l.size - 1)
        while (l.size > 1 && y + loud.fontMetrics.descent * .5f + high() > h - pad * .6f) l.removeAt(if (l.size == 3) 0 else l.lastIndex)
        // The name at the head, what it means at the foot, and air between.
        y = maxOf(y + h * .02f, h - pad - high()); for (x in l) { k.save(); k.translate(pad, y); x.draw(k); k.restore(); y += x.height + gap }
        return b }
    /** How wide for its height the last one was, held upright. */ @Volatile internal var drawn = 0f; private set
    /** Which of today's words the home screen shows: every two hours another one that is not learnt yet, and when all are, they take turns. */
    fun current(a: App): String? { val t = a.diary.days.value["${dayOf()}"] ?: return null; val l = t.words.filter { it !in t.done }.ifEmpty { /* All learnt: those that need to be seen most. */ a.diary.due().map { it.word }.take(6) + t.words }; return l.getOrNull((System.currentTimeMillis() / 7_200_000 % l.size.coerceAtLeast(1)).toInt()) }
    private fun ids(a: Context) = AppWidgetManager.getInstance(a).getAppWidgetIds(ComponentName(a, Card::class.java))
    /** Whether a word stands on the home screen already. */ fun there(a: Context) = ids(a).isNotEmpty()
    /** Whether this phone lets an app ask for a place on the home screen. */ fun can(a: Context) = AppWidgetManager.getInstance(a).isRequestPinAppWidgetSupported
    private fun sp(a: Context) = a.getSharedPreferences("card", 0)
    /** The offer comes once, after the first full day; the way in the settings stays. */
    fun offers(a: App) = can(a) && !there(a) && !sp(a).getBoolean("offered", false) && a.diary.days.value.values.any { it.full }
    fun offered(a: Context, yes: Boolean = true) = sp(a).edit().putBoolean("offered", yes).apply()
    /** Android asks where to put it, and shows how it will look. False: this home screen does not take it. */
    suspend fun pin(a: App): Boolean { offered(a); val b = withContext(Dispatchers.Default) { runCatching { a.days.today(); current(a)?.let { a.words.entry(it) }?.let { draw(a, it, 720, 440) } }.getOrNull() }
        val x = Bundle(); if (b != null) x.putParcelable(AppWidgetManager.EXTRA_APPWIDGET_PREVIEW, RemoteViews(a.packageName, R.layout.card).apply { setImageViewBitmap(R.id.picture, b) })
        return runCatching { AppWidgetManager.getInstance(a).requestPinAppWidget(ComponentName(a, Card::class.java), x, null) }.getOrDefault(false) }
    suspend fun widgets(a: App) { val m = AppWidgetManager.getInstance(a); val ids = m.getAppWidgetIds(ComponentName(a, Card::class.java)); if (ids.isEmpty() || !a.started.value) return
        if (!a.diary.taste.value.ready) { for (id in ids) { val v = RemoteViews(a.packageName, R.layout.card_start); v.setContentDescription(R.id.picture, "Tenfold"); v.setOnClickPendingIntent(R.id.picture, open(a, null)); runCatching { m.updateAppWidget(id, v) } }; return }
        withContext(Dispatchers.Default) { a.days.today(); val w = current(a) ?: return@withContext; val e = a.words.entry(w) ?: return@withContext
            // Android names the place twice: held upright it is as wide as the least width and as high as the greatest height, held sideways the other way round.
            for (id in ids) { val o = m.getAppWidgetOptions(id); val d = a.resources.displayMetrics.density; fun n(k: String, or: Int) = o.getInt(k, 0).let { if (it > 0) it else or }
                fun view(wide: Int, high: Int): RemoteViews { val x = wide.coerceIn(110, 640) * d; val y = high.coerceIn(50, 420) * d; val f = minOf(1f, 800f / x, 600f / y); drawn = x / y; return RemoteViews(a.packageName, R.layout.card).apply { setImageViewBitmap(R.id.picture, draw(a, e, (x * f).toInt(), (y * f).toInt())); setContentDescription(R.id.picture, "${e.word}: ${e.meaning}"); setOnClickPendingIntent(R.id.picture, open(a, w)) } }
                runCatching { val side = view(n(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 480), n(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 110)); m.updateAppWidget(id, RemoteViews(side, view(n(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 320), n(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 160)))) } } } }
    fun open(a: Context, word: String?, show: Boolean = false): PendingIntent = PendingIntent.getActivity(a, 0, Intent(a, Main::class.java).setAction("tenfold.open").setData(Uri.fromParts("tenfold", (if (show) "show" else "word") + ":" + word.orEmpty(), null)).putExtra("word", word).putExtra("show", show).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
}

/** The word on the home screen. */
class Card : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) = work(c); override fun onAppWidgetOptionsChanged(c: Context, m: AppWidgetManager, id: Int, o: Bundle?) = work(c)
    private fun work(c: Context) { val r = goAsync(); val a = c.app; a.scope.launch { try { if (withTimeoutOrNull(9000) { a.ready() } == true) Poster.widgets(a) } finally { runCatching { r.finish() } } } }
}
