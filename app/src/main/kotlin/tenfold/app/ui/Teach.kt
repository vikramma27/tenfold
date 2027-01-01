package tenfold.app.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.*
import androidx.compose.foundation.shape.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import tenfold.app.*
import tenfold.core.*
import tenfold.core.Coach as Teacher
import kotlin.math.*

/** Waits [ms], telling how much of it is over. */
/** Longer for large letters, and for those who told Android that they need more time. */
fun App.time(ms: Int): Int { val m = (ms * resources.configuration.fontScale.coerceIn(1f, 2f)).toInt(); return if (android.os.Build.VERSION.SDK_INT < 29) m else getSystemService(android.view.accessibility.AccessibilityManager::class.java).getRecommendedTimeoutMillis(m, android.view.accessibility.AccessibilityManager.FLAG_CONTENT_TEXT or android.view.accessibility.AccessibilityManager.FLAG_CONTENT_CONTROLS).coerceAtMost(120_000) }
suspend fun count(ms: Int, tell: (Float) -> Unit) { val from = SystemClock.uptimeMillis(); while (true) { val x = (SystemClock.uptimeMillis() - from).toFloat() / ms; if (x >= 1) break; tell(x); delay(40) }; tell(1f) }

/**
 * A word that teaches itself: it is performed and said, said again with its parts, then its meaning is read, its Tamil, and a sentence. Then it is the person's turn, and the next word comes.
 * [beat]: how much of the page has come: 0 the word, 1 how it is said, 2 the meaning, 3 the Tamil, 4 a sentence, 5 everything.
 */
@Stable class Film(private val a: App, val e: Entry) { var beat by mutableIntStateOf(0); private set; /** How much of the wait for the next word is over; below 0 while there is none. */ var left by mutableFloatStateOf(-1f); private set; var on by mutableStateOf(false); private set; /** The person took over: nothing goes on by itself. */ var held by mutableStateOf(false); private set; private var at = 0; private var run = 0; private var rest = false; private var spoke = false
    fun play(coach: Coach?, next: () -> Unit) { val me = ++run; /* Asked for once more after it was over: from the beginning. */ if (held && at >= 5) at = 0; rest = false; held = false; on = true; beat = at; a.sounds.lesson { try { val s = a.sounds; val first = e.senses.firstOrNull(); suspend fun step(k: Int, f: suspend () -> Unit) { if (at > k) return; at = k; beat = k; f() }
        delay(150); step(0) { s.tell(e.word, e.word) { s.say(e) }; delay(500) }; step(1) { s.tell(e.word, e.word) { s.say(e) }; delay(400) }; step(2) { if (first != null) s.tell("en", first.en); delay(350) }
        step(3) { if (e.ta.isNotEmpty()) s.tell("ta", e.ta) else if (!first?.ta.isNullOrEmpty()) s.tell("ta2", first!!.ta); delay(350) }; step(4) { e.lines.firstOrNull()?.let { s.tell("l0", it.en) }; delay(250) }
        at = 5; beat = 5; /* Asked once only: not again after a call or another app came between. */ if (!spoke && coach?.may() == true) { spoke = true; coach.rounds(true) }; count(a.time(if (coach?.at == Coach.At.TOLD) 3500 else 6000)) { left = it }; withContext(Dispatchers.Main) { on = false; next() } } finally { if (me == run) { on = false; left = -1f; beat = if (rest) at else 5; if (!rest) held = true } } } }
    /** The page is not in sight for a while. */ fun sleep() { if (on) { rest = true; a.sounds.stop() } }
    fun hold() { if (on) a.sounds.stop(); held = true; beat = 5 } }
/** Comes onto the page when it is its turn, and is brought into sight. */
@OptIn(ExperimentalFoundationApi::class) @Composable fun Modifier.beat(f: Film?, n: Int): Modifier { if (f == null) return this; val v by animateFloatAsState(if (f.beat >= n) 1f else 0f, tween(if (LocalStill.current) 0 else 650, easing = EaseOutCubic), label = "beat"); val r = remember { BringIntoViewRequester() }; LaunchedEffect(f.beat, f.on) { if (f.on && f.beat == n) { delay(60); r.bringIntoView() } }; return bringIntoViewRequester(r).graphicsLayer { alpha = v; translationY = (1 - v) * 34.dp.toPx() } }

/** Listens to how somebody says a word, and answers like a teacher: what was good, which part was not, how it sounds, and once more. */
@Stable class Coach(private val a: App, val e: Entry) { enum class At { REST, ASLEEP, BLOCKED, LISTEN, THINK, TOLD, SHOW }
    var at by mutableStateOf(At.REST); var told by mutableStateOf<Verdict?>(null); private set; /** Which letters were clear, a syllable at a time. */ var light by mutableStateOf<BooleanArray?>(null); private set; var mine: FloatArray? = null; private set; /** Attempts so far, over all talks about this word. */ private var all = 0; /** Android will not ask for the microphone any more. */ var final by mutableStateOf(false)
    private val may get() = a.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    /** Whether to listen without being asked: only after the microphone was used before, and not when nobody answered lately. */
    fun may() = a.ear.ready.value && may && a.diary.taste.value.talk && a.ear.shy < 2
    fun begin(then: (Rate) -> Unit = {}) { a.ear.shy = 0; a.sounds.lesson { val r = rounds(false); withContext(Dispatchers.Main) { then(r) } } }
    suspend fun rounds(auto: Boolean): Rate { var tries = 0; var quiet = 0; told = null; light = null
        try { while (true) { at = At.LISTEN; a.sounds.tone(); val pcm = a.ear.listen()
            if (a.ear.broken) { told = Teacher.busy; at = At.TOLD; return Rate.NOTHING }
            if (pcm == null) { quiet++; if (auto) { a.ear.shy++; told = Verdict(Rate.NOTHING, "No hurry.", "பரவாயில்லை", "Touch the microphone whenever you want to say it.", -1, false); at = At.TOLD; return Rate.NOTHING }; told = Teacher.silent; at = At.TOLD; if (quiet >= 2) return Rate.NOTHING; a.sounds.tell("coach", Teacher.silent.title); delay(200); continue }
            quiet = 0; a.ear.shy = 0; mine = pcm; at = At.THINK; tries++; all++; val r = Heard.compare(e.word, a.ear.understand(pcm)); if (a.ear.broken) { told = Teacher.busy; at = At.TOLD; return Rate.NOTHING }; val hinted = !r.good && Heard.compare(e.word, a.ear.understand(pcm, e.word)).share >= .9
            val v = Teacher.judge(e.word, e.syl, e.say, r, hinted, /* Only the very first one is the first. */ if (tries == 1 && all > 1) 2 else tries); if (v.rate >= Rate.GOOD) all = 0; light = if (v.rate >= Rate.GOOD) BooleanArray(e.word.length) { true } else if (v.rate == Rate.NOTHING) null else BooleanArray(e.word.length).also { l -> for (p in Teacher.parts(e.word, e.syl)) { val ok = p.count { r.letters[it] } >= p.count() * .7; for (i in p) l[i] = ok } }
            told = v; at = At.TOLD; if (a.diary.taste.value.self) { a.sounds.chime(v.rate >= Rate.GOOD); /* What to work on is said aloud as well; the part itself is heard in the word that follows. */ a.sounds.tell("coach", if (v.again && v.rate != Rate.NOTHING) v.title + " " + v.more.replace(Regex(", “[^”]*”"), "") else v.title) } else if (v.again) delay(1600); if (!v.again) return v.rate
            // The right way once more, and then it is their turn again.
            delay(250); at = At.SHOW; a.sounds.tell(e.word, e.word) { a.sounds.say(e) }; delay(350) } } finally { if (at == At.LISTEN || at == At.THINK || at == At.SHOW) at = if (told != null) At.TOLD else At.REST } }
    /** The page is out of sight: nobody is listened to there. */ fun away() { if (at == At.LISTEN || at == At.THINK || at == At.SHOW) close() }
    fun close() { if (at != At.REST) { if (at == At.LISTEN || at == At.THINK || at == At.SHOW) a.sounds.stop(); at = At.REST; told = null; light = null } } }

/** Starts the talk, and asks for what is missing: the part that listens, or the microphone. */
@Composable fun starter(c: Coach, then: (Rate) -> Unit = {}): () -> Unit { val a = LocalApp.current; val ready by a.ear.ready.collectAsState(); val act = LocalContext.current as? android.app.Activity; val ask = microphone { if (it) c.begin(then) else { c.final = act?.shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO) != true; c.at = Coach.At.BLOCKED } }; LaunchedEffect(ready) { if (ready && c.at == Coach.At.ASLEEP) { c.at = Coach.At.REST; ask() } }; return { if (!ready) { a.sounds.stop(); c.at = Coach.At.ASLEEP } else ask() } }
@Composable fun MicButton(c: Coach, size: Dp = 60.dp, start: () -> Unit) { val a = LocalApp.current; val level by a.ear.level.collectAsState(); val busy = c.at == Coach.At.LISTEN || c.at == Coach.At.THINK || c.at == Coach.At.SHOW; val glow = ink.high; Box(Modifier.drawBehind { if (c.at == Coach.At.LISTEN) drawCircle(glow.copy(alpha = .35f), this.size.minDimension * (.5f + .3f * level)) }) { Round(if (busy) Sign.STOP else Sign.MIC, if (busy) "Stop listening" else "Say it yourself", size = size, strong = c.at == Coach.At.LISTEN) { if (busy) a.sounds.stop() else start() } } }

/** What the teacher says, right under the word. */
@OptIn(ExperimentalFoundationApi::class) @Composable fun Talk(c: Coach, clock: Clock, start: () -> Unit) { val a = LocalApp.current; val g = ink; val h = LocalHapticFeedback.current; val ctx = LocalContext.current; val r = remember { BringIntoViewRequester() }; LaunchedEffect(c.at) { if (c.at != Coach.At.REST) { clock.wake(); delay(260); r.bringIntoView() } }; LaunchedEffect(c.told) { c.told?.let { h.performHapticFeedback(if (it.rate >= Rate.GOOD) HapticFeedbackType.Confirm else HapticFeedbackType.Reject) } }
    AnimatedVisibility(c.at != Coach.At.REST, enter = expandVertically(tween(280)) + fadeIn(tween(380)), exit = shrinkVertically(tween(220)) + fadeOut(tween(160))) { Column(Modifier.bringIntoViewRequester(r).padding(top = 18.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(g.deep.copy(alpha = .55f)).border(1.5.dp, g.high.copy(alpha = .45f), RoundedCornerShape(28.dp)).padding(20.dp).semantics { liveRegion = LiveRegionMode.Polite }) {
        when (c.at) {
            Coach.At.ASLEEP -> { Say("I can't listen yet", size = 22.sp, weight = 700); Say("உங்கள் உச்சரிப்பைக் கேட்கும் பகுதியை ஒரு முறை பதிவிறக்குங்கள்.", size = 15.sp, color = g.label); Quiet("The part that hears you is not on this phone. Load it once, and I will tell you how you say each word.", size = 16.sp); Spacer(Modifier.height(12.dp)); PackCard(Pack.EAR); Soft("Not now") { c.close() } }
            Coach.At.BLOCKED -> if (!c.final) { Say("I need the microphone to hear you", size = 22.sp, weight = 700); Say("உங்கள் குரலைக் கேட்க மைக்ரோஃபோன் தேவை.", size = 15.sp, color = g.label); Quiet("What you say stays on the phone.", size = 16.sp); Spacer(Modifier.height(14.dp)); Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Soft("Ask me again", on = start); Soft("Not now") { c.close() } } } else { Say("The microphone is blocked", size = 22.sp, weight = 700); Say("மைக்ரோஃபோனை அமைப்புகளில் அனுமதியுங்கள்.", size = 15.sp, color = g.label); Quiet("Allow it for Tenfold in the phone's settings. What you say stays on the phone.", size = 16.sp); Spacer(Modifier.height(14.dp)); Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Soft("Open settings") { c.close(); runCatching { ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null))) } }; Soft("Not now") { c.close() } } }
            Coach.At.LISTEN -> { Say("Your turn. Say “${c.e.word}”", size = 22.sp, weight = 700); Quiet("நீங்கள் சொல்லுங்கள்", size = 16.sp); c.told?.takeIf { it.again && it.rate != Rate.NOTHING }?.let { Spacer(Modifier.height(6.dp)); Say("${it.title} ${it.more.substringBefore(". Listen")}.", size = 16.sp, color = g.label, weight = 550) }; Spacer(Modifier.height(8.dp)); val level by a.ear.level.collectAsState(); val up by animateFloatAsState(level, tween(90), label = "level"); Canvas(Modifier.fillMaxWidth().height(54.dp)) { val n = 31; for (i in 0 until n) { val u = abs(i / (n - 1f) - .5f) * 2; val y = size.height * (.06f + .44f * up * (1 - u * u) * (.55f + .45f * sin(i * 2.3f + clock.t * 11))).coerceAtLeast(.04f); val x = size.width * (i + .5f) / n; drawLine(lerp(g.ink, g.high, 1 - u), Offset(x, center.y - y), Offset(x, center.y + y), size.width / n * .42f, StrokeCap.Round) } } }
            Coach.At.THINK -> { Say("One moment", size = 22.sp, weight = 700); Quiet("Listening to it again", size = 16.sp) }
            else -> c.told?.let { v -> Lit(when (v.rate) { Rate.NOTHING -> 0; Rate.OFF -> 1; Rate.NEAR -> 3; Rate.GOOD -> 4; Rate.SPOT -> 5 }, v.rate == Rate.SPOT); Spacer(Modifier.height(10.dp)); Title(v.title, size = 27.sp); Say(v.ta, size = 18.sp, color = g.label, weight = 550); Spacer(Modifier.height(6.dp)); Say(v.more, size = 17.sp)
                if (c.at == Coach.At.TOLD) { Spacer(Modifier.height(14.dp)); FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { Soft(if (v.rate == Rate.NOTHING) "Try now" else "Say it again", on = start); if (c.mine != null) Soft("Hear me") { a.sounds.mine(c.mine!!) }; Soft("Hear it right") { a.sounds.word(c.e) } } } } } } } }
/** Five lamps for how well it went; all five throw sparks. */
@Composable private fun Lit(n: Int, all: Boolean) { val g = ink; val x = remember(n) { Animatable(0f) }; LaunchedEffect(n) { x.animateTo(1f, tween(900, easing = LinearEasing)) }; Canvas(Modifier.fillMaxWidth().height(26.dp).semantics { contentDescription = "$n of 5" }) { for (i in 0 until 5) { val o = Offset(13.dp.toPx() + i * 34.dp.toPx(), center.y); val t = (x.value * 6 - i).coerceIn(0f, 1f); val on = i < n; if (on) drawCircle(Brush.radialGradient(listOf(g.high.copy(alpha = .6f * t), Color.Transparent), o, 22.dp.toPx()), 22.dp.toPx(), o); drawCircle(if (on) lerp(g.line, g.high, t) else g.line, 9.dp.toPx() * (if (on) 1 + .25f * sin(t * PI.toFloat()) else 1f), o)
            if (all) for (k in 0 until 7) { val b = k * 2 * PI.toFloat() / 7 + i; val d = 40.dp.toPx() * (1 - (1 - t) * (1 - t)); drawCircle(g.high.copy(alpha = (1 - t) * .9f), 2.5.dp.toPx(), o + Offset(cos(b) * d, sin(b) * d)) } } } }

/** Ten lamps on a cord, each in the light of its word: dark before it is met, dim when it is met, bright once it is remembered. */
class Lamp(val how: Float, val grade: Grade)
@Composable fun lampsOf(day: Day?): List<Lamp> { val a = LocalApp.current; val marks by a.diary.marks.collectAsState(); return (day?.words ?: List(10) { "" }).map { w -> Lamp(if (day == null || w.isEmpty()) 0f else if (w in day.done) 1f else if ((marks[w]?.met ?: 0) > 0) .5f else 0f, if (w.isEmpty()) house else gradeOf(entryOf(w)?.act)) } }
@Composable fun Lamps(l: List<Lamp>, m: Modifier = Modifier, at: Int = -1) { val how = l.map { animateFloatAsState(it.how, tween(900), label = "lamp").value }; Canvas(m.height(48.dp).semantics { contentDescription = "${l.count { it.how >= 1f }} of ${l.size} words learnt today" }) { val n = l.size; val w = size.width; fun y(x: Float) = size.height * .20f + size.height * .34f * (1 - (2 * x / w - 1).pow(2))
    val p = Path().apply { moveTo(0f, y(0f)); var x = 0f; while (x <= w) { lineTo(x, y(x)); x += w / 24 } }; drawPath(p, Color.White.copy(alpha = .38f), style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx()))
    for (i in 0 until n) { val x = w * (i + .5f) / n; val o = Offset(x, y(x) + 8.dp.toPx()); val r = min(6.5.dp.toPx(), w / n * .34f); val c = l[i].grade.high; val v = how[i]; drawLine(Color.White.copy(alpha = .38f), Offset(x, y(x)), o, 1.5.dp.toPx()); if (v > 0) drawCircle(Brush.radialGradient(listOf(c.copy(alpha = .75f * v), Color.Transparent), o, r * 3.1f), r * 3.1f, o); drawCircle(lerp(Color(0xFF3A2A30), c, .15f + .85f * v), r, o); if (v > .8f) drawCircle(Color.White.copy(alpha = .75f), r * .42f, o); if (i == at) drawCircle(Color.White, r * 1.55f, o, style = androidx.compose.ui.graphics.drawscope.Stroke(1.6.dp.toPx())) } } }

/** The sign of Tenfold at work: an English word stands in the light and throws its Tamil as a shadow on the wall. */
@Composable fun Duo(en: String, ta: String, act: String, g: Grade, clock: Clock, m: Modifier = Modifier, height: Dp = 92.dp, /** The light ends inside its place, where that is cut off. */ inside: Boolean = false, onTap: () -> Unit = {}) { val c = LocalContext.current; val face = remember { androidx.core.content.res.ResourcesCompat.getFont(c, tenfold.app.R.font.anek_tamil)!! }; val still = LocalStill.current
    BoxWithConstraints(m.fillMaxWidth().height(height * 2.9f), Alignment.BottomCenter) { val w = constraints.maxWidth.toFloat(); val h = with(LocalDensity.current) { height.toPx() }
        val shade = remember(ta, w, h) { val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { typeface = face; setFontVariationSettings("'wght' 800"); textSize = 200f }; val q = android.graphics.Path(); p.getTextPath(ta, 0, ta.length, 0f, 0f, q); val b = android.graphics.RectF(); q.computeBounds(b, true); val k = minOf(w * .88f / b.width().coerceAtLeast(1f), h * 1.45f / b.height().coerceAtLeast(1f)); q.transform(android.graphics.Matrix().apply { setTranslate(-b.centerX(), -b.bottom); postScale(k, k) }); q }
        val soft = remember(h) { android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { maskFilter = android.graphics.BlurMaskFilter(h * .035f, android.graphics.BlurMaskFilter.Blur.NORMAL) } }
        Canvas(Modifier.matchParentSize()) { val t = if (still) 9f else clock.since; val v = ((t - .5f) / 1.1f).coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }; val o = Offset(size.width * (.5f + .03f * sin(t * .5f)), size.height * .44f); val r = if (inside) minOf(size.width * .5f, size.height * .44f) else size.width * .62f
            drawCircle(Brush.radialGradient(0f to g.high.copy(alpha = .80f * v), .45f to g.high.copy(alpha = .34f * v), 1f to Color.Transparent, center = o, radius = r), r, o)
            val nc = drawContext.canvas.nativeCanvas; nc.save(); nc.translate(size.width / 2 - sin(t * .5f) * 10.dp.toPx() + 8.dp.toPx(), size.height - h * 1.02f); val s = .72f + .28f * v; nc.scale(s, s); soft.color = g.deep.toArgb(); soft.alpha = (235 * v).toInt(); nc.drawPath(shade, soft); nc.restore() }
        Perform(en, act, g, clock, height = height * .78f, onTap = onTap) } }
/** Small words whose picture everybody has. */
val PAIRS = listOf(Triple("rain", "மழை", "fall"), Triple("fire", "நெருப்பு", "burn"), Triple("tree", "மரம்", "grow"), Triple("moon", "நிலா", "glow"), Triple("wave", "அலை", "flow"), Triple("ice", "பனி", "freeze"))
