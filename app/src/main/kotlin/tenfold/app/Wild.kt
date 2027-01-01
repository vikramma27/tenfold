package tenfold.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.*
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import tenfold.app.ui.*
import tenfold.core.Known
import tenfold.core.Level

/** Words met elsewhere: marked in any app, or a whole text shared to Tenfold, which picks out what is probably new. */
class Wild : ComponentActivity() {
    override fun onCreate(s: Bundle?) { enableEdgeToEdge(SystemBarStyle.dark(0), SystemBarStyle.dark(0)); super.onCreate(s); val text = (intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT) ?: intent.getCharSequenceExtra(Intent.EXTRA_TEXT) ?: "").toString().trim().take(60_000); val nav = Nav()
        setContent { val started by app.started.collectAsState(); CompositionLocalProvider(LocalApp provides app, LocalNav provides nav, LocalStill provides app.diary.taste.collectAsState().value.calm) { Box(Modifier.fillMaxSize().background(Color(0x99000000)).clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null, onClickLabel = "Close") { finish() }, Alignment.BottomCenter) { if (started) Box(Modifier.fillMaxWidth().fillMaxHeight(.86f).clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null) {}.clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)).background(house.deep)) { Found(text, nav) { finish() } } } } } }
}
@Composable private fun Found(text: String, nav: Nav, close: () -> Unit) { val a = LocalApp.current; val c = androidx.compose.ui.platform.LocalContext.current; if (nav.leaves.any { it.page == Page.Voices }) LaunchedEffect(Unit) { c.startActivity(Intent(c, tenfold.app.Main::class.java).setAction("voices").putExtra("tell", "voices").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); nav.leaves.clear(); close() }
    val asked = nav.leaves.lastOrNull { !it.going }?.page as? Page.Word; androidx.activity.compose.BackHandler(asked != null) { nav.leaves.clear() }; val taste by a.diary.taste.collectAsState(); val wishes by a.diary.wishes.collectAsState()
    class Hit(val word: String, val item: Item)
    val hits by produceState<List<Hit>?>(null, text) { value = withContext(Dispatchers.Default) { a.words.base(text)?.let { w -> a.words.id(w)?.let(a.words::item)?.let { listOf(Hit(w, it)) } } ?: Regex("[A-Za-z][A-Za-z'’-]+").findAll(text).map { it.value }.distinctBy { it.lowercase() }.take(3000).mapNotNull { a.words.base(it) }.distinct().mapNotNull { w -> a.words.id(w)?.let(a.words::item)?.let { Hit(w, it) } }.filter { a.diary.marks.value[it.word]?.known.let { k -> k == null || k != Known.KNOWN } && Level.guess(it.item.zipf, taste.level) != Known.KNOWN && it.item.zipf < 5.2 }.sortedBy { it.item.zipf }.take(60).toList() } }
    val h = hits; val one = asked?.word ?: h?.singleOrNull()?.word?.takeIf { text.length < 60 }; val e = one?.let { entryOf(it) }
    if (e != null) { Scene(e, small = true, back = { if (asked != null) nav.leaves.clear() else close() }, bar = { val on = e.word in wishes; val had = a.diary.marks.collectAsState().value[e.word]?.met ?: 0L; if (had > 0) Main("Done", Modifier.fillMaxWidth(), on = close) else Main(if (on) "It will be among your next ten" else "Teach me this", Modifier.fillMaxWidth()) { if (on) close() else a.diary.wish(e.word) } }); return }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(24.dp)) { Round(Sign.CLOSE, "Close", on = close); Spacer(Modifier.height(16.dp)); if (h == null) { Quiet("Looking through the text", size = 17.sp); return@Column }
        if (h.isEmpty()) { Title("Nothing new here"); Spacer(Modifier.height(8.dp)); Quiet("You probably know every word in this text.", size = 17.sp) } else { Title("${h.size} ${if (h.size == 1) "word" else "words"} for you"); Spacer(Modifier.height(6.dp)); Quiet("From what you shared. Touch the ones you want to learn.", size = 16.sp); Spacer(Modifier.height(16.dp))
            for (x in h) { val on = x.word in wishes; Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) { Column(Modifier.weight(1f).tap { nav.leaves.clear(); nav.go(Page.Word(x.word)) }.padding(vertical = 9.dp)) { Say(x.word, size = 27.sp, font = Tall, tight = true); Say(x.item.ta.ifEmpty { x.item.first }, size = 15.sp, color = house.soft, lines = 1) }; Round(if (on) Sign.CHECK else Sign.PLUS, if (on) "Wanted: ${x.word}" else "Teach me ${x.word}", strong = on) { a.diary.wish(x.word, !on) } } } } } }
