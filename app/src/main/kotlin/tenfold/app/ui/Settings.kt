package tenfold.app.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import tenfold.app.*
import tenfold.app.Updater
import tenfold.core.*
import kotlin.math.*

private fun clock(m: Int) = "%d:%02d %s".format((m / 60 % 24).let { if (it % 12 == 0) 12 else it % 12 }, m % 60, if (m / 60 % 24 < 12) "am" else "pm")
@Composable fun Settings() { val a = LocalApp.current; val nav = LocalNav.current; val t by a.diary.taste.collectAsState(); val air = rememberClock(calm = 5f); val c = LocalContext.current; val scope = rememberCoroutineScope(); val packs = Pack.entries.associateWith { a.packs.states.getValue(it).collectAsState().value }; val up by a.updates.state.collectAsState(); var said by remember { mutableStateOf("") }; var wipe by remember { mutableStateOf(false) }; val s = rememberScrollState()
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { u -> if (u != null) scope.launch { said = if (withContext(Dispatchers.IO) { runCatching { c.contentResolver.openOutputStream(u, "wt")!!.use { it.write(a.diary.copy().toByteArray()) } }.isSuccess }) "Saved." else "The file could not be written." } }
    val load = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u -> if (u != null) scope.launch { said = if (withContext(Dispatchers.IO) { runCatching { val b = c.contentResolver.openInputStream(u)!!.use { it.readBytes() }; a.keepCopy(); a.diary.restore(b.decodeToString()) }.getOrDefault(false) }) "Everything is back." else "This file is not a copy from Tenfold. Nothing was changed." } }
    Column(Modifier.fillMaxSize().sky("", house, air, .42f).veil(s).verticalScroll(s).statusBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) { Column(Modifier.column().padding(horizontal = 24.dp)) { Spacer(Modifier.height(24.dp)); Title("Settings"); Spacer(Modifier.height(26.dp))
        Part("Your rhythm"); Dial(t.rhythm) { r -> a.diary.taste { it.copy(rhythm = r) }; a.cues.plan() }
        Switch("Words come to you", "A new word, a fading one, a look back in the evening", t.rhythm.on) { v -> a.diary.taste { it.copy(rhythm = it.rhythm.copy(on = v), ignored = 0) }; a.cues.plan() }
        if (t.rhythm.on) Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), Arrangement.spacedBy(8.dp)) { for (n in listOf(3, 5, 8)) Chip("$n a day", t.rhythm.times == n, Modifier.weight(1f)) { a.diary.taste { it.copy(rhythm = it.rhythm.copy(times = n)) }; a.cues.plan() } }
        Spacer(Modifier.height(26.dp)); Part("Sound"); Switch("Words speak for themselves", "Each word is said when its page opens", t.self) { v -> a.diary.taste { it.copy(self = v) } }
        Way("Voices and speaking", packs.count { it.value == Packs.State.Here }.let { if (it == 0) "Natural voices, and help with your own" else "$it of 3 on this phone" }) { nav.go(Page.Voices) }
        Spacer(Modifier.height(26.dp)); Part("Picture"); Switch("Calm", "Words stand still. Easier on the eyes and the battery", t.calm) { v -> a.diary.taste { it.copy(calm = v) } }
        Spacer(Modifier.height(26.dp)); Part("Your words"); Way("Measure me again", "Eighteen words show where you stand") { nav.go(Page.Test) }; Way("Keep a copy", "One file with everything you have learnt") { save.launch("tenfold-${dayOf()}.json") }; Way("Bring a copy back", "It replaces what is here") { load.launch(arrayOf("application/json", "text/*", "application/octet-stream")) }; if (said.isNotEmpty()) Say(said, Modifier.padding(vertical = 8.dp), color = house.high)
        if (!wipe) Way("Forget everything", "Start again as if new") { wipe = true } else Note("Forget everything?", "All words, days and sentences are erased from this phone. This cannot be undone.", "Erase it all", { wipe = false }) { wipe = false; a.reel.stop(); a.diary.wipe(); nav.home(); a.cues.plan() }
        Spacer(Modifier.height(26.dp)); Part("Tenfold"); Way("New versions", if (up.step == Updater.Step.NEW || up.step == Updater.Step.READY) "Version ${up.release?.name} is here" else "This is ${BuildConfig.VERSION_NAME}") { nav.go(Page.News) }; Way("Sources and licences", "The people and works this stands on") { nav.go(Page.Papers) }; Way("Privacy", "Nothing leaves the phone") { runCatching { c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://vikramma27.github.io/tenfold/privacy.html"))) } }
        Spacer(Modifier.height(30.dp)) } } }
@Composable private fun Way(title: String, more: String, on: () -> Unit) = Row(Modifier.fillMaxWidth().tap(on = on).padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Say(title, weight = 550); Quiet(more) }; Mark(Sign.BACK, ink.soft, 22.dp, Modifier.graphicsLayer { rotationZ = 180f }) }

/** A day as a ring: awake is lit, and the lamps are the moments at which a word may come. Both ends can be dragged. */
@Composable fun Dial(r: Rhythm, set: (Rhythm) -> Unit) { val a = LocalApp.current; val g = ink; val taste by a.diary.taste.collectAsState(); var x by remember(r) { mutableStateOf(r) }; val lamps = Moments.plan(x, taste.hours, taste.ignored); val live by rememberUpdatedState(x); val put by rememberUpdatedState(set)
    Box(Modifier.fillMaxWidth().padding(vertical = 14.dp), Alignment.Center) { Canvas(Modifier.size(236.dp).pointerInput(Unit) { var hand = 0; fun at(p: Offset): Int { val d = atan2(p.y - size.height / 2f, p.x - size.width / 2f) + PI / 2; return (((d / (2 * PI) + 1) % 1) * 1440 / 15).roundToInt() * 15 % 1440 }
            // Only the two ends can be taken; anywhere else the page scrolls.
            awaitEachGesture { val down = awaitFirstDown(); val c = Offset(size.width / 2f, size.height / 2f); val q = minOf(size.width, size.height) / 2f - 15.dp.toPx(); fun end(m: Int) = (m / 1440f * 2 * PI - PI / 2).toFloat().let { c + Offset(cos(it), sin(it)) * q }
                val w = (down.position - end(live.wake)).getDistance(); val z = (down.position - end(live.sleep)).getDistance(); if (minOf(w, z) > 34.dp.toPx()) return@awaitEachGesture; hand = if (w <= z) 0 else 1; down.consume()
                while (true) { val p = awaitPointerEvent().changes.first(); if (!p.pressed) break; p.consume(); val m = at(p.position); val n = if (hand == 0) live.copy(wake = m) else live.copy(sleep = m); if ((n.sleep - n.wake + 1440) % 1440 >= 240) x = n }; put(live) } }.clearAndSetSemantics { contentDescription = "Awake from ${clock(x.wake)} to ${clock(x.sleep)}" }) {
            val s = 15.dp.toPx(); val q = size.minDimension / 2 - s; fun p(m: Int) = (m / 1440f * 2 * PI - PI / 2).toFloat().let { center + Offset(cos(it), sin(it)) * q }
            val box = Offset(center.x - q, center.y - q); val sz = Size(2 * q, 2 * q); drawCircle(g.ink.copy(alpha = .10f), q, style = androidx.compose.ui.graphics.drawscope.Stroke(s)); drawArc(Brush.sweepGradient(listOf(g.body, g.high, g.body), center), x.wake / 4f - 90, ((x.sleep - x.wake + 1440) % 1440) / 4f, false, box, sz, style = androidx.compose.ui.graphics.drawscope.Stroke(s, cap = StrokeCap.Round))
            if (x.on) for (m in lamps) { drawCircle(g.high.copy(alpha = .35f), s * .9f, p(m)); drawCircle(g.ink, s * .3f, p(m)) }; for (m in listOf(x.wake, x.sleep)) { drawCircle(g.ink, s * .86f, p(m)); drawCircle(g.deep, s * .5f, p(m)) } }
        Column(horizontalAlignment = Alignment.CenterHorizontally) { Quiet("awake"); Say(clock(x.wake), size = 23.sp, weight = 700); Say(clock(x.sleep), size = 23.sp, weight = 700) } }
    // For fingers that do not drag, and for screen readers.
    @Composable fun step(label: String, wake: Boolean) = Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) { Say(label, Modifier.weight(1f), weight = 550)
        fun by(m: Int) { val n = if (wake) x.copy(wake = (x.wake + m + 1440) % 1440) else x.copy(sleep = (x.sleep + m + 1440) % 1440); if ((n.sleep - n.wake + 1440) % 1440 >= 240) set(n) }
        Round(Sign.MINUS, "$label earlier", size = 48.dp) { by(-30) }; Say(clock(if (wake) x.wake else x.sleep), Modifier.widthIn(min = 84.dp), weight = 700, lines = 1, align = androidx.compose.ui.text.style.TextAlign.Center); Round(Sign.PLUS, "$label later", size = 48.dp) { by(30) } }
    step("Up", true); step("To bed", false) }

@Composable fun Voices() = Sheet("Voices and speaking", "flow") { val a = LocalApp.current; val t by a.diary.taste.collectAsState(); Say("Real people say more than half of the words you learn, and your phone's own voice says the rest. These add a natural voice for meanings and sentences, and one part that listens when you say a word. They run on the phone, without internet, once they are here.", color = ink.soft); Spacer(Modifier.height(22.dp)); for (p in Pack.entries) PackCard(p)
    if (a.packs.has(Pack.ENGLISH) || a.packs.has(Pack.TAMIL)) { Spacer(Modifier.height(12.dp)); Part("Who speaks"); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Chip("A woman", !t.man) { a.diary.taste { it.copy(man = false) }; a.sounds.text("try", "This is how I sound.") }; Chip("A man", t.man) { a.diary.taste { it.copy(man = true) }; a.sounds.text("try", "This is how I sound.") } } } }
@Composable fun PackCard(p: Pack) { val a = LocalApp.current; val s by a.packs.states.getValue(p).collectAsState(); val g = ink; Column(Modifier.fillMaxWidth().padding(bottom = 12.dp).clip(RoundedCornerShape(26.dp)).drawBehind { drawRect(g.ink.copy(alpha = .09f)); (s as? Packs.State.Coming)?.let { drawRect(g.high.copy(alpha = .22f), size = Size(size.width * it.share, size.height)) } }.padding(20.dp)) { Say(p.title, size = 20.sp, weight = 700); Quiet(p.what, size = 15.sp); Spacer(Modifier.height(12.dp))
    when (val x = s) { Packs.State.Here -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { if (p != Pack.EAR) Soft("Hear it") { a.sounds.text("try", if (p == Pack.TAMIL) "ஒவ்வொரு நாளும் பத்து புதிய சொற்கள்." else "Ten new words a day. Each one performs what it means.") }; Soft("Remove") { a.packs.remove(p) } }; is Packs.State.Coming -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) { Soft("Stop") { a.packs.stop(p) }; Say("${(x.share * 100).toInt()}%", weight = 700) }
        else -> { if (x is Packs.State.Failed) { Say(x.why, size = 15.sp, color = g.high); Spacer(Modifier.height(10.dp)) }; Soft("Download ${(a.packs.need(p) / 1_000_000.0).roundToInt()} MB") { a.packs.get(p) } } } } }

@Composable fun Papers() = Sheet("Sources and licences") { val c = LocalContext.current; val l by produceState(emptyList<String>()) { value = withContext(Dispatchers.IO) { c.assets.open("papers/licences.md").use { it.readBytes().decodeToString() }.split("\n\n") } }; for (x in l) { if (x.startsWith("#")) Say(x.trimStart('#', ' '), Modifier.padding(top = 18.dp, bottom = 4.dp), 20.sp, weight = 700) else Say(x.trim().replace("**", ""), Modifier.padding(bottom = 10.dp), 15.sp, ink.soft) } }

/** Where the app replaces itself. */
@Composable fun News() = Sheet("New versions", "rise") { val a = LocalApp.current; val c = LocalContext.current; val u = a.updates; val s by u.state.collectAsState(); val w by u.will.collectAsState(); val r = s.release; val newer = r != null && r.code > BuildConfig.VERSION_CODE; var mobile by remember { mutableStateOf(false) }; var may by remember { mutableStateOf(u.may()) }; androidx.lifecycle.compose.LifecycleResumeEffect(Unit) { may = u.may(); onPauseOrDispose {} }
    fun get() { if (u.metered() && !w.mobile) mobile = true else u.get(w.mobile, true) }
    Quiet("On this phone: ${BuildConfig.VERSION_NAME}", size = 16.sp); Spacer(Modifier.height(14.dp))
    if (newer) { Say("Version ${r!!.name}" + if (s.step == Updater.Step.READY) " is loaded" else " is here", size = 25.sp, weight = 700); Spacer(Modifier.height(10.dp)); for (n in r.news(false)) Row(Modifier.padding(bottom = 8.dp), Arrangement.spacedBy(12.dp)) { Box(Modifier.padding(top = 9.dp).size(7.dp).background(ink.high, CircleShape)); Say(n) }; Spacer(Modifier.height(12.dp)) }
    if (s.why.isNotEmpty()) { Say(s.why, color = ink.high); Spacer(Modifier.height(12.dp)) }
    when (s.step) { Updater.Step.LOOKING -> Say("Looking"); Updater.Step.WAITING, Updater.Step.COMING, Updater.Step.CHECKING, Updater.Step.INSTALLING -> { val g = ink; Say(when (s.step) { Updater.Step.WAITING -> "Waiting for the network"; Updater.Step.COMING -> "Loading, ${(s.share * 100).toInt()}%"; Updater.Step.CHECKING -> "Checking the file"; else -> "Installing. The app closes for a moment." }, weight = 550); Spacer(Modifier.height(10.dp)); Canvas(Modifier.fillMaxWidth().height(8.dp)) { drawRoundRect(g.line, cornerRadius = CornerRadius(size.height)); drawRoundRect(g.high, size = Size(size.width * s.share.coerceIn(.02f, 1f), size.height), cornerRadius = CornerRadius(size.height)) }; if (s.step == Updater.Step.WAITING || s.step == Updater.Step.COMING) { Spacer(Modifier.height(12.dp)); Soft("Stop") { u.stop() } } }
        Updater.Step.READY -> if (may) Main("Install now", Modifier.fillMaxWidth()) { u.installNow() } else { Say("One step is left. Android asks whether Tenfold may install its own new versions. Allow it once, then come back."); Spacer(Modifier.height(12.dp)); Main("Open Android's settings", Modifier.fillMaxWidth()) { u.wish(); u.askAndroid(c) } }
        Updater.Step.NEW -> if (mobile) Note("You are on mobile data", "The new version has ${(r?.size ?: 0) / 1_000_000} MB.", "Use mobile data", { mobile = false; u.get(false, true) }) { mobile = false; u.get(true, true) } else Main("Update now", Modifier.fillMaxWidth()) { get() }
        Updater.Step.REST -> { if (r != null && r.code == BuildConfig.VERSION_CODE && u.looked.collectAsState().value > 0) { Say("You have the newest version"); Spacer(Modifier.height(12.dp)) }; Main("Look now", Modifier.fillMaxWidth()) { u.lookNow() }; if (r != null && r.code == BuildConfig.VERSION_CODE) { Spacer(Modifier.height(10.dp)); if (mobile) Note("You are on mobile data", "This version has ${r.size / 1_000_000} MB.", "Use mobile data", { mobile = false }) { mobile = false; u.repair(true) } else Soft("Install this version again", Modifier.fillMaxWidth()) { if (u.metered() && !w.mobile) mobile = true else u.repair(w.mobile) } } } }
    if (newer && s.step == Updater.Step.NEW) { Spacer(Modifier.height(10.dp)); Soft("Look now", Modifier.fillMaxWidth()) { u.lookNow() } }
    Spacer(Modifier.height(24.dp)); Switch("Look for new versions", "Once a day", w.look) { u.set(w.copy(look = it)) }; Switch("Install by itself", "While you are not looking at the app", w.self) { u.set(w.copy(self = it)); if (it && !u.may()) u.askAndroid(c) }; Switch("Also with mobile data", null, w.mobile) { u.set(w.copy(mobile = it)) }; Spacer(Modifier.height(16.dp)); Quiet("New versions come from github.com/vikramma27/tenfold. Each file is checked before it is installed, and what you have learnt stays.") }
