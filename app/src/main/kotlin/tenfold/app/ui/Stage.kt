package tenfold.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import tenfold.app.App
import kotlin.math.*

sealed interface Page { data class Word(val word: String) : Page; data class Show(val only: List<String>, val nr: Long = System.nanoTime()) : Page; data object Ten : Page; data object Night : Page; data object Voices : Page; data object News : Page; data object Papers : Page; data object Test : Page }
enum class Tab(val title: String, val sign: Sign) { TODAY("Today", Sign.LETTER), WORDS("Words", Sign.BOOK), GROWN("Progress", Sign.BARS), SETTINGS("Settings", Sign.GEAR) }
val LocalApp = staticCompositionLocalOf<App> { error("no app") }; val LocalNav = staticCompositionLocalOf<Nav> { error("no way") }

/** Where the person is. The first page teaches by itself as long as there is something to teach. */
@Stable class Nav { class Leaf(val page: Page) { val open = Animatable(0f); var going by mutableStateOf(false) }
    val leaves = mutableStateListOf<Leaf>(); var tab by mutableStateOf(Tab.TODAY); /** What is being taught on the first page. */ var sit by mutableStateOf<tenfold.app.Sitting?>(null); /** Everything was seen: the first page rests until there is more. */ var idle by mutableStateOf(false)
    fun go(p: Page) {
        if (p is Page.Show) leaves.lastOrNull { !it.going && it.page is Page.Show }?.going = true
        if (leaves.lastOrNull { !it.going }?.page == p) return; leaves += Leaf(p) }
    /** One step: a second touch while the page is still leaving does nothing. */
    fun back() { if (leaves.any { it.going }) return; leaves.lastOrNull { !it.going }?.going = true }
    /** Back to the teaching, from wherever one is. */
    fun begin() { home(); idle = false }
    fun home() { leaves.forEach { it.going = true }; tab = Tab.TODAY } }

/** A page comes up like a slanted sheet of light. Only the picture is cut: a cut shape would also decide what can be read aloud, and at the start it is empty. */
private fun Modifier.opening(x: () -> Float) = drawWithContent { val o = x(); if (o >= 1f) drawContent() else if (o > 0f) { val lean = size.width * .30f; val y = size.height - o * (size.height + lean); val p = Path().apply { moveTo(0f, y); lineTo(size.width, y + lean); lineTo(size.width, size.height + lean * 2); lineTo(0f, size.height + lean * 2); close() }; drawContext.canvas.save(); drawContext.canvas.clipPath(p); drawContent(); drawContext.canvas.restore() } }
/** True on the pages above the tabs: the tabs keep the distance to the edge of the screen. */ val LocalHome = staticCompositionLocalOf { false }

@Composable fun Stage(a: App, nav: Nav) { val started by a.started.collectAsState(); val trouble by a.trouble.collectAsState(); val taste by a.diary.taste.collectAsState(); val c = LocalContext.current; val phoneStill = remember { android.provider.Settings.Global.getFloat(c.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
    CompositionLocalProvider(LocalApp provides a, LocalNav provides nav, LocalStill provides (taste.calm || phoneStill)) { Box(Modifier.fillMaxSize().background(house.deep)) {
        when { !started -> Raising(trouble); !taste.ready -> Welcome(); else -> Pages(nav) } } } }

/** While the dictionary is laid out, once after the installation. */
@Composable private fun Raising(trouble: String) { val a = LocalApp.current; val clock = rememberClock(calm = 90f); var slow by remember { mutableStateOf(false) }; LaunchedEffect(Unit) { delay(900); slow = true }
    Column(Modifier.fillMaxSize().sky("", house, clock).safeDrawingPadding().padding(28.dp), Arrangement.Center, Alignment.CenterHorizontally) { Duo("word", "சொல்", "glow", house, clock, height = 84.dp); Spacer(Modifier.height(30.dp))
        if (trouble.isNotEmpty()) { Say(trouble, align = TextAlign.Center); Spacer(Modifier.height(18.dp)); Main("Try again") { a.scope.launch { a.begin() } } } else if (slow) Quiet("Setting up 55,000 words. This happens once.", align = TextAlign.Center) } }

@Composable private fun Pages(nav: Nav) { val top = nav.leaves.lastOrNull { !it.going }; val solid by remember { derivedStateOf { nav.leaves.indexOfLast { it.open.value >= 1f && !it.going } } }; val still = LocalStill.current
    BackHandler(top != null || nav.tab != Tab.TODAY) { if (top != null) nav.back() else nav.tab = Tab.TODAY }
    @Composable fun layer(i: Int, content: @Composable () -> Unit) { val hidden = i < solid; val front = i == nav.leaves.lastIndex || i == nav.leaves.indexOfLast { !it.going }; Box(Modifier.fillMaxSize().zIndex(i + 1f)/* What is covered is not there at all: not drawn, and not in the way of those who have the page read to them. */.layout { m, c -> val p = m.measure(c); layout(p.width, p.height) { if (!hidden) p.place(0, 0) } }.then(if (front) Modifier else Modifier.clearAndSetSemantics {})) { CompositionLocalProvider(LocalFront provides front) { content() } } }
    layer(-1) { Home(nav) }
    nav.leaves.toList().forEachIndexed { i, l -> key(l) {
        LaunchedEffect(l.going) { if (l.going) { l.open.animateTo(0f, if (still) snap() else tween(340, easing = CubicBezierEasing(.6f, 0f, .8f, .4f))); nav.leaves.remove(l) } else l.open.animateTo(1f, if (still) snap() else tween(560, easing = CubicBezierEasing(.2f, .7f, .2f, 1f))) }
        layer(i) { Box(Modifier.fillMaxSize().opening { l.open.value }.background(house.deep)) { when (val p = l.page) { is Page.Word -> WordPage(p.word); is Page.Show -> Show(p.only); Page.Ten -> Ten { nav.back() }; Page.Night -> Night(); Page.Voices -> Voices(); Page.News -> News(); Page.Papers -> Papers(); Page.Test -> Retest() } } } } } }

@Composable private fun Home(nav: Nav) = Column(Modifier.fillMaxSize()) { Box(Modifier.weight(1f)) { CompositionLocalProvider(LocalHome provides true) { when (nav.tab) { Tab.TODAY -> Today(); Tab.WORDS -> Words(); Tab.GROWN -> Grown(); Tab.SETTINGS -> Settings() } } }
    Ribbon(nav)
    val g = if (nav.tab == Tab.GROWN) gradeOf("grow") else house; Row(Modifier.fillMaxWidth().background(lerp(g.deep, Color.Black, .3f)).navigationBarsPadding().padding(horizontal = 8.dp, vertical = 6.dp).semantics { isTraversalGroup = true }, Arrangement.SpaceEvenly) { for (t in Tab.entries) { val on = t == nav.tab; Column(Modifier.weight(1f).tap(role = Role.Tab, shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp)) { nav.tab = t }.semantics { selected = on }.padding(vertical = 7.dp), horizontalAlignment = Alignment.CenterHorizontally) { Mark(t.sign, if (on) g.high else g.soft, 25.dp); Spacer(Modifier.height(3.dp)); Say(t.title, size = 12.sp, color = if (on) g.high else g.soft, weight = if (on) 700 else 550, lines = 1) } } } }

/** What is scrolled up goes out before it reaches the clock and the buttons at the head of the page. [head]: how much stands there. */
@Composable fun Modifier.veil(s: ScrollState, head: Dp = 0.dp): Modifier { val bar = WindowInsets.statusBars.getTop(LocalDensity.current); return graphicsLayer { compositingStrategy = if (s.value > 0) CompositingStrategy.Offscreen else CompositingStrategy.Auto }.drawWithContent { drawContent(); val k = (s.value / 40.dp.toPx()).coerceIn(0f, 1f); val h = bar + (head + 20.dp).toPx(); if (k > 0) drawRect(Brush.verticalGradient(0f to Color.Black.copy(alpha = 1 - k), (1 - 24.dp.toPx() / h) .coerceAtLeast(.3f) to Color.Black.copy(alpha = 1 - k), 1f to Color.Black, endY = h), size = Size(size.width, h), blendMode = BlendMode.DstIn) } }

/** A page with a way back at its head. */
@Composable fun Sheet(title: String, act: String = "", content: @Composable ColumnScope.() -> Unit) { val nav = LocalNav.current; val clock = rememberClock(calm = 8f); val s = rememberScrollState(); Column(Modifier.fillMaxSize().sky(act, ink, clock, .55f).veil(s).verticalScroll(s).safeDrawingPadding().padding(horizontal = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) { Column(Modifier.column()) { Spacer(Modifier.height(10.dp)); Round(Sign.BACK, "Back") { nav.back() }; Spacer(Modifier.height(18.dp)); Title(title); Spacer(Modifier.height(18.dp)); content(); Spacer(Modifier.height(40.dp)) } } }

/** What has to be said without stopping the lesson: one line above the tabs. */
@Composable private fun Ribbon(nav: Nav) { val a = LocalApp.current; val c = LocalContext.current; val g = house; val playing by a.reel.on.collectAsState(); val e by a.reel.now.collectAsState(); val up by a.updates.state.collectAsState(); val later by a.updates.later.collectAsState(); val fresh by a.updates.fresh.collectAsState(); val taste by a.diary.taste.collectAsState(); var bell by remember { mutableStateOf(!a.cues.asks()) }; androidx.lifecycle.compose.LifecycleResumeEffect(Unit) { bell = !a.cues.asks(); onPauseOrDispose {} }
    fun settings() { runCatching { c.startActivity(android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, c.packageName)) } }
    val ask = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { bell = !a.cues.asks(); if (!it) settings() }
    @Composable fun line(text: String, yes: String, no: (() -> Unit)?, on: () -> Unit) = Row(Modifier.fillMaxWidth().background(lerp(g.body, g.deep, .35f)).padding(start = 18.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) { Say(text, Modifier.weight(1f).padding(vertical = 10.dp), 15.sp, weight = 550, lines = 2); Box(Modifier.heightIn(min = 48.dp).tap(on = on).padding(horizontal = 12.dp), Alignment.Center) { Say(yes, size = 15.sp, color = g.label, weight = 700) }; if (no != null) Round(Sign.CLOSE, "Not now", size = 44.dp, on = no) }
    when { playing -> Row(Modifier.fillMaxWidth().background(lerp(g.body, g.deep, .35f)).tap { nav.go(Page.Night) }.padding(start = 18.dp, end = 8.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) { Say("Playing: ${e?.word.orEmpty()}", Modifier.weight(1f), 16.sp, weight = 550, lines = 1); Round(Sign.PAUSE, "Pause listening", size = 46.dp) { a.reel.stop(true) } }
        nav.tab != Tab.TODAY -> {}
        fresh -> line("Tenfold is now ${tenfold.app.BuildConfig.VERSION_NAME}", "What is new", { a.updates.read() }) { a.updates.read(); nav.go(Page.News) }
        up.step in setOf(tenfold.app.Updater.Step.NEW, tenfold.app.Updater.Step.READY) && System.currentTimeMillis() > later -> line("Tenfold ${up.release?.name} is here", "See it", { a.updates.rest() }) { nav.go(Page.News) }
        !bell && taste.rhythm.on -> line("My messages are blocked, so words can't come to you.", "Allow", { a.cues.later(); bell = true }) { if (android.os.Build.VERSION.SDK_INT >= 33) ask.launch(android.Manifest.permission.POST_NOTIFICATIONS) else settings() } } }
