package tenfold.app.ui

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.*
import kotlinx.coroutines.*
import tenfold.app.*
import tenfold.app.Updater
import tenfold.core.*
import java.time.*

/** What there is to teach right now: the rest of today's ten, else the words that are about to fade. Null: nothing. */
private fun plan(a: App): Sitting? { val t = a.days.today(); if (!t.over) return Sitting(a).takeIf { it.left > 0 }; val due = a.diary.due().filter { it.word !in t.words }.take(Course.SAVE).map { it.word }; return if (due.isEmpty()) null else Sitting(a, due) }

/** The first page is the lesson itself. It begins when the app is opened and needs no button. */
@Composable fun Today() { val a = LocalApp.current; val nav = LocalNav.current; var date by remember { mutableStateOf(dayOf()) }; var left by remember { mutableLongStateOf(0L) }
    LifecycleResumeEffect(Unit) { val new = dayOf(); if (new != date || left > 0 && System.currentTimeMillis() - left > 10 * 60_000) nav.idle = false; date = new; onPauseOrDispose { left = System.currentTimeMillis() } }
    val sit = nav.sit; LaunchedEffect(date, nav.idle, sit == null) { if (!nav.idle && nav.sit == null) { val p = withContext(Dispatchers.Default) { plan(a) }; nav.sit = p; if (p == null) nav.idle = true } }
    if (sit != null) Play(sit, true, { nav.sit = null; nav.idle = false }) { nav.sit = null; nav.idle = true } else if (nav.idle) Ten(null) else Box(Modifier.fillMaxSize().background(house.deep)) }

/** All words of today. [back]: how to leave, when it lies over the lesson. */
@Composable fun Ten(back: (() -> Unit)?) { val a = LocalApp.current; val nav = LocalNav.current; val days by a.diary.days.collectAsState(); val marks by a.diary.marks.collectAsState(); val day = days["${dayOf()}"]; val clock = rememberClock(calm = 60f); val s = rememberScrollState(); val scope = rememberCoroutineScope(); val list = day?.words.orEmpty().mapNotNull { entryOf(it) }; val done = day?.done.orEmpty(); val lamps = lampsOf(day); val met = list.count { (marks[it.word]?.met ?: 0) > 0 || it.word in done }; val due = remember(marks) { a.diary.due().count { it.word !in day?.words.orEmpty() } }; val n = list.size
    Column(Modifier.fillMaxSize().sky("", house, clock, .8f).veil(s, if (back != null) 56.dp else 0.dp).verticalScroll(s).statusBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.column().padding(horizontal = 24.dp).padding(top = if (back != null) 66.dp else 18.dp)) { Lamps(lamps, Modifier.fillMaxWidth()); Spacer(Modifier.height(10.dp)); Title(if (day?.over == true) (if (n == 10) "Ten of ten." else "All $n.") else "Today's words", size = 34.sp); Spacer(Modifier.height(4.dp)); Quiet(when { day?.over == true -> "They are yours now. I bring them back just before you forget them."; else -> "${done.size} learnt, ${(met - done.size).coerceAtLeast(0)} met, ${n - met} still to meet." }, size = 16.sp) }
        // When all is learnt, the words of the day keep playing by themselves.
        if (day?.over == true && list.isNotEmpty()) { var i by remember { mutableIntStateOf(0) }; val front = LocalFront.current; val still = LocalStill.current; LaunchedEffect(front, still) { if (front && !still) repeat(list.size * 2) { delay(6500); i++ } }; val e = list[i % list.size]; val ta = e.short.split(',', ';')[0].trim(); Graded(gradeOf(e.act)) { Column(Modifier.column().tap("Open ${e.word}") { nav.go(Page.Word(e.word)) }.padding(horizontal = 20.dp)) { androidx.compose.runtime.key(e.word) { val own = rememberClock(e.word); if (ta.isNotEmpty() && ta.length <= 16) Duo(e.word, ta, e.act, ink, own, height = 84.dp, inside = true) { nav.go(Page.Word(e.word)) } else Perform(e.word, e.act, ink, own, height = 92.dp) { nav.go(Page.Word(e.word)) } } } }; Spacer(Modifier.height(14.dp)) } else Spacer(Modifier.height(20.dp))
        if (day?.over == true) Offer(list)
        Column(Modifier.column().padding(horizontal = 24.dp), Arrangement.spacedBy(12.dp)) {
            if (day?.over != true) Main("Carry on", Modifier.fillMaxWidth(), list.isNotEmpty(), ta = "தொடரவும்") { if (back != null) back(); nav.begin() } else if (due > 0) Main("Save $due fading ${if (due == 1) "word" else "words"}", Modifier.fillMaxWidth(), ta = "மறக்கும் முன் நினைவுபடுத்து") { nav.sit = null; nav.begin() }
            if (day?.over == true) { var none by remember { mutableStateOf(false) }; val more = { scope.launch { if (withContext(Dispatchers.Default) { a.days.more() } > 0) { nav.sit = null; nav.begin() } else none = true }; Unit }; if (due > 0) Soft("Teach me three more", Modifier.fillMaxWidth(), ta = "மேலும் மூன்று சொற்கள்", on = more) else Main("Teach me three more", Modifier.fillMaxWidth(), ta = "மேலும் மூன்று சொற்கள்", on = more); if (none) Quiet("There is nothing left that would be new to you.") }
            Soft("Just listen", Modifier.fillMaxWidth(), list.isNotEmpty(), ta = "கேட்க மட்டும்") { nav.go(Page.Night) } }
        Spacer(Modifier.height(30.dp))
        // Every word in its own light, as wide as the screen.
        Column(Modifier.fillMaxWidth()) { list.forEachIndexed { i, e -> val g = gradeOf(e.act); val how = lamps.getOrNull(i)?.how ?: 0f; Box(Modifier.fillMaxWidth().tap { nav.go(Page.Word(e.word)) }.background(Brush.horizontalGradient(listOf(lerp(g.deep, g.body, .25f + .75f * how), g.deep))), Alignment.Center) { Row(Modifier.column().padding(horizontal = 24.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Column(Modifier.weight(1f)) { Say(e.word, size = if (e.word.length > 14) 34.sp else 46.sp, color = g.ink, font = Tall, tight = true, lines = 2); Say(e.short.ifEmpty { e.meaning }, size = 16.sp, color = g.soft, lines = 3) }; if (how > 0) Mark(if (how >= 1f) Sign.CHECK else Sign.LEAF, g.high, 26.dp) } } } }
        Spacer(Modifier.navigationBarsPadding().height(24.dp)) }
    if (back != null) Row(Modifier.statusBarsPadding().padding(horizontal = 12.dp, vertical = 4.dp)) { Round(Sign.BACK, "Back", size = 48.dp, on = back) } }

@Composable fun Note(title: String, text: String, yes: String, no: (() -> Unit)? = null, on: () -> Unit) = Column(Modifier.fillMaxWidth().background(ink.ink.copy(alpha = .09f), RoundedCornerShape(26.dp)).padding(20.dp)) { Say(title, size = 19.sp, weight = 700); if (text.isNotEmpty()) { Spacer(Modifier.height(4.dp)); Quiet(text, size = 15.sp) }; Spacer(Modifier.height(14.dp)); FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { Soft(yes, on = on); if (no != null) Box(Modifier.heightIn(min = 52.dp).tap(on = no).padding(horizontal = 14.dp), Alignment.Center) { Say("Not now", size = 16.sp, color = ink.soft) } } }

/** After the first full day, once: a word for the home screen, shown the way it will look. */
@Composable private fun Offer(list: List<Entry>) { val a = LocalApp.current; val scope = rememberCoroutineScope(); var open by remember { mutableStateOf(tenfold.app.Poster.offers(a)) }; var failed by remember { mutableStateOf(false) }; LifecycleResumeEffect(Unit) { if (tenfold.app.Poster.there(a)) open = false; onPauseOrDispose {} }
    val e = list.firstOrNull(); if (!open && !failed || e == null) return
    val look by produceState<android.graphics.Bitmap?>(null, e.word) { value = withContext(Dispatchers.Default) { runCatching { tenfold.app.Poster.draw(a, e, 800, 360) }.getOrNull() } }
    Column(Modifier.column().padding(horizontal = 24.dp)) { if (failed) { Quiet("This home screen does not let me add it. Hold an empty place on it, choose Widgets, and then Tenfold.", size = 16.sp) } else {
        Column(Modifier.fillMaxWidth().background(ink.ink.copy(alpha = .09f), RoundedCornerShape(26.dp)).padding(20.dp)) { look?.let { androidx.compose.foundation.Image(it.asImageBitmap(), null, Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)), contentScale = androidx.compose.ui.layout.ContentScale.FillWidth); Spacer(Modifier.height(14.dp)) }
            Say("Put a word on your home screen?", size = 19.sp, weight = 700); Say("உங்கள் முகப்புத் திரையில் ஒரு சொல்", size = 15.sp, color = ink.label); Spacer(Modifier.height(4.dp)); Quiet("You learn it each time you look at your phone. Every two hours it is another one.", size = 15.sp); Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) { Main("Add it", Modifier.weight(1f), ta = "சேர்") { scope.launch { failed = !tenfold.app.Poster.pin(a); open = false } }; Box(Modifier.heightIn(min = 52.dp).tap { tenfold.app.Poster.offered(a); open = false }.padding(horizontal = 18.dp), Alignment.Center) { Say("Not now", size = 16.sp, color = ink.soft) } } } }
        Spacer(Modifier.height(18.dp)) } }

/** Listening in the dark. */
@Composable fun Night() { val a = LocalApp.current; val nav = LocalNav.current; val on by a.reel.on.collectAsState(); val e by a.reel.now.collectAsState(); val at by a.reel.at.collectAsState(); val now by a.sounds.now.collectAsState(); val window = (LocalContext.current as? android.app.Activity)?.window
    LaunchedEffect(Unit) { if (!a.reel.on.value) withContext(Dispatchers.Default) { a.reel.play(if (a.reel.now.value != null) a.reel.at.value else 0) } }; DisposableEffect(on) { if (on) window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); onDispose { window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) } }
    val x = e; Graded(gradeOf(x?.act)) { val g = ink; val clock = rememberClock(x?.word, 40f)
        Column(Modifier.fillMaxSize().sky(x?.act ?: "", g, clock, .5f).safeDrawingPadding().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) { Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) { Round(Sign.BACK, "Back") { nav.back() }; Spacer(Modifier.weight(1f)); if (on) Quiet("${at + 1} of ${a.reel.words.size}") }
            Column(Modifier.weight(1f).column().verticalScroll(rememberScrollState()), Arrangement.Center) { if (x != null) { Perform(x.word, x.act, g, clock, height = 110.dp, said = { if (now?.key == x.word) now!!.share else -1f }); Say(x.meaning, size = 23.sp, weight = 550, color = if (now?.key == "en") g.high else g.ink); Spacer(Modifier.height(14.dp)); Say(x.short, size = 23.sp, color = if (now?.key == "ta") g.high else g.ink); Spacer(Modifier.height(14.dp)); x.lines.firstOrNull()?.let { Say(it.en, size = 18.sp, color = if (now?.key == "line") g.high else g.soft) } } else { Title("That was all."); Spacer(Modifier.height(8.dp)); Quiet("The words will settle while you sleep.", size = 17.sp) } }
            Row(Modifier.padding(vertical = 22.dp), Arrangement.spacedBy(22.dp), Alignment.CenterVertically) { if (on) Round(Sign.PREV, "The one before", size = 60.dp) { a.reel.skip(-1) }; Round(if (on) Sign.PAUSE else Sign.PLAY, if (on) "Pause" else "Play", size = 84.dp, strong = true) { if (on) a.reel.stop(true) else a.scope.launch(Dispatchers.Default) { a.reel.play(if (x != null) at else 0) } }; if (on) Round(Sign.NEXT, "The next one", size = 60.dp) { a.reel.skip(1) } }
            Quiet("It goes on when the screen is dark.", size = 14.sp, m = Modifier.padding(bottom = 14.dp)) } } }
