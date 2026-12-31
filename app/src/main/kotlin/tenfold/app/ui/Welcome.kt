package tenfold.app.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import tenfold.app.*
import tenfold.core.*

@Composable fun Welcome() { val a = LocalApp.current; var at by remember { mutableIntStateOf(0) }; var level by remember { mutableDoubleStateOf(Level.START) }; val still = LocalStill.current; BackHandler(at > 0) { at = if (at == 2) 0 else at - 1 }
    fun done() { a.diary.taste { it.copy(ready = true, level = level) }; a.cues.plan() }
    AnimatedContent(at, transitionSpec = { if (still) fadeIn(tween(100)) togetherWith fadeOut(tween(100)) else (fadeIn(tween(700, 120)) + scaleIn(tween(900, easing = EaseOutCubic), 1.15f)) togetherWith (fadeOut(tween(420)) + scaleOut(tween(500), .92f)) }, label = "welcome") { x -> CompositionLocalProvider(LocalFront provides (x == at)) { when (x) { 0 -> Opening { at = 1 }; 1 -> Test({ at = 0 }) { level = it; at = 2 }; 2 -> Result(level) { a.diary.taste { it.copy(level = level) }; at = 3 }; 3 -> When { at = 4 }; else -> Ears { done() } } } } }

@Composable private fun Opening(go: () -> Unit) { val clock = rememberClock(calm = 40f); val g = house; var open by remember { mutableFloatStateOf(.02f) }; LaunchedEffect(Unit) { delay(500); open = .82f }; val acts = remember { listOf("fall", "grow", "burn", "flow", "glow", "rush", "freeze", "spread", "spin", "weave") }
    BoxWithConstraints(Modifier.fillMaxSize().sky("glow", g, clock, .75f).safeDrawingPadding()) { val tall = maxHeight; val low = tall < 620.dp; val across = maxWidth; Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) { Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = tall - 104.dp).padding(horizontal = 26.dp), Arrangement.SpaceBetween, Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().padding(top = 26.dp), Alignment.Center) { val d = if (low) (tall - 350.dp).coerceIn(120.dp, 230.dp) else minOf(across * .92f, 420.dp); Iris(acts.map { Blade(1f, gradeOf(it)) }, open, Modifier.size(d), clock); Box(Modifier.width(d * .62f)) { Perform("ten", "glow", g, clock, height = d * .26f) } }
        Column(Modifier.column()) { Perform("Tenfold", "spread", g, clock, height = 84.dp); Say("Ten new words a day. Each one performs what it means.", size = 22.sp, weight = 550); Spacer(Modifier.height(10.dp)); Quiet("English, with Tamil beside it. Everything stays on your phone.", size = 16.sp); Spacer(Modifier.height(6.dp)) } }
        Box(Modifier.column().padding(horizontal = 26.dp).padding(top = 14.dp, bottom = 22.dp)) { Main("Begin", Modifier.fillMaxWidth(), on = go) } } } }

/** Each answer moves the next question closer to where the person stands. */
@Composable fun Test(back: () -> Unit, done: (Double) -> Unit) { val a = LocalApp.current; val said = remember { mutableStateListOf<Pair<Double, Known>>() }; val seen = remember { mutableStateListOf<String>() }; var now by remember { mutableStateOf<Candidate?>(null) }; val total = 18
    fun next() { if (said.size >= total) { done(Level.estimate(said)); return }; val at = Level.estimate(said); val z = (at + listOf(0.0, .5, -.5, .25, -.8, .9)[said.size % 6] * if (said.size < 6) 1.6 else 1.0).coerceIn(1.3, 6.0); val c = a.words.probe(z, seen.toSet()); if (c == null) { done(at); return }; seen += c.word; now = c }
    LaunchedEffect(Unit) { if (now == null) next() }; val c = now ?: return; val e = entryOf(c.word) ?: return
    Graded(gradeOf(c.act)) { val g = ink; val clock = rememberClock(c.word); Column(Modifier.fillMaxSize().sky(c.act, g, clock, .8f).safeDrawingPadding().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) { Row(Modifier.fillMaxWidth().padding(top = 8.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) { Round(Sign.BACK, "Back", size = 48.dp, on = back); Say("${said.size + 1} of $total", color = g.soft); Spacer(Modifier.weight(1f)); if (said.size >= 6) Box(Modifier.heightIn(min = 48.dp).tap { done(Level.estimate(said)) }, Alignment.Center) { Say("That's enough", color = g.soft) } }
        Spacer(Modifier.height(26.dp)); Column(Modifier.column()) { Say("How well do you know it?", size = 19.sp, color = g.soft); Perform(c.word, if (c.act in setOf("drift", "hide", "dark", "fade", "spin")) "still" else c.act, g, clock, height = 116.dp) { a.sounds.word(e) }; Spacer(Modifier.height(20.dp))
            for ((k, t, m) in listOf(Triple(Known.NEW, "New to me", "I could not say what it means"), Triple(Known.HALF, "Half known", "I have seen it, I would not use it"), Triple(Known.KNOWN, "I know it", "I could explain it to a friend"))) { Column(Modifier.fillMaxWidth().tap(shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp)) { said += c.zipf to k; next() }.background(g.ink.copy(alpha = .12f)).padding(horizontal = 22.dp, vertical = 14.dp)) { Say(t, size = 21.sp, weight = 700); Quiet(m) }; Spacer(Modifier.height(10.dp)) } }; Spacer(Modifier.height(16.dp)) } } }

@Composable private fun Result(level: Double, go: () -> Unit) { val a = LocalApp.current; val clock = rememberClock(calm = 30f); val n by produceState(0) { value = withContext(Dispatchers.Default) { a.words.reach(level) } }; val v by animateIntAsState(n, tween(1900, easing = EaseOutCubic), label = "n"); val whole = a.words.size
    Column(Modifier.fillMaxSize().sky("rise", house, clock).safeDrawingPadding().verticalScroll(rememberScrollState()).padding(horizontal = 26.dp), Arrangement.Center, Alignment.CenterHorizontally) { Iris(List(10) { Blade(.9f, gradeOf("glow")) }, (v.toFloat() / whole).coerceIn(.03f, 1f), Modifier.size(230.dp), clock); Spacer(Modifier.height(30.dp)); Column(Modifier.column()) { Quiet("You know about", size = 18.sp); Say("%,d words".format(v), size = 46.sp, font = Loud, tight = true); Spacer(Modifier.height(8.dp)); Say("That leaves ${"%,d".format((whole - n).coerceAtLeast(0))} in here. Every word is sorted now: new to you, half known, or known. Your ten will come from just beyond what you know, and you can move any word yourself.", size = 18.sp, color = house.soft); Spacer(Modifier.height(28.dp)); Main("Continue", Modifier.fillMaxWidth(), on = go); Spacer(Modifier.height(20.dp)) } } }

@Composable private fun When(go: () -> Unit) { val a = LocalApp.current; val t by a.diary.taste.collectAsState(); val clock = rememberClock(calm = 10f); val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { go() }
    Column(Modifier.fillMaxSize().sky("", house, clock, .7f).safeDrawingPadding().verticalScroll(rememberScrollState()).padding(horizontal = 26.dp), horizontalAlignment = Alignment.CenterHorizontally) { Column(Modifier.column()) { Spacer(Modifier.height(34.dp)); Title("When are you up?"); Spacer(Modifier.height(8.dp)); Say("Words come to you through the day, a few seconds at a time. Tenfold learns which hours suit you, and gets quieter when you are busy.", color = house.soft); Dial(t.rhythm) { r -> a.diary.taste { it.copy(rhythm = r) } }
        Spacer(Modifier.height(16.dp)); Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) { for (n in listOf(3, 5, 8)) Chip("$n a day", t.rhythm.times == n, Modifier.weight(1f)) { a.diary.taste { it.copy(rhythm = it.rhythm.copy(times = n)) } } }; Spacer(Modifier.height(24.dp))
        Main("Let them come", Modifier.fillMaxWidth()) { a.diary.taste { it.copy(rhythm = it.rhythm.copy(on = true)) }; if (Build.VERSION.SDK_INT >= 33 && !a.cues.allowed()) ask.launch(Manifest.permission.POST_NOTIFICATIONS) else go() }; Spacer(Modifier.height(8.dp)); Box(Modifier.fillMaxWidth().heightIn(min = 52.dp).tap { a.diary.taste { it.copy(rhythm = it.rhythm.copy(on = false)) }; go() }, Alignment.Center) { Say("No messages, thanks", color = house.soft) }; Spacer(Modifier.height(16.dp)) } } }

@Composable private fun Ears(go: () -> Unit) { val clock = rememberClock(calm = 10f); Column(Modifier.fillMaxSize().sky("flow", gradeOf("flow"), clock, .7f).safeDrawingPadding().verticalScroll(rememberScrollState()).padding(horizontal = 26.dp), horizontalAlignment = Alignment.CenterHorizontally) { Graded(gradeOf("flow")) { Column(Modifier.column()) { Spacer(Modifier.height(34.dp)); Title("Give it a voice"); Spacer(Modifier.height(8.dp)); Say("Real people already say most of the words. These are for the rest, and run on your phone. You can go on while they load, or get them later in the settings.", color = ink.soft); Spacer(Modifier.height(22.dp)); for (p in Pack.entries) PackCard(p); Spacer(Modifier.height(12.dp)); Main("Show me my ten", Modifier.fillMaxWidth(), on = go); Spacer(Modifier.height(20.dp)) } } } }

@Composable fun Retest() { val a = LocalApp.current; val nav = LocalNav.current; var level by remember { mutableStateOf<Double?>(null) }; val l = level; if (l == null) Test({ nav.back() }) { level = it } else Result(l) { a.diary.taste { it.copy(level = l) }; nav.back() } }
