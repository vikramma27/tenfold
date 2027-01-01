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
    val learnt = marks.values.filter { it.tried }; val base by produceState(0, taste.level) { value = withContext(Dispatchers.Default) { a.words.reach(taste.level) } }; val shown by animateIntAsState(base + learnt.count { it.known != Known.KNOWN || it.right > 0 }, tween(1400, easing = EaseOutCubic), label = "count")
    Column(Modifier.fillMaxSize().sky("grow", gradeOf("grow"), clock, .8f).veil(s).verticalScroll(s).statusBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) { Graded(gradeOf("grow")) { Column(Modifier.column().padding(horizontal = 24.dp)) { val g = ink
        Spacer(Modifier.height(24.dp)); Quiet("You know about", size = 17.sp); Say("%,d".format(shown), size = 68.sp, font = Loud, tight = true, lines = 1); Quiet("of the ${"%,d".format(a.words.size)} words in here, with a part of the half known ones. ${if (learnt.isEmpty()) "None came from Tenfold yet." else "${learnt.size} came from Tenfold."}", size = 17.sp)
        Spacer(Modifier.height(34.dp)); val due = a.diary.due(); val soon = learnt.filter { m -> due.none { it.word == m.word } && Memory.chance(m, now) < .93 }; val firm = learnt.filter { m -> due.none { it.word == m.word } && soon.none { it.word == m.word } }
        if (learnt.isEmpty() && due.isEmpty()) Say("Your words gather here after the first lesson: those you have, those that are getting weak, and those to bring back today.", size = 18.sp)
        else { if (due.isNotEmpty()) { Main(if (due.size == 1) "Bring back ${due[0].word}" else "Bring back ${minOf(Course.SAVE, due.size)} words", Modifier.fillMaxWidth(), ta = "மறக்கும் முன் நினைவுபடுத்து") { nav.go(Page.Show(due.take(Course.SAVE).map { it.word })) }; Spacer(Modifier.height(26.dp)) }
            @Composable fun group(title: String, more: String, l: List<Mark>, c: Color) { if (l.isEmpty()) return; var all by remember { mutableStateOf(false) }; Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) { Say("${l.size}", size = 40.sp, font = Loud, tight = true, color = c); Column { Say(title, size = 19.sp, weight = 700); Quiet(more, size = 15.sp) } }; Spacer(Modifier.height(10.dp)); FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { for (m in if (all) l else l.take(12)) Chip(m.word, false) { nav.go(Page.Word(m.word)) }; if (!all && l.size > 12) Chip("${l.size - 12} more", true) { all = true } }; Spacer(Modifier.height(28.dp)) }
            group("To bring back today", "You are about to forget these", due, Color(0xFFFFA45C)); group("Getting weak", "They come back in the next days", soon.sortedBy { Memory.chance(it, now) }, Color(0xFFF4E07A)); group("Strong", "You would know these right now", firm.sortedByDescending { it.stability }, g.high) }
        Spacer(Modifier.height(38.dp)); Part("Your days"); Month(days)
        if (own.isNotEmpty()) { Spacer(Modifier.height(34.dp)); Part("Your own sentences"); for (o in own.takeLast(6).reversed()) Say("“${o.text}”", Modifier.fillMaxWidth().tap { nav.go(Page.Word(o.word)) }.padding(vertical = 8.dp), 18.sp) }
        Spacer(Modifier.height(30.dp)) } } } }

/** Five weeks of days, each as full as the day was. */
@Composable private fun Month(days: Map<String, Day>) { val today = dayOf(); val first = today.minusDays((today.dayOfWeek.value - 1).toLong() + 28); val full = days.values.count { it.full }; Column(verticalArrangement = Arrangement.spacedBy(6.dp)) { Row { for (d in DayOfWeek.entries) Say(d.getDisplayName(TextStyle.NARROW, Locale.ENGLISH), Modifier.weight(1f), 13.sp, ink.soft, align = androidx.compose.ui.text.style.TextAlign.Center) }
    for (w in 0L..4L) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { for (d in 0L..6L) { val x = first.plusDays(w * 7 + d); val n = days["$x"]?.done?.size ?: 0; val g = ink; Box(Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(10.dp)).drawBehind { drawRect(g.ink.copy(alpha = if (x > today) .04f else .11f)); val y = size.height * (n / 10f).coerceAtMost(1f); drawRect(if (n >= 10) g.high else g.high.copy(alpha = .55f), Offset(0f, size.height - y), Size(size.width, y)) }.then(if (x == today) Modifier.border(2.dp, g.ink, RoundedCornerShape(10.dp)) else Modifier).semantics { contentDescription = "$x: $n words" }, Alignment.Center) { if (n > 0) Say("$n", Modifier.clearAndSetSemantics {}, 13.sp, if (n >= 6) g.deep else g.ink, 700, tight = true) } } }
    Quiet(if (full == 0) "A day with ten words is full." else "$full full ${if (full == 1) "day" else "days"} in all, ten words each.") } }
