package tenfold.app.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.interaction.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.hapticfeedback.*
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import tenfold.app.R

/** The light of one scene, as a film is graded: the dark, the body of colour, the highlight, and the letters. */
@Immutable class Grade(val deep: Color, val body: Color, val high: Color, val ink: Color) { val soft = ink.copy(alpha = .86f); /** The highlight as small letters: lighter, so that it reads on every part of the scene. */ val label = lerp(high, ink, .42f); val line = ink.copy(alpha = .16f) }
private fun g(a: Long, b: Long, c: Long, d: Long) = Grade(Color(a or 0xFF000000), Color(b or 0xFF000000), Color(c or 0xFF000000), Color(d or 0xFF000000))
val grades: Map<String, Grade> = mapOf(
    "fall" to g(0x0A1330, 0x23468F, 0xFF6A3D, 0xFFF1E4), "rise" to g(0x07253F, 0x2A7FB0, 0xFFD25E, 0xFFF9EA), "burn" to g(0x2A0604, 0xA6240E, 0xFF9A2E, 0xFFEBD5), "freeze" to g(0x05202B, 0x2A7086, 0xB9F1FF, 0xF1FCFF),
    "flow" to g(0x03262A, 0x0D716D, 0x6BE5C6, 0xEAFFF9), "drift" to g(0x2A1A22, 0x86536A, 0xF6C7B4, 0xFFF4EE), "shatter" to g(0x0F161C, 0x3F5B69, 0xFF6B47, 0xF4F8F9), "grow" to g(0x06200F, 0x28702F, 0xC9EA55, 0xF7FFE6),
    "glow" to g(0x331700, 0xB96A0C, 0xFFE07A, 0xFFFBEC), "dark" to g(0x070508, 0x33202E, 0xD24A62, 0xF0E4E5), "fade" to g(0x1E1B15, 0x6B5E45, 0xE0CD9F, 0xFBF5E5), "tremble" to g(0x121530, 0x43528F, 0xF8E472, 0xF6F6FF),
    "rush" to g(0x2B0315, 0xB01243, 0xFFBE2E, 0xFFF1E7), "spin" to g(0x0C1D38, 0x93306A, 0x5AE3D2, 0xF6FBFF), "press" to g(0x15110E, 0x59402F, 0xF08A4B, 0xF8EEE6), "spread" to g(0x0A2318, 0x1D6354, 0xF7AB63, 0xFCF7EC),
    "hide" to g(0x090F0D, 0x23433B, 0xA6E07A, 0xECF4EE), "split" to g(0x1B1214, 0x842B36, 0x55CDD4, 0xFDF4EF), "weave" to g(0x270E13, 0x8E3342, 0xF4C657, 0xFFF5E5), "pulse" to g(0x2B0411, 0xA1123A, 0xFF9DAE, 0xFFF1F3), "still" to g(0x0E1F1D, 0x3A635E, 0xEAD9B0, 0xF8F6EC),
)
/** The house: the dark of a theatre, brass and a warm lamp. */
val house = g(0x17060D, 0x5E1426, 0xFF6B3A, 0xFFEEDD)
fun gradeOf(act: String?) = grades[act] ?: house
val LocalGrade = staticCompositionLocalOf { house }
/** Less movement, by the person's wish or the phone's. */ val LocalStill = staticCompositionLocalOf { false }
val ink: Grade @Composable @ReadOnlyComposable get() = LocalGrade.current
@Composable fun Graded(g: Grade, content: @Composable () -> Unit) = CompositionLocalProvider(LocalGrade provides g, content = content)

@OptIn(ExperimentalTextApi::class) private fun wide(w: Int, width: Float) = Font(R.font.anybody, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w), FontVariation.width(width)))
@OptIn(ExperimentalTextApi::class) private fun anek(id: Int, w: Int) = Font(id, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
val Loud = FontFamily(wide(800, 118f)); val Tall = FontFamily(wide(760, 62f)); val Thin = FontFamily(wide(300, 100f))
val Read = FontFamily(anek(R.font.anek_latin, 400), anek(R.font.anek_latin, 550), anek(R.font.anek_latin, 700)); val Tamil = FontFamily(anek(R.font.anek_tamil, 400), anek(R.font.anek_tamil, 550), anek(R.font.anek_tamil, 700)); val Phon = FontFamily(Font(R.font.andika))
private fun tamil(s: String) = s.any { it in '\u0B80'..'\u0BFF' }

@Composable fun Say(text: String, m: Modifier = Modifier, size: TextUnit = 17.sp, color: Color = ink.ink, weight: Int = 400, font: FontFamily? = null, align: TextAlign = TextAlign.Start, lines: Int = Int.MAX_VALUE, tight: Boolean = false) {
    val t = tamil(text); BasicText(text, m, TextStyle(color, size, FontWeight(weight), fontFamily = font ?: if (t) Tamil else Read, textAlign = align, lineHeight = size * if (tight) 1.05f else if (t) 1.5f else 1.38f, hyphens = Hyphens.None, lineBreak = if (tight) LineBreak.Simple else LineBreak.Paragraph), overflow = TextOverflow.Ellipsis, maxLines = lines)
}
@Composable fun Say(text: AnnotatedString, m: Modifier = Modifier, size: TextUnit = 17.sp, color: Color = ink.ink) = BasicText(text, m, TextStyle(color, size, fontFamily = Read, lineHeight = size * 1.42f))
@Composable fun Quiet(text: String, m: Modifier = Modifier, size: TextUnit = 14.sp, align: TextAlign = TextAlign.Start) = Say(text, m, size, ink.soft, align = align)
@Composable fun Title(text: String, m: Modifier = Modifier, size: TextUnit = 30.sp, align: TextAlign = TextAlign.Start) = Say(text, m.semantics { heading() }, size, font = Loud, tight = true, align = align)
/** The small line that names a part of a page. */
@Composable fun Part(text: String, m: Modifier = Modifier) = Say(text, m.padding(bottom = 6.dp).semantics { heading() }, 15.sp, ink.label, 700)

/** Gives way under the finger, and springs back. */
@Composable fun Modifier.tap(label: String? = null, role: Role = Role.Button, enabled: Boolean = true, shape: Shape = RectangleShape, on: () -> Unit): Modifier {
    val i = remember { MutableInteractionSource() }; val down by i.collectIsPressedAsState(); val s by animateFloatAsState(if (down) .955f else 1f, spring(.5f, 700f), label = "tap"); val h = LocalHapticFeedback.current; val focus = i.collectIsFocusedAsState(); val ring = ink.high
    return graphicsLayer { scaleX = s; scaleY = s }/* Drawn, not added: a button that is rebuilt under the finger loses the touch. */.drawWithCache { val o = shape.createOutline(size, layoutDirection, this); onDrawWithContent { drawContent(); if (focus.value) drawOutline(o, ring, style = androidx.compose.ui.graphics.drawscope.Stroke(4.dp.toPx())) } }.clip(shape).clickable(i, null, enabled, label, role) { h.performHapticFeedback(HapticFeedbackType.TextHandleMove); on() }
}
private val pill = RoundedCornerShape(50)
/** [fill]: 0 to 1 while the button is about to press itself, else below 0. [ta]: the same in Tamil, small. */
/** Little room: a small phone, or large letters on a big one. */
@Composable fun lowScreen() = androidx.compose.ui.platform.LocalConfiguration.current.let { it.screenHeightDp / it.fontScale.coerceAtLeast(1f) < 720 }
@Composable fun Main(text: String, m: Modifier = Modifier, enabled: Boolean = true, ta: String = "", fill: () -> Float = { -1f }, on: () -> Unit) { val g = ink; Box(m.heightIn(min = 58.dp).tap(enabled = enabled, shape = pill, on = on).background(if (enabled) g.high else g.line).drawBehind { val x = fill(); if (x >= 0) { drawRect(g.deep.copy(alpha = .34f)); drawRect(g.high, size = Size(size.width * x, size.height)) } }.padding(horizontal = 22.dp, vertical = if (ta.isEmpty()) 14.dp else 8.dp), Alignment.Center) { Column(horizontalAlignment = Alignment.CenterHorizontally) { Say(text, size = 18.sp, color = if (enabled) g.deep else g.soft, weight = 700, align = TextAlign.Center); if (ta.isNotEmpty()) Say(ta, Modifier.clearAndSetSemantics {}, 13.sp, g.deep, 700, align = TextAlign.Center, lines = 1) } } }
@Composable fun Soft(text: String, m: Modifier = Modifier, enabled: Boolean = true, ta: String = "", on: () -> Unit) = Box(m.heightIn(min = 52.dp).tap(enabled = enabled, shape = pill, on = on).background(ink.ink.copy(alpha = .13f)).padding(horizontal = if (ta.isEmpty()) 18.dp else 10.dp, vertical = if (ta.isEmpty()) 12.dp else 7.dp), Alignment.Center) { Column(horizontalAlignment = Alignment.CenterHorizontally) { Say(text, size = 16.sp, weight = 550, align = TextAlign.Center); if (ta.isNotEmpty()) Say(ta, Modifier.clearAndSetSemantics {}, 13.sp, ink.soft, 550, align = TextAlign.Center, lines = 1) } }
@Composable fun Round(sign: Sign, label: String, m: Modifier = Modifier, size: Dp = 52.dp, strong: Boolean = false, on: () -> Unit) = Box(m.size(size).tap(label, shape = CircleShape, on = on).background(if (strong) ink.high else ink.ink.copy(alpha = .13f)).semantics { contentDescription = label }, Alignment.Center) { Mark(sign, if (strong) ink.deep else ink.ink, size * .46f) }
@Composable fun Switch(text: String, more: String?, on: Boolean, set: (Boolean) -> Unit) { val x by animateFloatAsState(if (on) 1f else 0f, spring(.6f, 500f), label = "switch"); val i = ink
    Row(Modifier.fillMaxWidth().toggleable(value = on, role = Role.Switch, onValueChange = set).padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(Modifier.weight(1f)) { Say(text, weight = 550); if (more != null) Quiet(more) }
        Canvas(Modifier.size(54.dp, 32.dp)) { drawRoundRect(lerp(i.ink.copy(alpha = .2f), i.high, x), cornerRadius = CornerRadius(size.height / 2)); drawCircle(if (x > .5f) i.deep else i.ink, size.height * (.3f + .06f * x), Offset(size.height / 2 + (size.width - size.height) * x, size.height / 2)) } } }
@Composable fun Chip(text: String, on: Boolean, m: Modifier = Modifier, tap: () -> Unit) = Box(m.heightIn(min = 44.dp).tap(role = Role.Tab, shape = pill, on = tap).background(if (on) ink.ink else ink.ink.copy(alpha = .1f)).semantics { selected = on }.padding(horizontal = 16.dp, vertical = 9.dp), Alignment.Center) { Say(text, size = 15.sp, color = if (on) ink.deep else ink.ink, weight = 550) }

/** The signs of the app, drawn with one pen. */
enum class Sign { PLAY, SPEAKER, EAR, MIC, BACK, CLOSE, SEARCH, LETTER, BOOK, BARS, GEAR, PLUS, MINUS, CHECK, PEN, ARROW, STOP, SHARE, LEAF, DOWN, PAUSE, LIST, NEXT, PREV }
@Composable fun Mark(s: Sign, c: Color, size: Dp = 24.dp, m: Modifier = Modifier) = Canvas(m.size(size)) { sign(s, c) }
fun DrawScope.sign(s: Sign, c: Color) { val u = size.minDimension / 24; val pen = Stroke(2.1f * u, cap = StrokeCap.Round, join = StrokeJoin.Round); fun l(vararg p: Float, close: Boolean = false, fill: Boolean = false) { val q = Path(); for (i in p.indices step 2) if (i == 0) q.moveTo(p[0] * u, p[1] * u) else q.lineTo(p[i] * u, p[i + 1] * u); if (close) q.close(); if (fill) drawPath(q, c); drawPath(q, c, style = pen) }
    fun arc(x: Float, y: Float, r: Float, a: Float, b: Float) = drawArc(c, a, b, false, Offset((x - r) * u, (y - r) * u), Size(2 * r * u, 2 * r * u), style = pen)
    when (s) {
        Sign.PLAY -> l(8f, 5f, 19f, 12f, 8f, 19f, close = true, fill = true); Sign.STOP -> l(7f, 7f, 17f, 7f, 17f, 17f, 7f, 17f, close = true, fill = true)
        Sign.SPEAKER -> { l(4f, 9.5f, 7.5f, 9.5f, 12f, 5.5f, 12f, 18.5f, 7.5f, 14.5f, 4f, 14.5f, close = true, fill = true); arc(12f, 12f, 4f, -50f, 100f); arc(12f, 12f, 8f, -50f, 100f) }
        Sign.EAR -> { arc(12f, 9.5f, 5.5f, 180f, 200f); l(17f, 12f, 14.5f, 15f, 13.5f, 18.5f, 10.5f, 20f, 8.5f, 18.5f); arc(12f, 10f, 2.2f, 180f, 220f) }
        Sign.MIC -> { drawRoundRect(c, Offset(9f * u, 3f * u), Size(6f * u, 11f * u), CornerRadius(3f * u), style = pen); arc(12f, 11f, 6.5f, 0f, 180f); l(12f, 17.5f, 12f, 21f) }
        Sign.BACK -> l(14.5f, 5f, 7.5f, 12f, 14.5f, 19f); Sign.CLOSE -> { l(6f, 6f, 18f, 18f); l(18f, 6f, 6f, 18f) }; Sign.PLUS -> { l(12f, 5f, 12f, 19f); l(5f, 12f, 19f, 12f) }; Sign.MINUS -> l(5f, 12f, 19f, 12f); Sign.CHECK -> l(5f, 12.5f, 10f, 17.5f, 19f, 7f)
        Sign.SEARCH -> { drawCircle(c, 6f * u, Offset(10.5f * u, 10.5f * u), style = pen); l(15f, 15f, 20f, 20f) }; Sign.ARROW -> { l(4f, 12f, 20f, 12f); l(13.5f, 5.5f, 20f, 12f, 13.5f, 18.5f) }; Sign.DOWN -> { l(12f, 4f, 12f, 17f); l(6.5f, 11.5f, 12f, 17f, 17.5f, 11.5f); l(5f, 21f, 19f, 21f) }
        Sign.LETTER -> { val fat = Stroke(3.1f * u, cap = StrokeCap.Round, join = StrokeJoin.Round); drawCircle(c, 5.6f * u, Offset(10.6f * u, 13.2f * u), style = fat); drawLine(c, Offset(17.4f * u, 7.4f * u), Offset(17.4f * u, 19f * u), 3.1f * u, StrokeCap.Round) }
        Sign.PAUSE -> { drawLine(c, Offset(8.5f * u, 6f * u), Offset(8.5f * u, 18f * u), 3.4f * u, StrokeCap.Round); drawLine(c, Offset(15.5f * u, 6f * u), Offset(15.5f * u, 18f * u), 3.4f * u, StrokeCap.Round) }
        Sign.LIST -> { for (y in listOf(6f, 12f, 18f)) { drawCircle(c, 1.5f * u, Offset(5f * u, y * u)); l(9.5f, y, 20f, y) } }
        Sign.NEXT -> { l(5f, 5.5f, 15f, 12f, 5f, 18.5f, close = true, fill = true); l(19f, 5.5f, 19f, 18.5f) }; Sign.PREV -> { l(19f, 5.5f, 9f, 12f, 19f, 18.5f, close = true, fill = true); l(5f, 5.5f, 5f, 18.5f) }
        Sign.BOOK -> { l(12f, 6.5f, 9f, 4.8f, 4f, 4.8f, 4f, 18f, 9f, 18f, 12f, 19.8f, 15f, 18f, 20f, 18f, 20f, 4.8f, 15f, 4.8f, 12f, 6.5f); l(12f, 6.5f, 12f, 19.5f) }
        Sign.BARS -> { l(5f, 19f, 5f, 14f); l(9.7f, 19f, 9.7f, 6f); l(14.4f, 19f, 14.4f, 10f); l(19f, 19f, 19f, 4f) }
        Sign.GEAR -> { l(4f, 7f, 20f, 7f); l(4f, 17f, 20f, 17f); drawCircle(c, 2.8f * u, Offset(9f * u, 7f * u)); drawCircle(c, 2.8f * u, Offset(15.5f * u, 17f * u)) }
        Sign.PEN -> { l(5f, 19f, 6f, 15f, 16f, 5f, 19f, 8f, 9f, 18f, 5f, 19f) }; Sign.SHARE -> { l(12f, 15f, 12f, 4f); l(8f, 8f, 12f, 4f, 16f, 8f); l(5f, 12f, 5f, 20f, 19f, 20f, 19f, 12f) }
        Sign.LEAF -> { val q = Path().apply { moveTo(5f * u, 19f * u); cubicTo(4f * u, 9f * u, 10f * u, 4f * u, 20f * u, 4f * u); cubicTo(20f * u, 14f * u, 15f * u, 20f * u, 5f * u, 19f * u) }; drawPath(q, c, style = pen); l(5f, 19f, 13f, 11f) }
    } }

/** How wide things are on tablets and unfolded phones. */
fun Modifier.column() = this.widthIn(max = 620.dp).fillMaxWidth()
