package tenfold.app.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.hapticfeedback.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import tenfold.app.*
import tenfold.core.Heard
import tenfold.core.Grade as Recall

/** A sitting: words are met, and a few scenes later asked again. */
@Composable fun Show(only: List<String>?) { val a = LocalApp.current; val nav = LocalNav.current; val sit = remember { Sitting(a, only) }; var n by remember { mutableIntStateOf(0) }; var step by remember { mutableStateOf(sit.now) }; val still = LocalStill.current; val scope = rememberCoroutineScope()
    fun on() { step = sit.now; n++ }
    AnimatedContent(n to step, transitionSpec = { if (still) (fadeIn(tween(120)) togetherWith fadeOut(tween(120))) else (fadeIn(tween(420, 60)) + scaleIn(tween(620, easing = EaseOutCubic), 1.12f)) togetherWith (fadeOut(tween(260)) + scaleOut(tween(360), .94f)) }, label = "show") { (k, s) -> CompositionLocalProvider(LocalFront provides (LocalFront.current && k == n)) { Box(Modifier.fillMaxSize()) { val e = s?.let { entryOf(it.word) }
        when { s == null -> Curtain(sit, only != null); e == null -> LaunchedEffect(Unit) { sit.next(); on() }
            s is Meet -> { val heard = remember { mutableStateOf<BooleanArray?>(null) }; CompositionLocalProvider(LocalHeard provides heard) { Box(Modifier.padding(top = 0.dp)) { Scene(e, back = { nav.back() }, bar = { Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Soft("I knew this", Modifier.weight(1f)) { scope.launch { val x = withContext(Dispatchers.Default) { a.days.swap(e.word) }; sit.swap(x); on() } }; Main("Got it", Modifier.weight(1f)) { a.days.meet(e.word); sit.next(); on() } } }) } } }
            s is Ask -> Question(s, e, sit, { nav.back() }) { sit.answered(it); on() } }
        if (s != null) Strip(sit.past.toFloat() / sit.total.coerceAtLeast(1), Modifier.align(Alignment.TopCenter)) } } } }
@Composable private fun Strip(x: Float, m: Modifier) { val v by animateFloatAsState(x, tween(600), label = "strip"); val g = house; Canvas(m.statusBarsPadding().padding(start = 78.dp, end = 24.dp, top = 28.dp).fillMaxWidth().height(4.dp).semantics { progressBarRangeInfo = ProgressBarRangeInfo(x, 0f..1f) }) { drawLine(Color.White.copy(alpha = .22f), Offset(0f, size.height / 2), Offset(size.width, size.height / 2), size.height, StrokeCap.Round); if (v > 0) drawLine(g.ink, Offset(0f, size.height / 2), Offset(size.width * v, size.height / 2), size.height, StrokeCap.Round) } }

private enum class Said { NONE, RIGHT, WRONG }
@Composable private fun Question(q: Ask, e: Entry, sit: Sitting, back: () -> Unit, next: (Boolean) -> Unit) = Graded(gradeOf(e.act)) { val a = LocalApp.current; val g = ink; val clock = rememberClock(q); var kind by remember { mutableStateOf(q.kind) }; var said by remember { mutableStateOf(Said.NONE) }; var chosen by remember { mutableStateOf("") }; val h = LocalHapticFeedback.current; val now by a.sounds.now.collectAsState(); val heard = remember { mutableStateOf<BooleanArray?>(null) }; val taste by a.diary.taste.collectAsState()
    val options = remember { (Sitting.others(a, e) + e).shuffled() }; val gap = remember { Sitting.gap(e) }
    fun say(ok: Boolean, soft: Boolean = false) { if (said != Said.NONE) return; said = if (ok) Said.RIGHT else Said.WRONG; h.performHapticFeedback(if (ok) HapticFeedbackType.Confirm else HapticFeedbackType.Reject); a.days.answer(e.word, if (!ok) Recall.FORGOT else if (q.again || soft) Recall.HARD else Recall.GOOD); clock.again(); if (taste.self) a.sounds.word(e) }
    LaunchedEffect(kind) { if (kind == Kind.SOUND) { delay(500); a.sounds.word(e) } }; LaunchedEffect(said) { if (said == Said.RIGHT) { delay(2100); next(true) } }; DisposableEffect(Unit) { onDispose { if (!a.reel.on.value) a.sounds.stop() } }
    Column(Modifier.fillMaxSize().sky(if (said == Said.NONE) "" else e.act, g, clock, if (said == Said.NONE) .45f else 1.1f)) { Row(Modifier.statusBarsPadding().padding(horizontal = 14.dp, vertical = 6.dp)) { Round(Sign.CLOSE, "Close", size = 48.dp, on = back) }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp), Arrangement.Center, Alignment.CenterHorizontally) { Column(Modifier.column()) {
            if (said != Said.NONE) { Quiet(if (said == Said.RIGHT) praise(e.word) else "Not yet. It was", size = 17.sp); Perform(e.word, e.act, g, clock, height = 104.dp, said = { if (now?.key == e.word) now!!.share else -1f }); if (e.say.isNotEmpty()) Quiet(e.say.lowercase().replace("-", " · "), size = 18.sp); Spacer(Modifier.height(16.dp)); Say(e.meaning, size = 22.sp, weight = 550); if (e.short.isNotEmpty()) { Spacer(Modifier.height(8.dp)); Say(e.short, size = 21.sp) }; if (said == Said.WRONG && gap != null) { Spacer(Modifier.height(14.dp)); Quiet(gap.first + gap.second + gap.third, size = 17.sp) }; Spacer(Modifier.height(24.dp)) }
            else { when (kind) {
                    Kind.WORD -> { Quiet("What does it mean?", size = 17.sp); Perform(e.word, "still", g, clock, height = 96.dp, said = { if (now?.key == e.word) now!!.share else -1f }) { a.sounds.word(e) } }
                    Kind.GAP -> { Quiet("Which word is missing?", size = 17.sp); Spacer(Modifier.height(14.dp)); Say(gap!!.first + "_____" + gap.third, size = 27.sp, weight = 550); Spacer(Modifier.height(26.dp)) }
                    Kind.SOUND -> { Quiet("What did you hear?", size = 17.sp); Spacer(Modifier.height(20.dp)); Wave(now?.key == e.word, clock) { a.sounds.word(e) }; Spacer(Modifier.height(28.dp)) }
                    Kind.TAMIL -> { Quiet("Which word says this?", size = 17.sp); Spacer(Modifier.height(14.dp)); Say(e.short, size = 32.sp, weight = 700); Spacer(Modifier.height(26.dp)) }
                    Kind.SPELL -> { Quiet("Spell the word that means", size = 17.sp); Spacer(Modifier.height(10.dp)); Say(e.meaning, size = 23.sp, weight = 550); if (e.short.isNotEmpty()) Say(e.short, size = 19.sp, color = g.soft); Spacer(Modifier.height(22.dp)) }
                    Kind.SPEAK -> { Quiet("Say this word", size = 17.sp); Perform(e.word, "still", g, clock, height = 100.dp, heard = heard.value) { a.sounds.word(e) }; Say(e.meaning, size = 19.sp, color = g.soft); Spacer(Modifier.height(24.dp)) } }
                when (kind) { Kind.SPELL -> Spell(e.word) { ok -> say(ok) }; Kind.SPEAK -> Speak(e, heard, { say(true, it) }) { kind = Kind.WORD }
                    else -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { for (o in options) { val text = if (kind == Kind.WORD) o.meaning else o.word; Box(Modifier.fillMaxWidth().heightIn(min = 62.dp).tap(shape = RoundedCornerShape(22.dp)) { chosen = o.word; say(o.word == e.word) }.background(g.ink.copy(alpha = .11f)).padding(horizontal = 20.dp, vertical = 14.dp), Alignment.CenterStart) { Say(text, size = if (kind == Kind.WORD) 17.sp else 23.sp, weight = 550, lines = 4) } }; Box(Modifier.fillMaxWidth().heightIn(min = 52.dp).tap { say(false) }, Alignment.Center) { Say("I don't remember", size = 16.sp, color = g.soft) } } }
                Spacer(Modifier.height(20.dp)) } } }
        if (said == Said.WRONG) Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 18.dp, vertical = 12.dp), Alignment.Center) { Main("It comes back in a moment", Modifier.column()) { next(false) } } else Spacer(Modifier.navigationBarsPadding().height(12.dp)) } }
private fun praise(w: String) = listOf("Yes.", "Exactly.", "It stayed.", "You have it.", "That is it.", "Still there.")[(w.hashCode() and 0xffff) % 6]

/** The sound as something to touch. */
@Composable private fun Wave(on: Boolean, clock: Clock, tap: () -> Unit) { val g = ink; val up by animateFloatAsState(if (on) 1f else .16f, tween(180), label = "wave"); Canvas(Modifier.fillMaxWidth().height(120.dp).tap("Hear it again", on = tap).semantics { contentDescription = "Hear it again" }) { val n = 33; for (i in 0 until n) { val u = i / (n - 1f) - .5f; val v = kotlin.math.abs(kotlin.math.sin(i * 1.7f + clock.t * 9) * .6f + kotlin.math.sin(i * .63f - clock.t * 6) * .4f); val y = size.height * (.05f + .45f * v * up * (1 - 3 * u * u)); val x = size.width * (i + .5f) / n; drawLine(androidx.compose.ui.graphics.lerp(g.ink, g.high, v), Offset(x, center.y - y), Offset(x, center.y + y), size.width / n * .46f, StrokeCap.Round) } } }

/** Letters to put in order. */
@Composable private fun Spell(word: String, done: (Boolean) -> Unit) { val g = ink; val tiles = remember { word.toList().let { l -> var x = l.shuffled(); var k = 0; while (x == l && k++ < 5) x = l.shuffled(); x } }; val used = remember { mutableStateListOf<Int>() }; var slips by remember { mutableIntStateOf(0) }; val shake = remember { Animatable(0f) }; val scope = rememberCoroutineScope()
    fun put(i: Int) { if (i in used) return; used += i; if (used.size == word.length) { if (used.map { tiles[it] }.joinToString("") == word) done(true) else { slips++; if (slips >= 2) done(false) else scope.launch { repeat(3) { shake.animateTo(12f, tween(50)); shake.animateTo(-12f, tween(50)) }; shake.animateTo(0f); used.clear() } } } }
    Column(horizontalAlignment = Alignment.CenterHorizontally) { Row(Modifier.fillMaxWidth().graphicsLayer { translationX = shake.value * density }.semantics { contentDescription = "Written: " + used.map { tiles[it] }.joinToString("") }, Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)) { for (i in word.indices) Column(Modifier.weight(1f).widthIn(max = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) { Say(used.getOrNull(i)?.let { tiles[it].toString() } ?: " ", size = if (word.length > 9) 24.sp else 32.sp, font = Tall, tight = true); Box(Modifier.fillMaxWidth().height(3.dp).background(if (i < used.size) g.high else g.line)) } }
        Spacer(Modifier.height(26.dp)); FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) { tiles.forEachIndexed { i, c -> val gone = i in used; Box(Modifier.size(54.dp).alpha(if (gone) .22f else 1f).tap("Letter $c", enabled = !gone, shape = RoundedCornerShape(16.dp)) { put(i) }.background(g.ink.copy(alpha = .16f)), Alignment.Center) { Say(c.toString(), size = 26.sp, weight = 700, tight = true) } } }
        Spacer(Modifier.height(14.dp)); Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Soft("Undo", enabled = used.isNotEmpty()) { used.removeAt(used.lastIndex) }; Soft("I don't remember") { done(false) } } } }

@Composable private fun Speak(e: Entry, heard: MutableState<BooleanArray?>, done: (Boolean) -> Unit, other: () -> Unit) { val a = LocalApp.current; val g = ink; val scope = rememberCoroutineScope(); val level by a.ear.level.collectAsState(); var busy by remember { mutableIntStateOf(0) }; var tries by remember { mutableIntStateOf(0) }; var note by remember { mutableStateOf("Touch, then say it") }; var job by remember { mutableStateOf<Job?>(null) }; DisposableEffect(Unit) { onDispose { job?.cancel() } }
    val ask = microphone { ok -> if (!ok) other() else job = scope.launch { busy = 1; note = "Listening"; heard.value = null; val pcm = a.ear.listen(); if (pcm == null) { busy = 0; note = "I heard nothing. Once more?"; return@launch }; busy = 2; note = "One moment"; val r = Heard.compare(e.word, a.ear.understand(pcm)); heard.value = r.letters; busy = 0; tries++; if (r.good) { note = "Clear"; delay(900); done(tries > 1) } else note = if (r.best.isEmpty()) "That was not clear. Once more?" else "I heard “${r.best}”. The bright letters were clear." } }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) { Box(Modifier.drawBehind { if (busy == 1) drawCircle(g.high.copy(alpha = .3f), size.minDimension * (.52f + .35f * level)) }) { Round(Sign.MIC, "Say it", size = 92.dp, strong = true) { if (busy == 0) ask() } }; Spacer(Modifier.height(14.dp)); Say(note, align = TextAlign.Center); Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Soft("Hear it") { if (busy == 0) a.sounds.word(e) }; Soft(if (tries >= 2) "Good enough" else "Not now") { if (tries >= 2) done(true) else other() } } } }

/** The end of a sitting: the light comes through the iris, and the names roll. */
@Composable private fun Curtain(sit: Sitting, extra: Boolean) { val a = LocalApp.current; val nav = LocalNav.current; val day = remember { a.days.today() }; val clock = rememberClock(calm = 20f); val list = day.words.mapNotNull { entryOf(it) }; val full = day.full; var open by remember { mutableFloatStateOf(.1f) }; LaunchedEffect(Unit) { delay(350); open = .16f + .7f * day.done.size / 10f }; val still = LocalStill.current
    val s = rememberScrollState(); Column(Modifier.fillMaxSize().sky("glow", house, clock, if (full) 1.2f else .7f)) { Column(Modifier.weight(1f).fillMaxWidth().veil(s).verticalScroll(s).statusBarsPadding().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) { Spacer(Modifier.height(30.dp)); Iris(list.map { Blade(if (it.word in day.done) 1f else .4f, gradeOf(it.act)) }, open, Modifier.fillMaxWidth(.72f).widthIn(max = 320.dp).aspectRatio(1f), clock); Spacer(Modifier.height(26.dp))
        Title(if (extra) "Held on to." else if (full) "Ten of ten." else "${day.done.size} of ten.", size = 40.sp); Spacer(Modifier.height(8.dp)); Say(when { extra -> "${sit.won.distinct().size} words will stay longer now."; full -> "Ten words you did not have this morning."; else -> "The others wait for you. Come back in a while, that is when it works best." }, color = house.soft, align = TextAlign.Center); Spacer(Modifier.height(30.dp))
        (if (extra) sit.won.distinct().mapNotNull { entryOf(it) } else list.filter { it.word in day.done }).forEachIndexed { i, e -> val t = if (still) 1f else ((clock.t - .8f - .22f * i) / .7f).coerceIn(0f, 1f); Row(Modifier.fillMaxWidth().graphicsLayer { alpha = t; translationY = (1 - t) * 40.dp.toPx() }.padding(vertical = 5.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) { Say(e.word, Modifier.weight(1f), 26.sp, gradeOf(e.act).high.let { androidx.compose.ui.graphics.lerp(it, house.ink, .35f) }, font = Tall, align = TextAlign.End, tight = true); Say(e.short.ifEmpty { e.meaning }, Modifier.weight(1f), 15.sp, house.soft, lines = 2) } }
        Spacer(Modifier.height(20.dp)) }
        Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 18.dp, vertical = 12.dp), Alignment.Center) { Main("Lights on", Modifier.column()) { nav.home() } } } }
