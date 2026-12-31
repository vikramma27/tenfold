package tenfold.app.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.input.pointer.*
import kotlin.math.*

/** One blade of the ten: how far its word has come (0 unseen, 0.5 met, 1 learnt) and its colours. */
class Blade(val how: Float, val grade: Grade)

/** The opening of a camera with ten blades. [open] 0 to 1. The same geometry makes the icon. */
fun DrawScope.iris(blades: List<Blade>, open: Float, turn: Float, center: Offset = this.center, radius: Float = size.minDimension / 2, lift: (Int) -> Float = { 0f }) {
    val n = 10; val hole = radius * (.07f + .60f * open); val twist = turn + open * 1.15f
    fun v(i: Int) = (i * 2 * PI / n + twist).toFloat().let { Offset(center.x + hole * cos(it), center.y + hole * sin(it)) }
    fun out(from: Offset, d: Offset): Offset { val f = from - center; val b = f.x * d.x + f.y * d.y; val c = f.x * f.x + f.y * f.y - radius * radius; return from + d * (-b + sqrt(b * b - c)) }
    for (i in 0 until n) { val a = v(i); val b = v(i + 1); val z = v(i - 1); val d1 = (b - a).let { it / it.getDistance() }; val d0 = (a - z).let { it / it.getDistance() }
        // A blade: its edge at the opening, and two straight cuts out to the ring.
        val p1 = out(b, d1); val p0 = out(a, d0); val a0 = atan2(p0.y - center.y, p0.x - center.x); val a1 = atan2(p1.y - center.y, p1.x - center.x); var sweep = a0 - a1; while (sweep > PI) sweep -= (2 * PI).toFloat(); while (sweep < -PI) sweep += (2 * PI).toFloat()
        val p = Path().apply { moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(p1.x, p1.y); arcTo(Rect(center, radius), Math.toDegrees(a1.toDouble()).toFloat(), Math.toDegrees(sweep.toDouble()).toFloat(), false); close() }
        val s = blades.getOrNull(i) ?: Blade(0f, house); val mid = a1 + sweep / 2; val up = lift(i); val far = Offset(center.x + radius * cos(mid), center.y + radius * sin(mid))
        val low = lerp(house.deep, s.grade.body, .40f + .60f * s.how); val high = lerp(lerp(house.deep, s.grade.body, .8f), s.grade.high, (s.how - .35f).coerceIn(0f, 1f) * 1.3f + up * .34f)
        drawPath(p, Brush.linearGradient(listOf(high, low), far, a)); drawPath(p, Color.Black.copy(alpha = .34f), style = Stroke(radius * .012f)); drawLine(s.grade.high.copy(alpha = .25f + .6f * s.how), a, p0, radius * .012f, StrokeCap.Round) }
    drawCircle(house.ink.copy(alpha = .22f), radius, center, style = Stroke(radius * .012f))
}

/** Which blade lies under the finger, or -1 for the opening and the outside. */
private fun blade(p: Offset, c: Offset, radius: Float, open: Float, turn: Float): Int { val d = p - c; val r = d.getDistance(); if (r > radius) return -1; val hole = radius * (.07f + .60f * open); if (r < hole * .9f) return -2; val a = atan2(d.y, d.x); val swirl = acos((hole * .95f / r).coerceIn(-1f, 1f)); val k = ((a - turn - open * 1.15f - swirl) / (2 * PI) * 10); return ((floor(k).toInt() % 10) + 10) % 10 }

@Composable fun Iris(blades: List<Blade>, open: Float, m: Modifier = Modifier, clock: Clock, onBlade: (Int) -> Unit = {}, onHole: () -> Unit = {}) {
    val still = LocalStill.current; val o by animateFloatAsState(open, if (still) snap() else spring(.62f, 42f), label = "iris"); var hit by remember { mutableIntStateOf(-1) }; val up by animateFloatAsState(if (hit >= 0) 1f else 0f, tween(160), label = "lift")
    androidx.compose.foundation.layout.Box(m.pointerInput(blades.size) { detectTapGestures(onPress = { hit = blade(it, Offset(size.width / 2f, size.height / 2f), minOf(size.width, size.height) / 2f, o, turnOf(clock.t)); tryAwaitRelease(); hit = -1 }) { val b = blade(it, Offset(size.width / 2f, size.height / 2f), minOf(size.width, size.height) / 2f, o, turnOf(clock.t)); if (b >= 0) onBlade(b) else if (b == -2) onHole() } }, Alignment.Center) {
        Canvas(Modifier.matchParentSize()) { val lit = blades.sumOf { it.how.toDouble() }.toFloat() / 10
            drawCircle(Brush.radialGradient(listOf(house.high.copy(alpha = .10f + .5f * lit), Color.Transparent), center, size.minDimension * .72f), size.minDimension * .72f); iris(blades, o, turnOf(clock.t)) { if (it == hit) up * 1.6f else if (still) 0f else .75f * ((1 + cos((it / 10f - clock.t * .07f) * 2 * PI.toFloat())) / 2).pow(5) } } } }
private fun turnOf(t: Float) = -1.3f + .05f * sin(t * .35f)
