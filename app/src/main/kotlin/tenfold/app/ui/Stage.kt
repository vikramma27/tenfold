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
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import tenfold.app.App
import kotlin.math.*

sealed interface Page { data class Word(val word: String) : Page; data class Show(val only: List<String>? = null, val nr: Long = System.nanoTime()) : Page; data object Night : Page; data object Voices : Page; data object News : Page; data object Papers : Page; data object Test : Page }
enum class Tab(val title: String, val sign: Sign) { TODAY("Today", Sign.IRIS), WORDS("Words", Sign.BOOK), GROWN("Grown", Sign.BARS), SETTINGS("Settings", Sign.GEAR) }
val LocalApp = staticCompositionLocalOf<App> { error("no app") }; val LocalNav = staticCompositionLocalOf<Nav> { error("no way") }

/** Where the person is. Pages open and close like the iris of a camera. */
@Stable class Nav { class Leaf(val page: Page) { val open = Animatable(0f); var going by mutableStateOf(false) }
    val leaves = mutableStateListOf<Leaf>(); var tab by mutableStateOf(Tab.TODAY)
    fun go(p: Page) {
        // One sitting at a time: a message leads back to the one that is open.
        if (p is Page.Show) leaves.lastOrNull { !it.going && it.page is Page.Show }?.let { old -> if (p.only == null && (old.page as Page.Show).only == null) { leaves.drop(leaves.indexOf(old) + 1).forEach { it.going = true }; return } else old.going = true }
        if (leaves.lastOrNull { !it.going }?.page == p) return; leaves += Leaf(p) }
    fun back() { leaves.lastOrNull { !it.going }?.going = true }
    fun home() { leaves.forEach { it.going = true }; tab = Tab.TODAY } }

/** Ten straight edges, as the blades leave them. */
private class Opening(val x: Float) : Shape { override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline { val r = hypot(size.width, size.height) * .53f * x / cos(PI.toFloat() / 10); val t = (1 - x) * 1.4f; return Outline.Generic(Path().apply { for (i in 0 until 10) { val a = i * PI.toFloat() / 5 + t; val px = size.width / 2 + r * cos(a); val py = size.height * .46f + r * sin(a); if (i == 0) moveTo(px, py) else lineTo(px, py) }; close() }) } }

@Composable fun Stage(a: App, nav: Nav) { val started by a.started.collectAsState(); val trouble by a.trouble.collectAsState(); val taste by a.diary.taste.collectAsState(); val c = LocalContext.current; val phoneStill = remember { android.provider.Settings.Global.getFloat(c.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
    CompositionLocalProvider(LocalApp provides a, LocalNav provides nav, LocalStill provides (taste.calm || phoneStill)) { Box(Modifier.fillMaxSize().background(house.deep)) {
        when { !started -> Raising(trouble); !taste.ready -> Welcome(); else -> Pages(nav) } } } }

/** While the dictionary is laid out, once after the installation. */
@Composable private fun Raising(trouble: String) { val a = LocalApp.current; val clock = rememberClock(calm = 90f); var slow by remember { mutableStateOf(false) }; LaunchedEffect(Unit) { delay(900); slow = true }
    Column(Modifier.fillMaxSize().sky("", house, clock).safeDrawingPadding().padding(28.dp), Arrangement.Center, Alignment.CenterHorizontally) { Iris(List(10) { Blade(.25f, house) }, .12f + .06f * sin(clock.t), Modifier.size(190.dp), clock); Spacer(Modifier.height(34.dp))
        if (trouble.isNotEmpty()) { Say(trouble, align = TextAlign.Center); Spacer(Modifier.height(18.dp)); Main("Try again") { a.scope.launch { a.begin() } } } else if (slow) Quiet("Setting up 55,000 words. This happens once.", align = TextAlign.Center) } }

@Composable private fun Pages(nav: Nav) { val top = nav.leaves.lastOrNull { !it.going }; val solid = nav.leaves.indexOfLast { it.open.value >= 1f && !it.going }; val still = LocalStill.current
    BackHandler(top != null || nav.tab != Tab.TODAY) { if (top != null) nav.back() else nav.tab = Tab.TODAY }
    @Composable fun layer(i: Int, content: @Composable () -> Unit) { val hidden = i < solid; val front = i == nav.leaves.lastIndex || i == nav.leaves.indexOfLast { !it.going }; Box(Modifier.fillMaxSize().then(if (front) Modifier else Modifier.clearAndSetSemantics {}).drawWithContent { if (!hidden) drawContent() }) { CompositionLocalProvider(LocalFront provides front) { content() } } }
    layer(-1) { Home(nav) }
    nav.leaves.toList().forEachIndexed { i, l -> key(l) {
        LaunchedEffect(l.going) { if (l.going) { l.open.animateTo(0f, if (still) snap() else tween(340, easing = CubicBezierEasing(.6f, 0f, .8f, .4f))); nav.leaves.remove(l) } else l.open.animateTo(1f, if (still) snap() else tween(560, easing = CubicBezierEasing(.2f, .7f, .2f, 1f))) }
        layer(i) { Box(Modifier.fillMaxSize().then(if (l.open.value < 1f) Modifier.clip(Opening(l.open.value)) else Modifier).background(house.deep)) { when (val p = l.page) { is Page.Word -> WordPage(p.word); is Page.Show -> Show(p.only); Page.Night -> Night(); Page.Voices -> Voices(); Page.News -> News(); Page.Papers -> Papers(); Page.Test -> Retest() } } } } } }

@Composable private fun Home(nav: Nav) = Column(Modifier.fillMaxSize()) { Box(Modifier.weight(1f)) { when (nav.tab) { Tab.TODAY -> Today(); Tab.WORDS -> Words(); Tab.GROWN -> Grown(); Tab.SETTINGS -> Settings() } }
    val g = if (nav.tab == Tab.GROWN) gradeOf("grow") else house; Row(Modifier.fillMaxWidth().background(lerp(g.deep, Color.Black, .3f)).navigationBarsPadding().padding(horizontal = 8.dp, vertical = 6.dp).semantics { isTraversalGroup = true }, Arrangement.SpaceEvenly) { for (t in Tab.entries) { val on = t == nav.tab; Column(Modifier.weight(1f).tap(role = Role.Tab, shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp)) { nav.tab = t }.semantics { selected = on }.padding(vertical = 7.dp), horizontalAlignment = Alignment.CenterHorizontally) { Mark(t.sign, if (on) g.high else g.soft, 25.dp); Spacer(Modifier.height(3.dp)); Say(t.title, size = 12.sp, color = if (on) g.high else g.soft, weight = if (on) 700 else 550, lines = 1) } } } }

/** What is scrolled up goes out before it reaches the clock and the buttons at the head of the page. [head]: how much stands there. */
@Composable fun Modifier.veil(s: ScrollState, head: Dp = 0.dp): Modifier { val bar = WindowInsets.statusBars.getTop(LocalDensity.current); return graphicsLayer { compositingStrategy = if (s.value > 0) CompositingStrategy.Offscreen else CompositingStrategy.Auto }.drawWithContent { drawContent(); val k = (s.value / 40.dp.toPx()).coerceIn(0f, 1f); val h = bar + (head + 20.dp).toPx(); if (k > 0) drawRect(Brush.verticalGradient(0f to Color.Black.copy(alpha = 1 - k), (1 - 24.dp.toPx() / h) .coerceAtLeast(.3f) to Color.Black.copy(alpha = 1 - k), 1f to Color.Black, endY = h), size = Size(size.width, h), blendMode = BlendMode.DstIn) } }

/** A page with a way back at its head. */
@Composable fun Sheet(title: String, act: String = "", content: @Composable ColumnScope.() -> Unit) { val nav = LocalNav.current; val clock = rememberClock(calm = 8f); val s = rememberScrollState(); Column(Modifier.fillMaxSize().sky(act, ink, clock, .55f).veil(s).verticalScroll(s).safeDrawingPadding().padding(horizontal = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) { Column(Modifier.column()) { Spacer(Modifier.height(10.dp)); Round(Sign.BACK, "Back") { nav.back() }; Spacer(Modifier.height(18.dp)); Title(title); Spacer(Modifier.height(18.dp)); content(); Spacer(Modifier.height(40.dp)) } } }
