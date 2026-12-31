package tenfold.app.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import tenfold.app.*
import tenfold.core.*
import java.time.*
import java.time.format.TextStyle
import java.util.*

/** What has grown: how many words there are, how firmly each one sits, and the days that were full. */
@Composable fun Grown() { val a = LocalApp.current; val nav = LocalNav.current; val marks by a.diary.marks.collectAsState(); val days by a.diary.days.collectAsState(); val taste by a.diary.taste.collectAsState(); val clock = rememberClock(calm = 12f); val now = remember(marks) { System.currentTimeMillis() }; val own by a.diary.own.collectAsState(); val s = rememberScrollState()
    val learnt = marks.values.filter { it.asked }; val base by produceState(0, taste.level) { value = withContext(Dispatchers.Default) { a.words.reach(taste.level) } }; val shown by animateIntAsState(base + learnt.count { it.known != Known.KNOWN || it.right > 0 }, tween(1400, easing = EaseOutCubic), label = "count")
    Column(Modifier.fillMaxSize().sky("grow", gradeOf("grow"), clock, .8f).veil(s).verticalScroll(s).statusBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) { Graded(gradeOf("grow")) { Column(Modifier.column().padding(horizontal = 24.dp)) { val g = ink
        Spacer(Modifier.height(24.dp)); Quiet("You know about", size = 17.sp); Say("%,d".format(shown), size = 68.sp, font = Loud, tight = true, lines = 1); Quiet("of the ${"%,d".format(a.words.size)} words in here. ${if (learnt.isEmpty()) "None came from Tenfold yet." else "${learnt.size} came from Tenfold."}", size = 17.sp)
        Spacer(Modifier.height(34.dp)); Part("How firmly they sit")
        val held = learnt.sortedByDescending { Memory.chance(it, now) }
        if (held.isEmpty()) Quiet("After the first sitting every word stands here like a blade of grass: tall while it is fresh, bowing before it is forgotten.", size = 16.sp)
        else { // A meadow: each word is a blade. Its height is how firmly it sits, its bend how near it is to being forgotten.
            Canvas(Modifier.fillMaxWidth().height(170.dp).semantics { contentDescription = "${held.count { Memory.chance(it, now) > .9 }} of ${held.size} words sit firmly" }) { val l = held.takeLast(160).sortedBy { it.word.hashCode() }; val n = l.size; val w = size.width; drawLine(g.ink.copy(alpha = .3f), Offset(0f, size.height), Offset(w, size.height), 2.dp.toPx())
                l.forEachIndexed { i, m -> val c = Memory.chance(m, now).toFloat(); val firm = (kotlin.math.ln(1 + m.stability.toFloat()) / kotlin.math.ln(120f)).coerceIn(.12f, 1f); val x = w * (i + .5f) / n; val h = size.height * (.22f + .74f * firm); val droop = ((1 - c) * 2.2f).coerceIn(0f, 1f); val sway = kotlin.math.sin(clock.t * 1.4f + i * .7f) * 5.dp.toPx() * firm; val tip = Offset(x + (if (i % 2 == 0) 1 else -1) * h * .5f * droop + sway, size.height - h * (1 - .45f * droop)); val p = Path().apply { val b = (w / n * .32f).coerceIn(1.5f, (if (n < 20) 17 else 8).dp.toPx()); moveTo(x - b, size.height); quadraticTo(x - b * .4f, size.height - h * .7f, tip.x, tip.y); quadraticTo(x + b * .8f, size.height - h * .6f, x + b, size.height); close() }; drawPath(p, androidx.compose.ui.graphics.lerp(Color(0xFFE0A050), g.high, c)) } }
            Spacer(Modifier.height(18.dp)); for (m in held.takeLast(8).reversed()) { val c = Memory.chance(m, now).toFloat(); Row(Modifier.fillMaxWidth().tap { nav.go(Page.Word(m.word)) }.padding(vertical = 8.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) { Say(m.word, Modifier.weight(1f), 19.sp, weight = 550, lines = 1); Box(Modifier.width(110.dp).height(6.dp).background(g.line, CircleShape)) { Box(Modifier.fillMaxHeight().fillMaxWidth(c.coerceIn(.02f, 1f)).background(g.high, CircleShape)) }; Say("${(c * 100).toInt()}%", Modifier.widthIn(min = 44.dp), 15.sp, g.soft) } }
            Quiet("The chance that you would recall it right now, weakest first.", Modifier.padding(top = 6.dp)); val due = a.diary.due(); if (due.isNotEmpty()) { Spacer(Modifier.height(14.dp)); Soft(if (due.size == 1) "Refresh ${due[0].word}" else "Refresh the ${due.size} that fade", Modifier.fillMaxWidth()) { nav.go(Page.Show(due.take(12).map { it.word })) } } }
        Spacer(Modifier.height(38.dp)); Part("Your days"); Month(days)
        if (own.isNotEmpty()) { Spacer(Modifier.height(34.dp)); Part("Your own sentences"); for (o in own.takeLast(6).reversed()) Say("“${o.text}”", Modifier.fillMaxWidth().tap { nav.go(Page.Word(o.word)) }.padding(vertical = 8.dp), 18.sp) }
        Spacer(Modifier.height(30.dp)) } } } }

/** Five weeks of small irises; a full day stands wide open. */
@Composable private fun Month(days: Map<String, Day>) { val today = dayOf(); val first = today.minusDays((today.dayOfWeek.value - 1).toLong() + 28); val full = days.values.count { it.full }; Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { Row { for (d in DayOfWeek.entries) Say(d.getDisplayName(TextStyle.NARROW, Locale.ENGLISH), Modifier.weight(1f), 13.sp, ink.soft, align = androidx.compose.ui.text.style.TextAlign.Center) }
    for (w in 0L..4L) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { for (d in 0L..6L) { val x = first.plusDays(w * 7 + d); val n = days["$x"]?.done?.size ?: 0; val g = ink; Canvas(Modifier.weight(1f).aspectRatio(1f).padding(3.dp).semantics { contentDescription = "$x: $n words" }) { if (x > today) drawCircle(g.ink.copy(alpha = .06f)) else if (n == 0) drawCircle(g.ink.copy(alpha = if (x == today) .5f else .16f), size.minDimension / 2 - 1.dp.toPx(), style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx())) else { drawCircle(g.high, size.minDimension / 2); iris(List(10) { Blade(if (it < n) .75f else .1f, g) }, .85f * n / 10f, 0f) } } } }
    Quiet(if (full == 0) "A day with ten words opens fully." else "$full ${if (full == 1) "day" else "days"} with all ten.") } }
