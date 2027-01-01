package tenfold.app.ui

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import tenfold.app.*
import tenfold.core.*

/** The whole dictionary: search in English or Tamil, or leaf through it by how well the words are known. */
@Composable fun Words() { val a = LocalApp.current; val nav = LocalNav.current; val clock = rememberClock(calm = 5f); var text by remember { mutableStateOf("") }; var only by remember { mutableStateOf<Known?>(null) }; val marks by a.diary.marks.collectAsState(); val taste by a.diary.taste.collectAsState(); val scope = rememberCoroutineScope(); val keys = LocalSoftwareKeyboardController.current
    class Shelf(val ids: IntArray, val counts: IntArray, val dial: List<Pair<Char, Int>>)
    val shelf by produceState<Shelf?>(null, only, marks, taste.level) { value = withContext(Dispatchers.Default) { val x = a.words.index; val own = android.util.SparseArray<Known>(); for (m in marks.values) a.words.id(m.word)?.let { own.put(it, m.known) }; val some = own.size() > 0; val counts = IntArray(4); val ids = x.id; val zs = x.z; val cs = x.first; val out = IntArray(ids.size); var n = 0; val dial = ArrayList<Pair<Char, Int>>(); val seen = BooleanArray(26)
        /* The same as Level.guess, for all at once. */ val h = (taste.level - Level.EDGE).toFloat(); val f = (taste.level + Level.EDGE).toFloat(); val want = only?.ordinal ?: -1
        for (i in ids.indices) { val z = zs[i]; var k = if (z >= f) 2 else if (z >= h) 1 else 0; if (some) own.get(ids[i])?.let { k = it.ordinal }; counts[k]++; if (want < 0 || k == want) { val c = cs[i].code or 32; val q = c - 97; if (q in 0..25 && !seen[q]) { seen[q] = true; dial += (c - 32).toChar() to n }; out[n++] = ids[i] } }; counts[3] = ids.size; Shelf(out.copyOf(n), counts, dial) } }
    val hits by produceState<Pair<String, List<Item>>?>(null, text) { value = if (text.isBlank()) null else { delay(60); text to withContext(Dispatchers.IO) { a.words.search(text) } } }; val found = hits?.takeIf { text.isNotBlank() }?.second; val old = hits?.first != text
    val voice = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r -> if (r.resultCode == Activity.RESULT_OK) r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { text = it } }; val ear by a.ear.ready.collectAsState(); val level by a.ear.level.collectAsState(); var busy by remember { mutableStateOf(false) }; val c = LocalContext.current
    var note by remember { mutableStateOf("") }; val listen = microphone { if (!it) note = "The microphone is blocked. You can allow it in the phone's settings for Tenfold." else scope.launch { busy = true; note = ""; a.sounds.stop(); try { val w = a.ear.listen()?.let { a.ear.understand(it) }.orEmpty().trim().trimEnd('.', '?', '!').lowercase(); if (w.isEmpty()) note = "I did not hear a word. Touch the microphone and try again." else text = a.words.base(w) ?: w } finally { busy = false } } }
    Column(Modifier.fillMaxSize().sky("", house, clock, .42f).statusBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.column().padding(horizontal = 18.dp).padding(top = 14.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) { Write(text, { text = it }, "Search in English or தமிழ்", Modifier.weight(1f)) { keys?.hide() }; if (text.isNotEmpty()) Round(Sign.CLOSE, "Clear") { text = "" } else Round(Sign.MIC, if (busy) "Listening" else "Search by voice", Modifier.drawBehind { if (busy) drawCircle(house.high.copy(alpha = .4f), size.minDimension * (.5f + .3f * level)) }) { if (busy) return@Round; if (ear) listen() else runCatching { voice.launch(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_WEB_SEARCH).putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")) }.onFailure { nav.go(Page.Voices) } } }
        if (busy || note.isNotEmpty()) Say(if (busy) "I'm listening. Say a word." else note, Modifier.column().padding(horizontal = 24.dp).padding(top = 10.dp).semantics { liveRegion = LiveRegionMode.Polite }, 16.sp, house.label); LaunchedEffect(text) { if (text.isNotEmpty()) note = "" }
        val list = found
        if (list != null) { if (list.isEmpty()) Column(Modifier.column().padding(28.dp)) { Say("Nothing begins with “$text”.", size = 19.sp); Spacer(Modifier.height(6.dp)); Quiet("Try fewer letters, or another spelling.") } else LazyColumn(Modifier.weight(1f).column().imePadding().graphicsLayer { alpha = if (old) .35f else 1f }, contentPadding = PaddingValues(vertical = 12.dp)) { items(list, { it.id }) { Entry1(it, marks[it.word]?.known ?: Level.guess(it.zipf, taste.level)) } } }
        else if (text.isNotBlank()) Box(Modifier.weight(1f).padding(28.dp)) { var slow by remember { mutableStateOf(false) }; LaunchedEffect(Unit) { delay(500); slow = true }; if (slow) Quiet("Looking it up", size = 17.sp) } else { val s = shelf; Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 14.dp), Arrangement.spacedBy(8.dp)) { fun n(i: Int) = s?.let { "%,d".format(it.counts[i]) }.orEmpty()
                Chip("All ${n(3)}", only == null) { only = null }; Chip("New ${n(0)}", only == Known.NEW) { only = Known.NEW }; Chip("Half known ${n(1)}", only == Known.HALF) { only = Known.HALF }; Chip("Known ${n(2)}", only == Known.KNOWN) { only = Known.KNOWN } }
            if (s != null) Row(Modifier.weight(1f)) { val at = rememberLazyListState(); LaunchedEffect(only) { at.scrollToItem(0) }
                LazyColumn(Modifier.weight(1f), at, contentPadding = PaddingValues(bottom = 20.dp)) { items(s.ids.size, { s.ids[it] }) { i -> a.words.item(s.ids[i])?.let { x -> Entry1(x, marks[x.word]?.known ?: Level.guess(x.zipf, taste.level)) } } }
                var hit by remember { mutableStateOf<Char?>(null) }; val h = LocalHapticFeedback.current
                BoxWithConstraints(Modifier.width(34.dp).fillMaxHeight().padding(bottom = 10.dp).pointerInput(s) { awaitEachGesture { fun go(y: Float) { val k = (y / size.height * s.dial.size).toInt().coerceIn(0, (s.dial.size - 1).coerceAtLeast(0)); s.dial.getOrNull(k)?.let { (ch, n) -> if (ch != hit) { hit = ch; h.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove); scope.launch { at.scrollToItem(n) } } } }; val d = awaitFirstDown(); go(d.position.y); while (true) { val e = awaitPointerEvent(); val p = e.changes.first(); if (!p.pressed) break; p.consume(); go(p.position.y) }; hit = null } }) { val step = maxOf(1, kotlin.math.ceil(s.dial.size * 17f / maxHeight.value).toInt()); Column(Modifier.fillMaxSize().clearAndSetSemantics { contentDescription = "Jump to a letter"; customActions = s.dial.map { (ch, n) -> CustomAccessibilityAction("$ch") { scope.launch { at.scrollToItem(n) }; true } } }, Arrangement.SpaceEvenly, Alignment.CenterHorizontally) { s.dial.forEachIndexed { i, (ch, _) -> if (i % step == 0) Say(ch.toString(), size = with(LocalDensity.current) { (if (ch == hit) 20.dp else 11.dp).toSp() }, color = if (ch == hit) house.high else house.soft, weight = 700, tight = true) } } } }
            // The first look takes a moment: today's words stand there meanwhile.
            else Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) { Quiet("Opening 55,000 words. Yours of today:", Modifier.padding(horizontal = 22.dp, vertical = 6.dp), size = 16.sp); val days by a.diary.days.collectAsState(); val mine by produceState(emptyList<Item>(), days) { value = withContext(Dispatchers.Default) { days["${dayOf()}"]?.words.orEmpty().mapNotNull { a.words.id(it)?.let(a.words::item) } } }; mine.forEach { Entry1(it, marks[it.word]?.known ?: Level.guess(it.zipf, taste.level)) } } } } }

/** One line of the dictionary. The mark in front says how well it is known. */
@Composable fun Entry1(x: Item, k: Known) { val nav = LocalNav.current; val g = gradeOf(x.act.takeIf { it != "still" }); val i = house; Row(Modifier.fillMaxWidth().tap { nav.go(Page.Word(x.word)) }.padding(horizontal = 22.dp, vertical = 11.dp).semantics { stateDescription = when (k) { Known.NEW -> "new"; Known.HALF -> "half known"; Known.KNOWN -> "known" } }, Arrangement.spacedBy(15.dp), Alignment.CenterVertically) {
    Canvas(Modifier.size(15.dp)) { val c = lerp(g.high, i.ink, .15f); if (k != Known.NEW) drawArc(c, -90f, if (k == Known.KNOWN) 360f else 180f, true); drawCircle(c, size.minDimension / 2 - 1.dp.toPx(), style = androidx.compose.ui.graphics.drawscope.Stroke(1.6.dp.toPx())) }
    Column(Modifier.weight(1f)) { Say(x.word, size = 20.sp, weight = 700, lines = 1); Say(x.ta.ifEmpty { x.first }, size = 16.sp, color = i.soft, lines = 2) } } }
