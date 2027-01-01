package tenfold.app.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import tenfold.app.*
import tenfold.core.Heard
import tenfold.core.Known

private val poses = mapOf("noun" to "noun", "verb" to "verb", "adj" to "adjective", "adv" to "adverb")
@Composable fun entryOf(word: String): Entry? { val a = LocalApp.current; return remember(word) { a.words.entry(word) } }

/** Comes up as it is scrolled into sight. */
@Composable private fun Modifier.enter(s: ScrollState, view: Int, film: Film? = null): Modifier { val come by animateFloatAsState(if (film == null || film.beat >= 5) 1f else 0f, tween(600), label = "come"); var top by remember { mutableFloatStateOf(-1f) }; val still = LocalStill.current; return onPlaced { top = it.positionInParent().y }.graphicsLayer { alpha = come; if (!still && view > 0) { val v = ((s.value + view - top) / (view * .22f)).coerceIn(0f, 1f); val e = 1 - (1 - v) * (1 - v); alpha = come * (.15f + .85f * e); translationY = (1 - e) * 70.dp.toPx() } } }

/**
 * One word, always in the same order: the word performing itself, how it is said, its meaning in English, its meaning in Tamil, and how people use it.
 */
@Composable fun Scene(e: Entry, bar: (@Composable () -> Unit)? = null, back: (() -> Unit)? = null, /** What happens when a word of today turns out to be known. */ knew: (() -> Unit)? = null, /** When sorting the word does more than that. */ sort: ((Known) -> Unit)? = null, /** While the word teaches itself. */ film: Film? = null, /** On a sheet over another app: smaller, so that the Tamil is in sight at once. */ small: Boolean = false, coach: Coach = rememberCoach(e), head: (@Composable () -> Unit)? = null) = Graded(gradeOf(e.act)) { val a = LocalApp.current; val nav = LocalNav.current; val g = ink; val clock = rememberClock(e.word); val s = rememberScrollState(); val now by a.sounds.now.collectAsState(); var view by remember { mutableIntStateOf(0) }; val marks by a.diary.marks.collectAsState(); val taste by a.diary.taste.collectAsState(); val scope = rememberCoroutineScope()
    val start = starter(coach); val low = small || lowScreen(); val pull by s.interactionSource.collectIsDraggedAsState(); LaunchedEffect(pull) { if (pull) film?.hold() }; LaunchedEffect(film?.on, film?.beat, coach.at) { clock.wake() }
    val spoken = remember { a.getSystemService(android.view.accessibility.AccessibilityManager::class.java).isTouchExplorationEnabled }; LaunchedEffect(e.word) { if (film == null && !small && !spoken && taste.self && !a.reel.on.value) { delay(650); a.sounds.word(e) } }; DisposableEffect(e.word) { onDispose { if (film == null && !a.reel.on.value) a.sounds.stop() } }; LaunchedEffect(s.isScrollInProgress) { clock.wake() }
    Column(Modifier.fillMaxSize().sky(e.act, g, clock).imePadding().onSizeChanged { view = it.height }) { Box(Modifier.weight(1f)) {
        Column(Modifier.fillMaxSize().veil(s, if (back != null || head != null) 56.dp else 0.dp).verticalScroll(s).statusBarsPadding().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) { Column(Modifier.column()) {
            Spacer(Modifier.height(if (back != null || head != null) (if (low) 50.dp else 58.dp) else 34.dp))
            // 1. The word. It moves slower than the page.
            Perform(e.word, e.act, g, clock, Modifier.graphicsLayer { translationY = s.value * .35f; alpha = 1 - (s.value / (view * .5f + 1)).coerceIn(0f, .8f) }, if (low) 62.dp else 112.dp, said = { if (now?.key == e.word) now!!.share else -1f }, heard = coach.light) { a.sounds.word(e) }
            // 2. How it is said.
            Row(Modifier.beat(film, 1).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) { Round(Sign.SPEAKER, "Hear ${e.word}", size = 60.dp, strong = true) { clock.wake(); a.sounds.word(e) }
                Column(Modifier.weight(1f)) { if (e.say.isNotEmpty()) Say(said(e.say, g), size = 24.sp); if (e.ipa.isNotEmpty()) Say(e.ipa, size = 15.sp, color = g.soft, font = Phon); if (a.sounds.silent()) Quiet("The sound is off", size = 14.sp) }; MicButton(coach, start = start) }; Talk(coach, clock, start)
            Spacer(Modifier.height(if (low) 18.dp else 30.dp))
            // 3. What it means, in English.
            val first = e.senses.firstOrNull(); if (first != null) Column(Modifier.beat(film, 2).fillMaxWidth()) { Say(poses[first.pos] ?: first.pos, size = 15.sp, color = g.label, weight = 700); Spacer(Modifier.height(4.dp)); Tale("en", first.en, 25.sp, 550) }
            // 4. In Tamil.
            if (e.ta.isNotEmpty() || !first?.ta.isNullOrEmpty()) { Spacer(Modifier.height(if (low) 16.dp else 26.dp)); Column(Modifier.beat(film, 3).fillMaxWidth()) { Say("தமிழில்", size = 15.sp, color = g.label, weight = 700); Spacer(Modifier.height(4.dp)); if (e.ta.isNotEmpty()) Tale("ta", e.ta, 27.sp, 700); if (!first?.ta.isNullOrEmpty() && first!!.ta != e.ta) { Spacer(Modifier.height(6.dp)); Tale("ta2", first.ta, 19.sp, 400) } } }
            if (e.ta.isEmpty() && first?.ta.isNullOrEmpty()) { Spacer(Modifier.height(22.dp)); Quiet("There is no Tamil for this word yet.", size = 16.sp) }
            // 5. In the world.
            if (e.lines.isNotEmpty()) { Spacer(Modifier.height(34.dp)); Part("In the world", Modifier.beat(film, 4)); e.lines.forEachIndexed { i, l -> Quote(l, e.word, "l$i", now?.takeIf { it.key == "l$i" }?.share ?: -1f, if (film == null) Modifier.enter(s, view, film) else Modifier.beat(film, if (i == 0) 4 else 5)) { a.sounds.text("l$i", l.en) } } }
            if (e.senses.size > 1) { Spacer(Modifier.height(30.dp)); Column(Modifier.enter(s, view, film).fillMaxWidth(), Arrangement.spacedBy(14.dp)) { Part("It can also mean"); for (x in e.senses.drop(1)) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { Box(Modifier.padding(top = 9.dp).size(7.dp).background(g.high, CircleShape)); Column { Say(x.en, size = 18.sp); if (x.ta.isNotEmpty()) Say(x.ta, size = 16.sp, color = g.soft) } } } }
            // More to hold on to.
            val syn = e.senses.flatMap { it.syn }.distinct().filter { it != e.word }.take(8); val ant = e.senses.flatMap { it.ant }.distinct().take(5)
            if (syn.isNotEmpty() || ant.isNotEmpty()) { Spacer(Modifier.height(30.dp)); Column(Modifier.enter(s, view, film)) { if (syn.isNotEmpty()) { Part("Words near it"); Links(syn) }; if (ant.isNotEmpty()) { Spacer(Modifier.height(16.dp)); Part("Its opposite"); Links(ant) } } }
            if (e.origin.isNotEmpty()) { Spacer(Modifier.height(30.dp)); Column(Modifier.enter(s, view, film).fillMaxWidth()) { Part("Where it comes from"); Say(e.origin, size = 17.sp) } }
            Spacer(Modifier.height(30.dp)); Mine(e, Modifier.enter(s, view, film))
            Spacer(Modifier.height(30.dp)); Column(Modifier.enter(s, view, film).fillMaxWidth()) { Part("How well do you know it?"); val k = marks[e.word]?.known ?: a.diary.known(e.word, e.zipf); FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { Chip("New", k == Known.NEW) { if (sort != null) sort(Known.NEW) else a.diary.say(e.word, Known.NEW) }; Chip("Half known", k == Known.HALF) { if (sort != null) sort(Known.HALF) else a.diary.say(e.word, Known.HALF) }; Chip("Known", k == Known.KNOWN) { if (sort != null) sort(Known.KNOWN) else if (knew != null) knew() else a.diary.say(e.word, Known.KNOWN) } }
                if (e.how == 1 || e.senses.any { it.how == 1 }) { Spacer(Modifier.height(18.dp)); Quiet(if (e.how >= 2) "The Tamil words were written by people. The longer Tamil meanings were translated by a machine." else "The Tamil on this page was translated by a machine.", size = 13.sp) }; if (e.rec.isNotEmpty()) Quiet("Voice: ${e.rec}", size = 13.sp) }
            Spacer(Modifier.height(46.dp)) } }
        if (head != null) head() else if (back != null) Row(Modifier.statusBarsPadding().padding(horizontal = 14.dp, vertical = 6.dp)) { Round(Sign.BACK, "Back", size = 48.dp, on = back) } }
        if (bar != null) Box(Modifier.fillMaxWidth().background(g.deep).then(if (LocalHome.current) Modifier else Modifier.navigationBarsPadding()).padding(horizontal = 18.dp, vertical = 12.dp), Alignment.Center) { Box(Modifier.column()) { bar() } } else Spacer(Modifier.navigationBarsPadding()) } }
@Composable fun rememberCoach(e: Entry): Coach { val a = LocalApp.current; val c = remember(e.word) { Coach(a, e) }; DisposableEffect(c) { onDispose { c.close() } }; val front = LocalFront.current; val life by androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState(); val seen = front && life.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED); androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_STOP) { c.away() }; LaunchedEffect(seen) { if (!seen) c.away() }; return c }
/** The stressed part of the respelling stands in light. */
private fun said(s: String, g: Grade) = buildAnnotatedString { s.split('-').forEachIndexed { i, x -> if (i > 0) withStyle(SpanStyle(g.soft)) { append(" · ") }; val loud = x.any { it.isLetter() } && x == x.uppercase(); withStyle(SpanStyle(if (loud) g.label else g.ink, fontWeight = FontWeight(if (loud) 700 else 550))) { append(x.lowercase()) } } }
/** A text that is read aloud when touched, and lights up as it is spoken. */
@Composable private fun Tale(key: String, text: String, size: TextUnit, weight: Int) { val a = LocalApp.current; val now by a.sounds.now.collectAsState(); val g = ink; val share = now?.takeIf { it.key == key }?.share; val ta = text.any { it in '\u0B80'..'\u0BFF' }
    BasicText(buildAnnotatedString { if (share == null) append(text) else { val k = (share * text.length * 1.04f).toInt().coerceIn(0, text.length); withStyle(SpanStyle(g.high)) { append(text.take(k)) }; append(text.drop(k)) } }, Modifier.fillMaxWidth().tap("Hear it") { a.sounds.text(key, text) }, TextStyle(g.ink, size, FontWeight(weight), fontFamily = if (ta) Tamil else Read, lineHeight = size * if (ta) 1.45f else 1.3f)) }
@Composable private fun Quote(l: Line, word: String, key: String, share: Float, m: Modifier, on: () -> Unit) { val g = ink; val stem = word.dropLast(if (word.length > 4 && word.last() in "ey") 1 else 0)
    val text = remember(l, share) { buildAnnotatedString { var i = 0; for (r in Regex("(?i)\\b${Regex.escape(stem)}\\w{0,5}\\b").findAll(l.en)) { append(l.en.substring(i, r.range.first)); withStyle(SpanStyle(g.label, fontWeight = FontWeight(700))) { append(r.value) }; i = r.range.last + 1 }; append(l.en.substring(i)); if (share >= 0) addStyle(SpanStyle(g.high), 0, (share * length * 1.04f).toInt().coerceIn(0, length)) } }
    Row(m.fillMaxWidth().tap("Hear it", on = on).padding(vertical = 13.dp), Arrangement.spacedBy(16.dp)) { Box(Modifier.padding(top = 6.dp).width(3.dp).height(26.dp).background(g.high)); Column(Modifier.weight(1f)) { Say(text, size = 20.sp); if (l.ta.isNotEmpty()) { Spacer(Modifier.height(4.dp)); Say(l.ta, size = 16.sp, color = g.soft) } } } }
@Composable private fun Links(l: List<String>) { val a = LocalApp.current; val nav = LocalNav.current; FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { for (w in l) { val there = remember(w) { a.words.zipf(w) != null }; if (there) Chip(w, false) { nav.go(Page.Word(w)) } else Box(Modifier.heightIn(min = 44.dp).padding(horizontal = 6.dp), Alignment.Center) { Say(w, size = 15.sp, color = ink.soft) } } } }

/** Runs with true when the microphone may be used; asks for it first where needed. */
@Composable fun microphone(then: (Boolean) -> Unit): () -> Unit { val c = LocalContext.current; val l = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { then(it) }; return { if (c.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED) then(true) else l.launch(android.Manifest.permission.RECORD_AUDIO) } }

/** A sentence of one's own keeps a word better than any other. */
@Composable private fun Mine(e: Entry, m: Modifier) { val a = LocalApp.current; val own by a.diary.own.collectAsState(); val l = own.filter { it.word == e.word }; var t by remember { mutableStateOf("") }; val keys = LocalSoftwareKeyboardController.current; val focus = LocalFocusManager.current
    Column(m.fillMaxWidth()) { Part("Your own sentence"); for (o in l) Say("“${o.text}”", Modifier.padding(bottom = 10.dp), 19.sp)
        fun keep() { if (t.isNotBlank()) { a.diary.add(Own(e.word, t.trim().take(400), System.currentTimeMillis())); t = ""; keys?.hide(); focus.clearFocus() } }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) { Write(t, { t = it }, "Put ${e.word} into your day", Modifier.weight(1f), ImeAction.Done, ::keep); if (t.isNotBlank()) Round(Sign.CHECK, "Keep it", strong = true, on = ::keep) } } }
@Composable fun Write(t: String, set: (String) -> Unit, hint: String, m: Modifier = Modifier, action: ImeAction = ImeAction.Search, done: () -> Unit = {}) { val g = ink; BasicTextField(t, set, m.heightIn(min = 54.dp).background(g.ink.copy(alpha = .1f), RoundedCornerShape(27.dp)).padding(horizontal = 20.dp, vertical = 14.dp).semantics { contentDescription = hint }, textStyle = TextStyle(g.ink, 18.sp, fontFamily = if (t.any { it in '\u0B80'..'\u0BFF' }) Tamil else Read), cursorBrush = SolidColor(g.high), singleLine = action == ImeAction.Search, keyboardOptions = KeyboardOptions(imeAction = action, capitalization = if (action == ImeAction.Search) KeyboardCapitalization.None else KeyboardCapitalization.Sentences), keyboardActions = KeyboardActions(onAny = { done() })) { f -> Box(contentAlignment = Alignment.CenterStart) { if (t.isEmpty()) Say(hint, size = 18.sp, color = g.soft, lines = 1); f() } } }

@Composable fun WordPage(word: String) { val a = LocalApp.current; val nav = LocalNav.current; val e = entryOf(word); if (e == null) { Sheet("Not here") { Say("“$word” is not in the dictionary.") }; return }; val today by a.days.today.collectAsState(null); val wishes by a.diary.wishes.collectAsState(); val marks by a.diary.marks.collectAsState()
    val scope = rememberCoroutineScope(); val mine = today?.let { word in it.words && word !in it.done } == true; var gone by remember { mutableStateOf<Pair<String, String?>?>(null) }; Scene(e, back = { nav.back() }, sort = { k -> scope.launch(Dispatchers.Default) { val g = gone; if (k == Known.KNOWN && mine) gone = word to a.days.swap(word) else { /* Not known after all: it takes its place among today's words again. */ if (k != Known.KNOWN && g != null) { a.days.back(word, g.second); gone = null }; a.diary.say(word, k) } } }, bar = if (today?.words?.contains(word) == true && (marks[word]?.met ?: 0) == 0L) { { Main("Got it", Modifier.fillMaxWidth()) { a.days.meet(word); nav.back() } } } else if (today?.words?.contains(word) != true && marks[word]?.met ?: 0 == 0L) { { val on = word in wishes; Soft(if (on) "Coming in the next days. Touch to undo" else "Teach me this soon", Modifier.fillMaxWidth()) { a.diary.wish(word, !on) } } } else null) }
