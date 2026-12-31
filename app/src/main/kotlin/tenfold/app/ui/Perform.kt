package tenfold.app.ui

import android.graphics.BlurMaskFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.Typeface
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import androidx.core.content.res.ResourcesCompat
import kotlinx.coroutines.*
import tenfold.app.R
import kotlin.math.*

/** One word cut from the variable typeface so that it fills its frame: short words grow wide, long ones narrow. */
private class Cut(val paths: List<Path>, val at: FloatArray, val wide: FloatArray, val size: Float, val dots: List<FloatArray>)
/** The same word in several weights, from hair to heavy. */
private class Cast(val steps: List<Cut>, val width: Float) { fun of(weight: Float) = steps[((weight.coerceIn(0f, 1f)) * (steps.size - 1)).roundToInt()]; val n get() = steps[0].paths.size }

private fun cut(face: Typeface, word: String, width: Float, height: Float, steps: Int): Cast {
    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = face }; fun set(w: Int, x: Float) { p.fontVariationSettings = "'wght' $w, 'wdth' $x" }
    // Find the width of the letters first, at the weight they rest in; then the size.
    var size = height * .92f; p.textSize = size; var lo = 50f; var hi = 150f; set(800, 150f)
    if (p.measureText(word) < width) lo = 150f else { set(800, 50f); if (p.measureText(word) > width) { hi = 50f; lo = 50f; size *= width / p.measureText(word); p.textSize = size } else repeat(9) { val m = (lo + hi) / 2; set(800, m); if (p.measureText(word) > width) hi = m else lo = m } }
    val all = (0 until steps).map { k -> set(if (steps == 1) 800 else 100 + 800 * k / (steps - 1), lo); val at = FloatArray(word.length); val w = FloatArray(word.length); var x = 0f; val total = p.measureText(word)
        // Kerning included: each letter starts where the text up to it ends.
        val l = word.indices.map { i -> x = if (i == 0) 0f else p.measureText(word, 0, i); at[i] = x - total / 2; w[i] = p.measureText(word, i, i + 1); Path().also { p.getTextPath(word, i, i + 1, 0f, 0f, it) } }
        Cut(l, at, w, size, if (k == steps - 1 || steps == 1) l.map(::outline) else emptyList()) }
    return Cast(all, all.last().let { it.at.last() + it.wide.last() - it.at[0] })
}
private fun outline(p: Path): FloatArray { val m = PathMeasure(p, false); val out = ArrayList<Float>(); val q = FloatArray(2); var length = 0f; do length += m.length while (m.nextContour()); val step = (length / 26).coerceAtLeast(1f); m.setPath(p, false); do { var d = 0f; while (d < m.length) { if (m.getPosTan(d, q, null)) { out += q[0]; out += q[1] }; d += step } } while (m.nextContour()); return out.toFloatArray() }

/** Where a letter is at one moment. Lengths are parts of the letter height. */
private class Pose { var x = 0f; var y = 0f; var turn = 0f; var sx = 1f; var sy = 1f; var alpha = 1f; var lean = 0f; var weight = 1f; fun clear() { x = 0f; y = 0f; turn = 0f; sx = 1f; sy = 1f; alpha = 1f; lean = 0f; weight = .875f } }
private fun out3(x: Float) = 1 - (1 - x.coerceIn(0f, 1f)).pow(3); private fun in3(x: Float) = x.coerceIn(0f, 1f).pow(3); private fun smooth(x: Float) = x.coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
private fun spring(x: Float, f: Float = 9f, d: Float = 4.2f) = if (x <= 0) 0f else 1 - exp(-d * x) * cos(f * x)
private fun bounce(x: Float): Float { if (x <= 0) return 0f; if (x < .5f) return 4 * x * x; val b = x - .5f; return if (b < .3f) 1 - (.09f - (b - .15f) * (b - .15f) * 4).coerceAtLeast(0f) * 1.6f else if (b < .46f) 1 - ((.0064f - (b - .38f) * (b - .38f)) * 6).coerceAtLeast(0f) else 1f }
private fun rnd(i: Int, k: Int = 0): Float { val x = sin(i * 127.1f + k * 311.7f + 4.1f) * 43758.547f; return x - floor(x) }
private val WEIGHTS = setOf("fade", "grow", "pulse", "still", "drift")

private fun pose(act: String, i: Int, n: Int, t: Float, o: Pose) { o.clear(); val u = if (n > 1) i / (n - 1f) else .5f; val c = u - .5f; val r = rnd(i); val s = if (r > .5f) 1 else -1
    when (act) {
        "fall" -> { val d = t - .35f - .5f * r; val b = bounce(d * 1.15f); o.y = -4.2f * (1 - b); o.turn = s * 26 * (1 - b) + if (i == n - 1) 9f * spring(t - 1.6f, 7f, 1.6f) else 0f; if (i == n - 1) o.y += .10f * smooth((t - 1.6f) * 2) }
        "rise" -> { val e = spring(t - .1f - .09f * i, 5f, 3.6f); o.y = 2.6f * (1 - e) - .38f * c * smooth((t - .5f) / 1.6f) + .03f * sin(t * 1.5f + i * .6f); o.turn = -5f * smooth((t - .5f) / 1.6f); o.alpha = smooth((t - .1f - .09f * i) * 4) }
        "burn" -> { val e = smooth((t - .06f * i) * 1.6f); o.alpha = e; o.sy = 1 + .07f * sin(t * 13 + i * 2.1f) * e + .25f * (1 - e); o.lean = .05f * sin(t * 7 + i); o.y = .02f * sin(t * 17 + i * 3) }
        "freeze" -> { val k = min(t, .95f); o.x = (1 - out3(k / .95f)) * 1.6f * (if (i % 2 == 0) 1 else -1); o.lean = (1 - smooth(t / .95f)) * .5f; val sh = if (t in .95f..1.5f) (1.5f - t) else 0f; o.x += .03f * sin(t * 90 + i) * sh }
        "flow" -> { val e = smooth(t / 1.1f - .05f * i); val a = .07f + .26f * exp(-t * .55f); o.y = a * sin(t * 2.2f - i * .75f); o.turn = a * 46 * cos(t * 2.2f - i * .75f); o.alpha = e; o.x = -.5f * (1 - e) }
        "drift" -> { val q = t; val gone = smooth((q - 2.2f - .16f * i) / 1.5f) * (1 - smooth((q - 6.2f - .07f * i) / 1.2f)); val e = if (t < 9) smooth((t - .08f * i) / .9f) else 1f; o.alpha = e * (1 - gone); o.x = .9f * gone; o.y = -.55f * gone + .03f * sin(t * 1.2f + i); o.turn = 14 * gone * s; o.weight = .5f - .5f * gone }
        "shatter" -> { o.alpha = smooth(t * 4); if (t > .8f) { val k = exp(-(t - .8f) * 6); o.x = .06f * sin(t * 80 + i) * k; o.y = .06f * cos(t * 70 + i * 2) * k } }
        "grow" -> { val e = spring(t - .12f - .13f * i, 6f, 4.4f); o.sy = e.coerceAtLeast(.001f); o.sx = .55f + .45f * smooth((t - .3f - .13f * i) / 1.1f); o.weight = .1f + .8f * smooth((t - .4f - .12f * i) / 1.7f); o.lean = .05f * sin(t * 1.3f + i * .8f) * smooth(t - 1.5f) }
        "glow" -> { o.alpha = smooth((t - abs(c) * 1.1f) / 1.0f); o.sx = 1 + .02f * sin(t * 1.4f); o.sy = o.sx }
        "dark" -> { o.alpha = smooth(t / 1.4f); o.y = .015f * sin(t * .7f + i) }
        "fade" -> { val e = smooth((t - .7f - .1f * i) / 2.6f); o.alpha = smooth(t * 3) * (1 - .15f * e); o.weight = .95f - .60f * e; o.sy = 1 - .20f * e * u; o.sx = 1 - .05f * e; o.y = .10f * e * u }
        "tremble" -> { o.alpha = smooth(t * 3); val a = .012f + .05f * max(0f, sin(t * 1.7f)).pow(4) + .09f * exp(-t * 2); o.x = a * sin(t * 47 + i * 5.3f); o.y = a * cos(t * 53 + i * 3.1f); o.turn = a * 60 * sin(t * 41 + i * 2.7f) }
        "rush" -> { val e = spring(t - .035f * (n - i), 6f, 5f); o.x = -9f * (1 - e); o.lean = -.24f * smooth(t * 2) - .5f * (1 - e).coerceIn(-1f, 1f); o.y = .008f * sin(t * 30 + i) * exp(-t * .2f) }
        "spin" -> { val e = out3((t - .06f * i) / 2.3f); o.turn = 540 * (1 - e) * s + (r - .5f) * 14 * e + 4 * sin(t * 1.1f + i); o.alpha = smooth((t - .06f * i) * 3); o.y = .05f * (rnd(i, 2) - .5f) * e; o.sx = .7f + .3f * e; o.sy = o.sx }
        "press" -> { val d = t - .25f; val b = if (d < .22f) in3(d / .22f) else 1f; o.y = -3.4f * (1 - b); val q = if (d > .22f) 1 - .30f * (1 - exp(-(d - .22f) * 9)) - .30f * exp(-(d - .22f) * 7) * cos((d - .22f) * 22) else 1.1f; o.sy = q.coerceIn(.35f, 1.2f); o.alpha = if (d < 0) 0f else 1f }
        "spread" -> { val e = spring(t - .15f, 4.2f, 2.6f); o.x = -c * n * .62f * (1 - e); o.y = .18f * sin(i * 2.4f) * exp(-t * 1.1f); o.alpha = smooth(t * 3); o.sx = .6f + .4f * e.coerceAtMost(1.1f) }
        "hide" -> { val q = (t * .8f - i * .22f) % 5.2f; val peek = if (t < .9f) 0f else smooth((t - .9f - .06f * i) / .8f); val duck = if (t > 4 && q in 0f..1.1f) sin(q / 1.1f * PI.toFloat()) * (1 - smooth((t - 9) / 2)) else 0f; o.y = 1.05f * (1 - peek) + .72f * duck + (if (t in .2f..0.9f && i == n / 2) -.45f * sin((t - .2f) / .7f * PI.toFloat()) else 0f) }
        "split" -> { o.alpha = smooth(t * 4) }
        "weave" -> { val e = smooth((t - .1f - .07f * i) / 1.1f); o.y = (if (i % 2 == 0) -1 else 1) * (2.2f * (1 - e) + .045f * sin(t * 1.1f) * e); o.alpha = e }
        "pulse" -> { val q = (t % 1.25f) / 1.25f; val k = exp(-((q - .08f) / .05f).pow(2)) + .7f * exp(-((q - .27f) / .06f).pow(2)); val b = k * (.4f + .6f * smooth(t)); o.sx = 1 + .075f * b; o.sy = 1 + .10f * b; o.weight = .62f + .38f * b; o.alpha = smooth(t * 2); o.x = c * n * .035f * b }
        else -> { val e = smooth((t - .1f) / 2f); o.alpha = e; o.x = c * n * .10f * (1 - e); o.weight = .55f }
    } }

/**
 * A word that acts out what it means. A touch pushes its letters aside and starts it again.
 * [said]: 0 to 1 while the word is spoken; [heard]: which letters were heard when the person said it.
 */
@Composable fun Perform(word: String, act: String, g: Grade, clock: Clock, m: Modifier = Modifier, height: Dp = 132.dp, said: () -> Float = { -1f }, heard: BooleanArray? = null, onTap: () -> Unit = {}) {
    val c = LocalContext.current; val face = remember { ResourcesCompat.getFont(c, R.font.anybody)!! }; val still = LocalStill.current; val scope = rememberCoroutineScope(); val finger = remember { mutableStateOf(Offset.Unspecified) }; val push = remember { androidx.compose.animation.core.Animatable(0f) }
    BoxWithConstraints(m.fillMaxWidth().height(height * 1.9f).semantics { contentDescription = word; role = Role.Button; onClick("Say it") { onTap(); true } }.pointerInput(word) { awaitEachGesture { val d = awaitFirstDown(requireUnconsumed = false); finger.value = d.position; clock.wake(); scope.launch { push.animateTo(1f, androidx.compose.animation.core.tween(140)) }; var moved = false
        while (true) { val e = awaitPointerEvent(); val p = e.changes.first(); if ((p.position - d.position).getDistance() > viewConfiguration.touchSlop) moved = true; finger.value = p.position; if (!p.pressed) break }
        scope.launch { push.animateTo(0f, androidx.compose.animation.core.spring(.35f, 160f)) }; if (!moved) { clock.again(); onTap() } } }) {
        val w = constraints.maxWidth.toFloat(); val h = with(LocalDensity.current) { height.toPx() }; val cast by produceState<Cast?>(null, word, w, h) { value = withContext(Dispatchers.Default) { cut(face, word, w * .90f, h, if (act in WEIGHTS) 9 else 1) } }
        val fill = remember { Paint(Paint.ANTI_ALIAS_FLAG) }; val o = remember { Pose() }; val halo = remember(h) { Paint(Paint.ANTI_ALIAS_FLAG).apply { maskFilter = BlurMaskFilter(h * .16f, BlurMaskFilter.Blur.NORMAL) } }; val tmp = remember { Path() }
        Canvas(Modifier.fillMaxSize()) { val k = cast ?: return@Canvas; val t = if (still) 60f else clock.since; val nc = drawContext.canvas.nativeCanvas; val mid = size.width / 2; val base = size.height * .62f; val em = k.steps[0].size * .72f; val inkC = g.ink.toArgb(); val hi = g.high.toArgb(); val say = said(); val floor = em * (if (word.any { it in "gjpqy" }) .34f else .02f)
            // The floor shakes when something heavy lands.
            val shake = if (act == "press" && t in .47f..1.1f) em * .05f * sin(t * 70) * (1.1f - t) else 0f
            nc.save(); nc.translate(mid, base + shake); if (act == "hide") { nc.clipRect(-mid, -size.height, mid, floor) }
            for (i in 0 until k.n) { if (act == "still" || act == "drift" && still) o.clear(); pose(act, i, k.n, t, o); if (act == "drift" && still) o.clear(); if (o.alpha <= .003f && act != "drift") continue; val q = k.of(o.weight); val lw = q.wide[i]; val cx = q.at[i] + lw / 2; var dx = o.x * em; var dy = o.y * em; if (act == "hide" && dy > 0) dy *= 1 + floor / em
                if (push.value > .001f && finger.value.isSpecified) { val f = Offset(mid + cx - finger.value.x, base - em * .35f - finger.value.y); val d = f.getDistance().coerceAtLeast(1f); val a = push.value * exp(-(d / (em * 1.1f)).pow(2)) * em * .55f; dx += f.x / d * a; dy += f.y / d * a; o.turn += f.x / d * a / em * 40 }
                val color = when { heard != null && i < heard.size -> if (heard[i]) hi else g.ink.copy(alpha = .38f).toArgb(); say >= 0 -> lerp(g.ink, g.high, (1 - abs(say * (k.n + 1) - i - .5f) / 1.6f).coerceIn(0f, 1f)).toArgb(); else -> inkC }
                fun put(p: Paint, path: Path = q.paths[i]) { nc.save(); nc.translate(cx + dx, dy); if (o.turn != 0f) nc.rotate(o.turn, 0f, -em * .36f); if (o.lean != 0f) nc.skew(o.lean, 0f); nc.scale(o.sx, o.sy); nc.translate(-lw / 2, 0f); nc.drawPath(path, p); nc.restore() }
                fill.shader = null; fill.color = color; fill.alpha = (255 * o.alpha.coerceIn(0f, 1f)).toInt()
                when (act) {
                    "glow" -> { halo.color = hi; halo.alpha = (170 * o.alpha * (.75f + .25f * sin(t * 1.6f + i * .3f))).toInt().coerceIn(0, 255); put(halo); put(fill) }
                    "burn" -> { halo.color = hi; halo.alpha = (120 * o.alpha * (.7f + .3f * sin(t * 9 + i * 2))).toInt().coerceIn(0, 255); put(halo); if (heard == null && say < 0) { fill.shader = android.graphics.LinearGradient(0f, -em * (1.05f + .12f * sin(t * 5 + i)), 0f, 0f, intArrayOf(hi, g.ink.toArgb(), g.ink.toArgb()), floatArrayOf(0f, .55f, 1f), android.graphics.Shader.TileMode.CLAMP) }; put(fill) }
                    "freeze" -> { if (heard == null && say < 0) fill.shader = android.graphics.LinearGradient(0f, -em * 1.1f, 0f, em * .1f, intArrayOf(android.graphics.Color.WHITE, inkC, hi), floatArrayOf(0f, .45f, 1f), android.graphics.Shader.TileMode.CLAMP); put(fill) }
                    "dark" -> { val lamp = if (still) 0f else sin(t * .55f - 1.2f) * mid * .8f; if (heard == null && say < 0) fill.shader = android.graphics.RadialGradient(lamp - (cx + dx) + lw / 2, -em * .4f, em * 2.1f, intArrayOf(inkC, g.ink.copy(alpha = .58f).toArgb()), floatArrayOf(.25f, 1f), android.graphics.Shader.TileMode.CLAMP); put(fill) }
                    "rush" -> { val v = (1 - spring(t - .035f * (k.n - i), 6f, 5f)).coerceIn(-1f, 1f); val dx0 = dx; for (j in 5 downTo 1) { fill.color = hi; fill.alpha = (46 * (1 - j / 6f) + 90 * abs(v)).toInt().coerceIn(0, 140); dx = dx0 - em * j * (.07f + 1.4f * abs(v)); put(fill) }; dx = dx0; fill.color = color; fill.alpha = 255; put(fill) }
                    "split" -> { val e = spring(t - .8f, 7f, 5f); val y = -em * .40f; for (half in 0..1) { nc.save(); val dir = if (half == 0) -1 else 1; nc.translate(em * .10f * e * dir, em * .055f * e * dir); if (half == 0) nc.clipRect(-size.width, -size.height, size.width, y) else nc.clipRect(-size.width, y, size.width, size.height); put(fill); nc.restore() } }
                    "shatter" -> { val e = out3((t - .8f) / .5f); if (e <= 0f) put(fill) else for (j in 0 until 4) { val a = rnd(i, j + 1) - .5f; val b = rnd(i, j + 9) - .5f; tmp.rewind(); val x0 = 0f - em * .1f; val x1 = lw + em * .1f; val s1 = lw * (.35f + .3f * rnd(i, 21)); val s2 = lw * (.35f + .3f * rnd(i, 22)); val y0 = -em * 1.6f; val ym = -em * (.35f + .2f * rnd(i, 23)); val y1 = em * .6f
                        when (j) { 0 -> tmp.poly(x0, y0, s1, y0, s2, ym, x0, ym - em * .12f); 1 -> tmp.poly(s1, y0, x1, y0, x1, ym + em * .14f, s2, ym); 2 -> tmp.poly(x0, ym - em * .12f, s2, ym, s1, y1, x0, y1); else -> tmp.poly(s2, ym, x1, ym + em * .14f, x1, y1, s1, y1) }
                        nc.save(); nc.translate(cx + dx - lw / 2 + a * em * .24f * e, dy + b * em * .20f * e + em * .06f * e * (if (j > 1) 1 else 0)); nc.rotate(a * 18 * e, lw / 2, -em * .4f); nc.clipPath(tmp); nc.drawPath(q.paths[i], fill); nc.restore() } }
                    else -> put(fill)
                }
                // Dust, embers and petals that leave the outline of the letter.
                val dots = k.steps.last().dots.getOrNull(i); if (dots != null && !still && (act == "burn" || act == "drift" || act == "shatter" || act == "fade" || act == "spread")) { fill.shader = null; fill.color = hi; var j = 0
                    while (j < dots.size) { val a = rnd(i * 31 + j); val b = rnd(i * 17 + j, 3); val life = when (act) { "burn" -> ((t * (.35f + .4f * a) + b) % 1f); "drift" -> { val q2 = t; ((q2 - 2.2f - .16f * i - .4f * a) / 3.4f) }; "shatter" -> (t - .8f) / (1.1f + a); "fade" -> (t - 1.2f - 1.5f * a - .1f * i) / 2f; else -> (t - .1f) / (1.4f + a) }
                        if (life in 0f..1f) { val px = cx - lw / 2 + dots[j]; val py = dots[j + 1]; val (mx, my) = when (act) { "burn" -> Pair(.18f * sin(t * 3 + a * 9) * life, -1.35f * life * (.5f + b)); "drift" -> Pair((1.2f + 2.4f * a) * life * life + .2f * sin(life * 7 + b * 6), -(.4f + 1.3f * b) * life); "shatter" -> Pair((a - .5f) * 3.2f * out3(life), (b - .7f) * 1.6f * out3(life) + 2.2f * life * life); "fade" -> Pair((a - .5f) * .3f * life, 1.1f * life * life); else -> Pair((px / mid) * 2.4f * out3(life), (b - .5f) * 1.6f * out3(life)) }
                            fill.alpha = (230 * sin(PI.toFloat() * life.coerceIn(0f, 1f)).coerceAtLeast(0f)).toInt(); nc.drawCircle(px + mx * em, py + my * em, em * (.012f + .022f * a) * (1.2f - life * .7f), fill) }
                        j += if (act == "burn") 6 else 2 } } }
            nc.restore()
            // The line that things hide behind, and the thread that holds letters together.
            if (act == "hide") drawLine(g.high.copy(alpha = .7f), Offset(size.width * .04f, base + floor + em * .02f), Offset(size.width * .96f, base + floor + em * .02f), 2.dp.toPx())
            if (act == "weave") { val e = smooth((t - 1f) / 1.8f); if (e > 0) { val p = androidx.compose.ui.graphics.Path(); val a = size.width * .03f; val len = size.width * .94f * e; var x = 0f; while (x <= len) { val y = base - em * .36f + em * .52f * sin(x / size.width * k.n * PI.toFloat() + .3f * sin(t * .8f)); if (x == 0f) p.moveTo(a, y) else p.lineTo(a + x, y); x += 5f }; drawPath(p, g.high.copy(alpha = .8f), style = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round)) } }
        } } }
private fun Path.poly(vararg p: Float) { moveTo(p[0], p[1]); for (i in 2 until p.size step 2) lineTo(p[i], p[i + 1]); close() }
