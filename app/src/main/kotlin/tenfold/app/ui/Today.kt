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

@Composable fun Today() { val a = LocalApp.current; val nav = LocalNav.current; val days by a.diary.days.collectAsState(); val marks by a.diary.marks.collectAsState(); var date by remember { mutableStateOf(dayOf()) }; val day = days["$date"]; val clock = rememberClock(calm = 24f); val c = LocalContext.current
    var bell by remember { mutableStateOf(!a.cues.asks()) }; val taste by a.diary.taste.collectAsState(); val up by a.updates.state.collectAsState(); val later by a.updates.later.collectAsState(); val fresh by a.updates.fresh.collectAsState()
    LifecycleResumeEffect(Unit) { date = dayOf(); bell = !a.cues.asks(); onPauseOrDispose {} }; LaunchedEffect(date) { withContext(Dispatchers.Default) { a.days.today() } }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { bell = !a.cues.asks(); if (!it) runCatching { c.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, c.packageName)) } }
    val s = rememberScrollState(); LaunchedEffect(day?.done?.size) { s.scrollTo(0) }; val list = day?.words.orEmpty().mapNotNull { entryOf(it) }; val done = day?.done.orEmpty(); val blades = List(10) { i -> val e = list.getOrNull(i); if (e == null) Blade(0f, house) else Blade(if (e.word in done) 1f else if ((marks[e.word]?.met ?: 0) > 0) .5f else 0f, gradeOf(e.act)) }; val met = list.count { (marks[it.word]?.met ?: 0) > 0 }; val due = remember(marks) { a.diary.due().count { it.word !in day?.words.orEmpty() } }
    Column(Modifier.fillMaxSize().sky("", house, clock, .8f).veil(s).verticalScroll(s).statusBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.column().padding(horizontal = 24.dp).padding(top = 22.dp)) { val h = LocalTime.now().hour; Title(when { done.size >= 10 -> "Ten of ten."; h in 3..11 -> "Ten for the morning."; h in 12..16 -> "Ten for today."; else -> "Ten for tonight." }, size = 34.sp); Spacer(Modifier.height(4.dp)); Quiet(when { done.size >= 10 -> "They are yours now. They will come back just before they fade."; met == 0 -> "Each one performs what it means."; else -> "${done.size} learnt, ${met - list.count { it.word in done && (marks[it.word]?.met ?: 0) > 0 }} met, ${10 - met} still to meet." }, size = 16.sp) }
        BoxWithConstraints(Modifier.column().padding(horizontal = 20.dp, vertical = 20.dp), Alignment.Center) { val high = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp; val d = minOf(maxWidth, if (high < 660) (high - 340).coerceAtLeast(180).dp else 400.dp); Iris(blades, .16f + .6f * (done.size + .35f * (met - done.size).coerceAtLeast(0)) / 10f, Modifier.size(d).semantics { contentDescription = "${done.size} of 10 words learnt today" }, clock, { i -> list.getOrNull(i)?.let { nav.go(Page.Word(it.word)) } }) { nav.go(Page.Show()) }
            Say(if (met == 0 && done.isEmpty()) "10" else "${done.size}", size = with(LocalDensity.current) { (d * (.09f + .012f * done.size)).toSp() }, font = Loud, tight = true, m = Modifier.clearAndSetSemantics {}) }
        Column(Modifier.column().padding(horizontal = 24.dp), Arrangement.spacedBy(12.dp)) {
            Main(when { list.isEmpty() -> "One moment"; done.size >= 10 && due > 0 -> "Save $due fading ${if (due == 1) "word" else "words"}"; done.size >= 10 -> "See them again"; met == 0 -> "Start today's words"; else -> "Carry on" }, Modifier.fillMaxWidth(), list.isNotEmpty()) { nav.go(Page.Show(if (done.size >= 10) (if (due > 0) a.diary.due().filter { it.word !in day!!.words }.take(12).map { it.word } else day!!.words) else null)) }
            Soft("Just listen", Modifier.fillMaxWidth(), list.isNotEmpty()) { nav.go(Page.Night) }
            if (fresh) Note("Tenfold is now ${BuildConfig.VERSION_NAME}", up.release?.takeIf { it.code == BuildConfig.VERSION_CODE }?.news(false)?.joinToString("\n") ?: "Everything is where it was.", "Continue") { a.updates.read() }
            else if (up.step in setOf(Updater.Step.NEW, Updater.Step.READY) && System.currentTimeMillis() > later) Note("Tenfold ${up.release?.name} is here", up.release?.news(false)?.firstOrNull().orEmpty(), "See it", { a.updates.rest() }) { nav.go(Page.News) }
            if (!bell && taste.rhythm.on) Note("My messages are switched off", "Words that come to you through the day are half of how this works.", "Allow messages", { a.cues.later(); bell = true }) { if (Build.VERSION.SDK_INT >= 33) ask.launch(Manifest.permission.POST_NOTIFICATIONS) else runCatching { c.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, c.packageName)) } } }
        Spacer(Modifier.height(34.dp)); Column(Modifier.column().padding(horizontal = 24.dp)) { Part("The ten") }
        // Every word in its own light, as wide as the screen.
        Column(Modifier.fillMaxWidth()) { list.forEachIndexed { i, e -> val g = gradeOf(e.act); val how = blades[i].how; Box(Modifier.fillMaxWidth().tap { nav.go(Page.Word(e.word)) }.background(Brush.horizontalGradient(listOf(lerp(g.deep, g.body, .25f + .75f * how), g.deep))), Alignment.Center) { Row(Modifier.column().padding(horizontal = 24.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Column(Modifier.weight(1f)) { Say(e.word, size = if (e.word.length > 14) 34.sp else 46.sp, color = g.ink, font = Tall, tight = true, lines = 2); Say(e.short.ifEmpty { e.meaning }, size = 16.sp, color = g.soft, lines = 2) }; if (how > 0) Mark(if (how >= 1f) Sign.CHECK else Sign.LEAF, g.high, 26.dp) } } } }
        Spacer(Modifier.height(24.dp)) } }

@Composable fun Note(title: String, text: String, yes: String, no: (() -> Unit)? = null, on: () -> Unit) = Column(Modifier.fillMaxWidth().background(ink.ink.copy(alpha = .09f), RoundedCornerShape(26.dp)).padding(20.dp)) { Say(title, size = 19.sp, weight = 700); if (text.isNotEmpty()) { Spacer(Modifier.height(4.dp)); Quiet(text, size = 15.sp) }; Spacer(Modifier.height(14.dp)); FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { Soft(yes, on = on); if (no != null) Box(Modifier.heightIn(min = 52.dp).tap(on = no).padding(horizontal = 14.dp), Alignment.Center) { Say("Not now", size = 16.sp, color = ink.soft) } } }

/** Listening in the dark. */
@Composable fun Night() { val a = LocalApp.current; val nav = LocalNav.current; val on by a.reel.on.collectAsState(); val e by a.reel.now.collectAsState(); val at by a.reel.at.collectAsState(); val now by a.sounds.now.collectAsState(); val window = (LocalContext.current as? android.app.Activity)?.window
    LaunchedEffect(Unit) { if (!a.reel.on.value) withContext(Dispatchers.Default) { a.reel.play() } }; DisposableEffect(on) { if (on) window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); onDispose { window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) } }
    val x = e; Graded(gradeOf(x?.act)) { val g = ink; val clock = rememberClock(x?.word, 40f)
        Column(Modifier.fillMaxSize().sky(x?.act ?: "", g, clock, .5f).safeDrawingPadding().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) { Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) { Round(Sign.BACK, "Back") { nav.back() }; Spacer(Modifier.weight(1f)); if (on) Quiet("${at + 1} of ${a.reel.words.size}") }
            Column(Modifier.weight(1f).column().verticalScroll(rememberScrollState()), Arrangement.Center) { if (x != null) { Perform(x.word, x.act, g, clock, height = 110.dp, said = { if (now?.key == x.word) now!!.share else -1f }); Say(x.meaning, size = 23.sp, weight = 550, color = if (now?.key == "en") g.high else g.ink); Spacer(Modifier.height(14.dp)); Say(x.short, size = 23.sp, color = if (now?.key == "ta") g.high else g.ink); Spacer(Modifier.height(14.dp)); x.lines.firstOrNull()?.let { Say(it.en, size = 18.sp, color = if (now?.key == "line") g.high else g.soft) } } else { Title("That was all."); Spacer(Modifier.height(8.dp)); Quiet("The words will settle while you sleep.", size = 17.sp) } }
            Row(Modifier.padding(vertical = 22.dp), Arrangement.spacedBy(22.dp), Alignment.CenterVertically) { if (on) Round(Sign.BACK, "The one before", size = 60.dp) { a.reel.skip(-1) }; Round(if (on) Sign.STOP else Sign.PLAY, if (on) "Stop" else "Play", size = 84.dp, strong = true) { if (on) a.reel.stop() else a.scope.launch(Dispatchers.Default) { a.reel.play() } }; if (on) Round(Sign.ARROW, "The next one", size = 60.dp) { a.reel.skip(1) } }
            Quiet("It goes on when the screen is dark.", size = 14.sp, m = Modifier.padding(bottom = 14.dp)) } } }
