package tenfold.app.ui

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.unit.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.*
import kotlin.math.*

/** Notices a phone that cannot keep up with the moving air, and gives it a simpler one. */
object Strength { var weak by mutableStateOf(false); private set; /** For pictures of the full air on slow machines. */ internal var full = false; set(v) { field = v; if (v) weak = false }; private var slow = 0
    fun frame(ms: Float) { if (weak || full) return; slow = if (ms > 48) slow + 1 else maxOf(0, slow - 3); if (slow >= 24) weak = true } }
/** False for a page that lies under another one: it rests. */ val LocalFront = staticCompositionLocalOf { true }
/** Seconds that run while there is something to see. After [calm] seconds without a touch the scene comes to rest and costs nothing. */
@Stable class Clock { var t by mutableFloatStateOf(0f); internal var wakes by mutableIntStateOf(0); fun wake() { wakes++ }; internal var from = 0f; /** Seconds since the last [again]. */ val since get() = t - from; fun again() { from = t; wakes++ } }
@Composable fun rememberClock(key: Any? = Unit, calm: Float = 16f, active: Boolean = true): Clock { val c = remember(key) { Clock() }; val still = LocalStill.current; val front = LocalFront.current; val life by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    LaunchedEffect(c, c.wakes, still, active, front, life.isAtLeast(Lifecycle.State.RESUMED)) { if (!active || !front || !life.isAtLeast(Lifecycle.State.RESUMED)) return@LaunchedEffect; if (still) { c.t = c.from + 60f; return@LaunchedEffect }
        var last = withFrameNanos { it }; var spent = 0f
        while (spent < calm) { val now = withFrameNanos { it }; val real = (now - last) / 1e9f; val d = real.coerceAtMost(.05f); last = now; /* A hole of a second is something else than a slow picture. */ if (real < 1) Strength.frame(real * 1000); spent += real.coerceAtMost(1f); c.t += d * (if (spent > calm - 3) ((calm - spent) / 3).coerceIn(0f, 1f) else 1f) } }
    return c }

/** What the air of a scene does. [vx],[vy]: where it drifts; [sx],[sy]: how it is stretched; then turbulence, how sharp the light is, sparks, rays. */
class Air(val vx: Float, val vy: Float, val sx: Float, val sy: Float, val warp: Float, val sharp: Float, val spark: Float, val rays: Float)
private val airs = mapOf(
    "fall" to Air(0f, -.55f, 5f, .7f, .3f, 2.2f, .5f, 0f), "rise" to Air(0f, .22f, 1.4f, 1f, .8f, 2f, .4f, .7f), "burn" to Air(.03f, .5f, 2.6f, 1.3f, 1.8f, 1.6f, 1f, 0f), "freeze" to Air(0f, 0.01f, 3f, 3f, 2.6f, 4f, .5f, 0f), "flow" to Air(.12f, .02f, .8f, 4f, 1.4f, 2.4f, 0f, 0f),
    "drift" to Air(-.09f, .05f, 1.2f, 1.8f, 1.8f, 1.7f, .3f, 0f), "shatter" to Air(.02f, 0f, 2f, 2f, .2f, 5f, .5f, .3f), "grow" to Air(0f, .06f, 2f, 1.2f, 1.3f, 2f, .5f, .2f), "glow" to Air(.02f, .02f, 1f, 1f, .8f, 1.5f, .5f, 1f), "dark" to Air(.03f, .01f, 1f, 1.4f, 1.9f, 3f, 0f, 0f), "fade" to Air(.02f, -.03f, 1.4f, 1f, .8f, 2f, .3f, 0f),
    "tremble" to Air(.3f, .2f, 2f, 2f, .7f, 3f, 0f, 0f), "rush" to Air(-1.2f, .02f, .5f, 7f, .3f, 2.4f, .4f, 0f), "spin" to Air(.16f, .16f, 1.3f, 1.3f, 3f, 2.2f, .2f, 0f), "press" to Air(0f, -.03f, .7f, 5f, .3f, 2.6f, 0f, 0f), "spread" to Air(.05f, .05f, .8f, .8f, 1f, 2f, .8f, .3f), "hide" to Air(.03f, .01f, .9f, 2.4f, 1.6f, 3.4f, 0f, 0f),
    "split" to Air(.04f, 0f, 1f, 1f, .5f, 2.4f, 0f, .4f), "weave" to Air(.05f, .05f, 5f, 5f, .8f, 2.6f, 0f, 0f), "pulse" to Air(.02f, .02f, 1f, 1f, 1f, 1.6f, .3f, .4f), "still" to Air(.012f, .004f, .7f, 1.8f, .6f, 2f, .2f, 0f), "" to Air(.03f, .03f, .9f, 1.3f, 1.2f, 2f, .4f, .5f))

private const val CODE = """
uniform float2 r; uniform float t; uniform float4 a; uniform float4 b; uniform float lift;
layout(color) uniform half4 c0; layout(color) uniform half4 c1; layout(color) uniform half4 c2;
// Whole numbers only, and small ones: every phone's graphics chip comes to the same result, so the squares of the noise meet without a seam. Four corners in one step.
float wrap(float x) { return x - floor((x + .5) / 289.) * 289.; }
float4 stir(float4 x) { float4 y = (34. * x + 1.) * x; return y - floor((y + .5) / 289.) * 289.; }
float hash(float2 p) { return (stir(float4(stir(float4(wrap(p.x))).x + wrap(p.y))).x + .5) / 289.; }
float noise(float2 p) { float2 i = floor(p); float2 f = p - i; f = f * f * (3. - 2. * f); i -= floor((i + .5) / 289.) * 289.; float4 h = stir(stir(float4(i.x, i.x + 1., i.x, i.x + 1.)) + float4(i.y, i.y, i.y + 1., i.y + 1.)); float2 m = mix(h.xy, h.zw, f.y); return (mix(m.x, m.y, f.x) + .5) / 289.; }
float fbm(float2 p) { float v = noise(p) * .55; p = p * 2.03 + 7.1; v += noise(p) * .28; p = p * 2.01 + 3.7; return v + noise(p) * .17; }
half4 main(float2 xy) {
  float2 u = (xy - .5 * r) / r.x; float2 q = u * a.zw * 2.2 + a.xy * t + 20.;
  float w = fbm(q * 1.3 + 4. + t * .03); float n = fbm(q + b.x * (w - .5));
  float d = length((u - float2(0, -.32 * r.y / r.x * .55)) * float2(1., 1.25));
  float pool = smoothstep(1.05, .0, d);
  float3 c = mix(float3(c0.rgb), float3(c1.rgb), smoothstep(.22, .95, n * .75 + pool * .55 * lift));
  c += float3(c2.rgb) * pow(clamp(n * 1.35 - .25, 0., 1.), b.y * 2.) * pool * .55;
  if (b.w > 0.) { float2 s = u - float2(0, -r.y / r.x * .62); float g = atan(s.x, s.y); float ray = noise(float2(g * 9. + t * .05, t * .12)) * noise(float2(g * 23. - t * .08, 3.)); c += float3(c2.rgb) * ray * b.w * smoothstep(1.7, .1, length(s)) * .55; }
  if (b.z > 0.) { for (int k = 0; k < 2; k++) { float f = float(k); float2 g = u * (9. + 7. * f) + a.xy * t * (3. + 2. * f) + f * 9.; float2 i = floor(g); float2 o = float2(hash(i), hash(i + 7.)) * .7 + .15; float s = hash(i + 3.); float l = length(fract(g) - o); c += float3(c2.rgb) * smoothstep(.09, .0, l) * step(.72, s) * (.5 + .5 * sin(t * 3. * s + s * 40.)) * b.z; } }
  c *= 1. - .5 * smoothstep(.45, 1.35, length(u * float2(1., r.x / r.y * 1.5)) * 1.25);
  c *= 1. - .22 * smoothstep(.28, .55, xy.y / r.y);
  c += (hash(floor(xy) + floor(fract(t) * 61.) * 7.) - .5) * .035;
  return half4(half3(clamp(c, 0., 1.)), 1.);
}"""
@RequiresApi(33) private class Lens { val s = RuntimeShader(CODE); val brush = ShaderBrush(s) }

/** The moving air behind a scene. */
@Composable fun Modifier.sky(act: String, g: Grade, clock: Clock, lift: Float = 1f): Modifier { val a = airs[act] ?: airs.getValue("")
    if (Build.VERSION.SDK_INT >= 33 && !Strength.weak) { val lens = remember { runCatching { Lens() }.getOrNull() }
        // Air is soft: half the size and thirty pictures a second look the same and cost an eighth.
        val layer = rememberGraphicsLayer(); val seen = remember { arrayOfNulls<Any>(1) }
        if (lens != null) return drawBehind { val w = (size.width / 2).toInt().coerceAtLeast(1); val h = (size.height / 2).toInt().coerceAtLeast(1); val key = listOf((clock.t * 30).toInt(), w, h, act, g, lift)
            if (seen[0] != key || layer.size.width != w) { seen[0] = key; val s = lens.s; s.setFloatUniform("r", w.toFloat(), h.toFloat()); s.setFloatUniform("t", clock.t); s.setFloatUniform("a", a.vx, a.vy, a.sx, a.sy); s.setFloatUniform("b", a.warp, a.sharp, a.spark, a.rays); s.setFloatUniform("lift", lift)
                s.setColorUniform("c0", g.deep.toArgb()); s.setColorUniform("c1", g.body.toArgb()); s.setColorUniform("c2", g.high.toArgb()); layer.compositingStrategy = androidx.compose.ui.graphics.layer.CompositingStrategy.Offscreen; layer.pivotOffset = Offset.Zero; layer.scaleX = size.width / w; layer.scaleY = size.height / h; layer.record(IntSize(w, h)) { drawRect(lens.brush) } }
            drawLayer(layer) } }
    // Before Android 13: three slow lamps.
    return drawBehind { drawRect(g.deep); val t = clock.t; val w = size.width; val h = size.height
        fun lamp(c: Color, x: Float, y: Float, r: Float, al: Float) = drawRect(Brush.radialGradient(listOf(c.copy(alpha = al), c.copy(alpha = 0f)), Offset(x * w, y * h), r * w))
        lamp(g.body, .5f + .18f * sin(t * .3f + a.sx), .24f + .05f * cos(t * .23f), 1.15f, .95f * lift.coerceAtMost(1f)); lamp(g.high, .3f + .3f * sin(t * .21f), .12f, .8f, .16f + .12f * a.rays); lamp(g.body, .8f, .8f + .06f * sin(t * .17f), .9f, .35f)
        if (a.spark > 0) for (i in 0 until 26) { val x = ((i * .381966f + a.vx * t * .3f) % 1f + 1f) % 1f; val y = ((i * .7548f - a.vy * t * .4f) % 1f + 1f) % 1f; drawCircle(g.high.copy(alpha = a.spark * (.25f + .25f * sin(t * 2 + i))), (1.2f + i % 3) * density, Offset(x * w, y * h)) } } }
