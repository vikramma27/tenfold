package tenfold.app

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.*
import kotlinx.coroutines.*
import kotlinx.coroutines.launch
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters
import tenfold.app.Hand.d
import tenfold.app.Hand.down
import tenfold.app.Hand.has
import tenfold.app.Hand.known
import tenfold.app.Hand.on
import tenfold.app.Hand.open
import tenfold.app.Hand.pace
import tenfold.app.Hand.ready
import tenfold.app.Hand.say
import tenfold.app.Hand.gone
import tenfold.app.Hand.see
import tenfold.app.Hand.shot
import tenfold.app.Hand.touch
import tenfold.app.Hand.word
import tenfold.core.*
import java.io.File

@RunWith(AndroidJUnit4::class) @FixMethodOrder(MethodSorters.NAME_ASCENDING) class JourneyTest {
    private val a get() = Hand.app
    @After fun rest() { Hand.say("now: " + Hand.all().take(300)); a.reel.stop(); Hand.i.runOnMainSync { } }

    @Test fun a_welcome() { val t = System.currentTimeMillis(); open(); ready(); say("dictionary open after ${System.currentTimeMillis() - t} ms, ${a.words.size} words, ${a.words.core.size} to teach"); see("Begin", 60); Thread.sleep(2500); shot("01-opening"); touch("Begin")
        // Somebody who knows words above 3.8 and half of those near it.
        for (n in 1..12) { see("$n of 12"); if (n == 2 || n == 9) { Thread.sleep(1600); shot("02-test-$n") }; val w = d.findObject(By.pkg(a.packageName).clazz("android.widget.Button").desc(java.util.regex.Pattern.compile("[a-z' -]+")))?.contentDescription; val z = w?.let { a.words.zipf(it) } ?: 3.0; touch(if (z > 3.8) "I know it" else if (z > 3.2) "Half known" else "New to me") }
        see("You know about", 30); Thread.sleep(2300); shot("03-result"); touch("Continue", scroll = true); see("When are you up?"); Thread.sleep(800); shot("04-rhythm"); touch("Yes, send me words"); see("Shall I talk, and listen?"); Thread.sleep(800); shot("05-voice"); touch("Start without them"); see("Got it", 30); Thread.sleep(2500); shot("06-first-word"); see("Pause", 5); assertTrue("the first word does not teach itself", a.days.today().words.none { a.diary.mark(it).met > 0 }); touch("Today's words"); see("still to meet"); Thread.sleep(900); shot("07-today-list"); d.pressBack()
        val level = a.diary.taste.value.level; say("level $level, knows ${a.words.reach(level)}"); assertTrue("level $level", level in 2.9..4.2); val day = a.days.today(); say("ten: ${day.words}"); assertEquals(10, day.words.distinct().size); for (w in day.words) { val e = a.words.entry(w)!!; assertTrue(w, e.meaning.isNotEmpty() && e.lines.isNotEmpty()) } }

    @Test fun b_sitting() { known(); val t = a.days.today(); open(); see("Got it", 40); var met = 0; var own = false; var asked = 0; val kinds = sortedMapOf<String, Int>(); var swapped = false; val end = System.currentTimeMillis() + 9 * 60_000
        while (System.currentTimeMillis() < end) { if (on("Done") && !on("Got it")) break; val day = a.days.today()
            fun step(k: String, f: () -> Unit) { kinds.merge(k, 1, Int::plus); if (kinds[k] == 1) { Thread.sleep(900); shot("10-$k") }; f(); asked++ }
            when {
                on("I knew this") -> { if (met == 0) { Thread.sleep(1500); shot("08-meet"); down(); shot("08-meet-2"); down(); shot("08-meet-3"); down(2); shot("08-meet-4") }
                    // Nobody touches anything: the word teaches itself to the end, and the next page comes.
                    if (met == 1 && !own) { own = true; val from = System.currentTimeMillis(); val w = a.days.today().words.first { (a.diary.mark(it).met) == 0L }; var k = 0; while (a.diary.mark(w).met == 0L && System.currentTimeMillis() - from < 120_000) { Thread.sleep(2500); if (k++ < 9) shot("09-by-itself-$k") }; assertTrue("it does not go on by itself: $w", a.diary.mark(w).met > 0); say("$w taught itself in ${(System.currentTimeMillis() - from) / 1000} s"); met++; Thread.sleep(900); continue }
                    /* The lesson goes on by itself, perhaps just now: touched at once or not at all. */ fun quick(w: String) = d.findObject(By.text(w))?.let { runCatching { it.click() }.isSuccess } == true
                    met++; if (met >= 3 && !swapped) { if (!quick("I knew this")) continue; Thread.sleep(1500); if (a.days.today().words == day.words) continue; swapped = true; val n = a.days.today(); assertEquals(10, n.words.size); assertNotEquals(day.words, n.words) } else { quick("Got it"); Thread.sleep(700) } }
                on("What does it mean?") -> step("word") { val w = day.words.first { x -> d.hasObject(By.desc(x)) }; if (kinds["word"] == 2) { touch("I don't remember", scroll = true) } else touch(a.words.entry(w)!!.meaning, scroll = true); Thread.sleep(300); if (kinds["word"] == 1) { Thread.sleep(1500); shot("11-right") } }
                on("Which word is missing?") -> step("gap") { val text = d.findObject(By.textContains("_____")).text; touch(day.words.first { x -> Sitting.gap(a.words.entry(x)!!)?.let { it.first + "_____" + it.third } == text }, scroll = true) }
                on("Which word says this?") -> step("tamil") { touch(day.words.first { x -> d.hasObject(By.text(a.words.entry(x)!!.short)) }, scroll = true) }
                on("Spell the word that means") -> step("spell") { val w = day.words.first { x -> d.hasObject(By.text(a.words.entry(x)!!.meaning)) }; for (ch in w) d.findObjects(By.desc("Letter $ch")).first { it.isEnabled }.click().also { Thread.sleep(250) } }
                on("What did you hear?") -> step("sound") { touch("I don't remember", scroll = true) }
                on("It comes back in a moment.") -> { if (kinds.merge("wrong", 1, Int::plus) == 1) { Thread.sleep(900); shot("11-wrong") }; /* It goes on by itself, perhaps just now. */ d.findObject(By.text("Carry on"))?.let { runCatching { it.click() } }; Thread.sleep(700) }
                else -> Thread.sleep(250) } }
        say("met $met, answers $asked, $kinds"); see("Done", 5); Thread.sleep(3500); shot("12-curtain"); assertTrue("no word was put aside", swapped); val day = a.days.today(); assertTrue("done ${day.done}", day.full); assertTrue(met >= 10); touch("Done", scroll = true); see("Ten of ten"); Thread.sleep(2500); shot("13-ten-of-ten"); touch("Teach me three more", scroll = true); see("Got it"); assertEquals(13, a.days.today().words.distinct().size); d.pressHome(); open(); see("Got it"); assertTrue(day.words.all { a.diary.mark(it).asked }) }

    /** Every way of performing, twice: while it moves and when it has settled. */
    @Test fun c_acts() { known(); a.diary.taste { it.copy(self = false) }; for (act in listOf("fall", "rise", "burn", "freeze", "flow", "drift", "shatter")) act(act); a.diary.taste { it.copy(self = true) } }
    @Test fun d_acts() { known(); a.diary.taste { it.copy(self = false) }; for (act in listOf("grow", "glow", "dark", "tremble", "rush", "spin", "press")) act(act); a.diary.taste { it.copy(self = true) } }
    @Test fun e_acts() { known(); a.diary.taste { it.copy(self = false) }; for (act in listOf("spread", "hide", "split", "weave", "pulse", "fade", "still")) act(act); a.diary.taste { it.copy(self = true) } }
    private fun act(act: String) { val w = a.words.core.filter { it.act == act }.let { l -> l.firstOrNull { it.hand } ?: l.first() }.word; tenfold.app.ui.Strength.full = false; word(w); see(w, 90); /* Read with the light air, which a slow machine can do; pictures with the full one. */ tenfold.app.ui.Strength.full = true; Thread.sleep(1500); shot("20-$act-1-$w"); Thread.sleep(1500); shot("20-$act-2-$w"); Thread.sleep(3500); shot("20-$act-3-$w"); tenfold.app.ui.Strength.full = false; d.pressBack(); Thread.sleep(700) }

    @Test fun f_pages() { known(); val day = a.days.today(); val now = System.currentTimeMillis(); for ((n, w) in day.words.take(7).withIndex()) { a.days.meet(w); a.diary.put(a.diary.mark(w).copy(stability = .5 + n * n, last = now - (n + 1) * 40_000_000L, due = now - 1000 + n * 3_000_000L, met = now - 90_000_000L, right = 1)) }
        for (n in 1L..12L) { val x = dayOf().minusDays(n); val l = a.words.core.drop(n.toInt() * 40).take(10).map { it.word }; a.diary.put(Day("$x", l, l.take((n * 7 % 11).toInt()).toSet())) }
        open(); Hand.tab("Words", "Search in English"); run { val t = System.currentTimeMillis(); a.words.index; say("the shelf was ready after ${System.currentTimeMillis() - t} ms"); say("Words stands at ${d.findObject(By.text("Words"))?.visibleBounds?.toShortString()}"); while (!d.hasObject(By.textStartsWith("All ${"%,d".format(a.words.size)}")) && System.currentTimeMillis() - t < 20_000) Thread.sleep(50); say("the shelf was seen after ${System.currentTimeMillis() - t} ms") }; Thread.sleep(1200); shot("30-words"); touch("Search in English or தமிழ்"); d.findObject(By.clazz("android.widget.EditText")).text = "eph"; Thread.sleep(1200); shot("31-search"); see("ephemeral"); d.findObject(By.clazz("android.widget.EditText")).text = "நீர்"; Thread.sleep(1200); shot("32-search-tamil"); d.findObject(By.clazz("android.widget.EditText")).text = "zzqx"; Thread.sleep(900); see("Nothing begins with"); touch("Clear"); d.pressBack(); Thread.sleep(600); if (!on("Progress")) open()
        touch("Progress"); Thread.sleep(2500); shot("33-grown"); down(); shot("34-grown-2"); down(2); shot("34-grown-3"); touch("Settings"); Thread.sleep(1200); shot("35-settings"); down(); shot("36-settings-2"); down(2); shot("36-settings-3")
        touch("Voices and speaking", 60, scroll = true); Thread.sleep(900); shot("37-voices"); d.pressBack(); Thread.sleep(800); touch("Sources and licences", 60, scroll = true); see("The works Tenfold stands on"); shot("38-papers"); d.pressBack(); Thread.sleep(800); touch("New versions", 60, scroll = true); see("On this phone"); Thread.sleep(600); shot("39-updates"); touch("Look now", scroll = true); run { val e = System.currentTimeMillis() + 40_000; while (!has("I could not look just now") && System.currentTimeMillis() < e) Thread.sleep(200); if (!has("I could not look just now")) { say("no answer: ${a.updates.state.value}"); touch("Look now") } }; see("I could not look just now", 40); d.pressBack(); gone("On this phone"); see("Settings") }

    @Test fun g_cues() { known(); a.days.today(); d.pressHome(); val w = a.days.today().words.first(); a.diary.put(tenfold.core.Mark(w)); a.cues.word(w); assertTrue("no message", Hand.shade(By.textStartsWith(w))); Thread.sleep(1200); shot("40-cue"); widen(w); shot("41-cue-open"); d.findObject(By.text("Got it")).click(); val end = System.currentTimeMillis() + 15_000; while (a.diary.mark(w).met == 0L && System.currentTimeMillis() < end) Thread.sleep(200); assertTrue("the touch was lost", a.diary.mark(w).met > 0)
        d.pressBack(); a.cues.quiz(w); assertTrue("no question", Hand.shade(By.text("Which word was this?"))); widen("Which word was this?"); shot("42-quiz"); d.findObject(By.text(w)).click(); assertTrue("no answer", d.wait(Until.hasObject(By.text("Yes, $w")), 15_000)); Thread.sleep(1000); shot("43-quiz-right"); assertTrue(a.diary.mark(w).asked); a.cues.fire(Cues.What.EVENING); Thread.sleep(2500); shot("44-evening"); d.pressBack(); d.pressHome() }
    private fun widen(near: String) { repeat(4) { if (d.hasObject(By.text("Got it")) || near.startsWith("Which") && d.findObjects(By.clazz("android.widget.Button")).size >= 3) return; d.findObject(By.textStartsWith(near))?.let { val b = it.visibleBounds; d.swipe(b.centerX(), b.centerY(), b.centerX(), b.centerY() + 500, 30) }; Thread.sleep(1200) } }

    @Test fun h_otherApps() { known(); d.pressHome(); val c = Hand.i.targetContext; c.startActivity(Intent(c, Wild::class.java).setAction(Intent.ACTION_PROCESS_TEXT).setType("text/plain").putExtra(Intent.EXTRA_PROCESS_TEXT, "Scrutinized").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); see("Teach me this", 30); Thread.sleep(1800); shot("50-lookup"); touch("Teach me this"); assertTrue(a.diary.wishes.value.toString(), a.diary.wishes.value.any { it.startsWith("scrutini") }); touch("Back")
        c.startActivity(Intent(c, Wild::class.java).setAction(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "The frugal minister was reluctant to condone such extravagance, and the subsequent uproar was cacophonous. Critics lambasted the ephemeral truce as a mere facade; the exacerbated feud between both factions festered on.").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); see("for you", 30); Thread.sleep(900); shot("51-shared"); d.pressBack() }

    @Test fun i_copies() { known(); val w = a.days.today().words.first(); a.days.meet(w); a.diary.add(Own(w, "Mine.", 1)); val m = a.diary.marks.value; val t = a.diary.copy(); a.diary.wipe(); assertTrue(a.diary.marks.value.isEmpty()); assertFalse(a.diary.restore("{\"kind\":\"other\"}")); assertFalse(a.diary.restore("nonsense")); assertTrue(a.diary.restore(t)); assertEquals(m, a.diary.marks.value); a.diary.open(); assertEquals(m, a.diary.marks.value); assertEquals(1, a.diary.own.value.count { it.text == "Mine." }); assertTrue(a.diary.taste.value.ready) }

    @Test fun j_listen() { known(); open(); touch("Today's words", 40); touch("Just listen", scroll = true); Thread.sleep(5000); shot("60-listen"); assertTrue(a.reel.on.value); val at = a.reel.at.value; touch("The next one"); Thread.sleep(1500); assertTrue(a.reel.at.value > at); d.pressHome(); Thread.sleep(6000); assertTrue("it stops with the screen", a.reel.on.value); open(); touch("Pause"); Thread.sleep(600); assertFalse(a.reel.on.value); assertNotNull("the word is lost in the pause", a.reel.now.value); touch("Play"); Thread.sleep(1500); d.pressBack(); Thread.sleep(1500); d.pressBack(); Thread.sleep(700); see("Playing:"); shot("61-playing"); touch("Pause listening"); assertFalse(a.reel.on.value) }

    /** After a full day the app offers a place on the home screen, once, and Android puts it there. */
    @Test fun q_widget() { Hand.fold(); known(); val keep = a.diary.copy(); try { a.diary.wipe(); known(); Poster.offered(a, false); d.pressHome(); open(); see("Got it", 40); assertFalse("offered before anything was learnt", Poster.offers(a)); d.pressHome(); a.days.today().words.forEach { a.days.answer(it, tenfold.core.Grade.GOOD) }; assertTrue(a.days.today().over)
        d.pressHome(); open { putExtra("show", true); action = "s${System.nanoTime()}" }; touch("Not now", 40, scroll = true); gone("Put a word on your home screen?"); assertFalse("it asks twice", Poster.offers(a))
        Poster.offered(a, false); touch("Words"); Thread.sleep(900); touch("Today"); see("Ten of ten"); touch("Add it", 40, scroll = true); Thread.sleep(2500); shot("70-widget-asks"); val end = System.currentTimeMillis() + 40_000; while (!Poster.there(a) && System.currentTimeMillis() < end) { (d.findObject(By.text(java.util.regex.Pattern.compile("(?i)add automatically"))) ?: d.findObject(By.clazz("android.widget.Button").text(java.util.regex.Pattern.compile("(?i)add( to home screen)?"))))?.let { runCatching { it.click() } }; Thread.sleep(1200) }; assertTrue("it is not on the home screen", Poster.there(a))
        d.pressHome(); Thread.sleep(4000); shot("71-widget"); assertTrue("the word is not on it", d.wait(Until.hasObject(By.desc(java.util.regex.Pattern.compile("[a-z]+: .*"))), 10_000)); val b = d.findObject(By.desc(java.util.regex.Pattern.compile("[a-z]+: .*"))).visibleBounds; val real = b.width() / b.height().toFloat(); say("widget ${b.width()} x ${b.height()}, drawn $real against ${Poster.drawn}"); assertTrue("the picture does not fit: $real, ${Poster.drawn}", real / Poster.drawn in .75f..1.33f); open(); see("Today"); repeat(4) { d.swipe(d.displayWidth / 2, d.displayHeight * 30 / 100, d.displayWidth / 2, d.displayHeight * 75 / 100, 20); Thread.sleep(400) }; see("Ten of ten"); gone("Put a word on your home screen?") } finally { a.diary.restore(keep) } }

    /** What the moving pages cost. */
    @Test fun p_pace() { known(); open(); see("Got it", 40); pace("lesson"); touch("Pause"); pace("lesson, waiting"); word("forge"); Thread.sleep(1500); pace("burning word"); word("plummet"); Thread.sleep(1500); pace("falling word"); Thread.sleep(17_000); pace("at rest"); d.pressBack(); d.pressBack(); Thread.sleep(800); touch("Words", 40); Thread.sleep(3000); pace("words"); a.scope.launch { a.reel.play(0) }; open { putExtra("listen", true) }; Thread.sleep(2000); pace("reel"); a.reel.stop() }

    /** The ends of the day can be pulled again and again. */
    @Test fun m_dial() { known(); val old = a.diary.taste.value; try { a.diary.taste { it.copy(rhythm = Rhythm()) }; open(); Hand.tab("Settings", "Awake from"); Thread.sleep(1500); fun pull(from: Double, to: Double) { val b = d.findObject(By.descStartsWith("Awake from")).visibleBounds; val q = b.width() * 121 / 290.0; fun at(h: Double) = android.graphics.Point((b.centerX() + q * kotlin.math.sin(h / 12 * Math.PI)).toInt(), (b.centerY() - q * kotlin.math.cos(h / 12 * Math.PI)).toInt())
            d.swipe((0..8).map { at(from + (to - from) * it / 8) }.toTypedArray(), 12); Thread.sleep(700) }
        fun near(h: Double, m: Int) = assertTrue("$h h, but it is $m min", kotlin.math.abs(m - h * 60) <= 30)
        fun r() = a.diary.taste.value.rhythm
        pull(8.0, 6.0); near(6.0, r().wake); pull(6.0, 7.5); near(7.5, r().wake); pull(22.0, 23.5); near(23.5, r().sleep); pull(23.5, 21.0); near(21.0, r().sleep); pull(7.5, 9.0); near(9.0, r().wake); near(21.0, r().sleep); pull(12.5, 11.0); near(11.0, r().wake); shot("62-dial") } finally { a.diary.set(old) } }

    /** The teacher without a microphone and without the part that listens: it says what is missing, and how to get it. */
    @Test fun n_coach() { known(); word("plummet"); touch("Say it yourself"); see("I can't listen yet"); Thread.sleep(700); shot("63-no-ear"); touch("Not now", scroll = true); gone("I can't listen yet"); d.pressBack() }

    @Test fun k_everyWordOpens() { known(); val t = System.nanoTime(); var n = 0; var noTamil = 0; var noSay = 0; for (c in a.words.core) { val e = a.words.entry(c.word)!!; assertTrue(c.word, e.meaning.isNotEmpty()); assertTrue(c.word, e.act in tenfold.app.ui.grades); if (e.short.isEmpty()) noTamil++; if (e.say.isEmpty()) noSay++; assertTrue(c.word, Sitting.others(a, e, 3).size == 3); n++ }; say("$n words opened in ${(System.nanoTime() - t) / 1_000_000} ms, $noTamil without Tamil, $noSay without a respelling")
        fun timed(k: String, f: () -> Any?) { val u = System.nanoTime(); f(); say("$k took ${(System.nanoTime() - u) / 1_000_000} ms") }; timed("search eph") { assertEquals("ephemeral", a.words.search("eph").first().word) }; timed("search நீர்") { assertTrue(a.words.search("நீர்").any { it.word == "water" }) }; timed("search one letter") { a.words.search("s") }; timed("the shelf") { a.words.index }; timed("the level") { a.words.reach(3.5) }
        val dir = File(Hand.i.targetContext.getExternalFilesDir(null), "shots").apply { mkdirs() }; for (c in a.words.core.filter { it.hand }.take(4)) File(dir, "70-poster-${c.word}.jpg").outputStream().use { Poster.draw(a, a.words.entry(c.word)!!, 1000, 480).compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, it) } }

    /** The first touch after the app is opened counts, every time; also right after a key, when Android changes between keys and touch. */
    @Test fun s_firstTouch() { known(); var lost = 0; for (n in 1..10) { d.pressHome(); Thread.sleep(500); open(); val (tab, sign) = if (n % 2 == 1) "Settings" to "Your rhythm" else "Words" to "Search in English or தமிழ்"; see(tab); /* From the settings; on the page for searching a key would open the keyboard over the tabs. */ if (n % 4 == 2) { d.pressKeyCode(android.view.KeyEvent.KEYCODE_TAB); Thread.sleep(400) }; touch(tab); val end = System.currentTimeMillis() + 12_000; while (!has(sign) && System.currentTimeMillis() < end) Thread.sleep(150); if (!has(sign)) { lost++; shot("90-lost-$n"); say("touch $n on $tab was lost: ${Hand.all().take(160)}") } }; say("$lost of 10 first touches lost"); assertEquals(0, lost)
        // A page over another can be read, and the one below it not.
        for (w in listOf("plummet", "immense", "glimmer")) { word(w); see(w, 30); see("Say it yourself", 30); assertFalse(has("Your rhythm")); d.pressBack(); Thread.sleep(900) } }

    /** What is touched, what is remembered and what the app does next belong together. */
    @Test fun r_mind() { known(); val keep = a.diary.copy(); try { a.diary.wipe(); known(); val now = System.currentTimeMillis(); val day = tenfold.core.Memory.DAY; val at = a.diary.taste.value.level
        // Said at the beginning: the half known one is taught first of all, the known one is not.
        val near = a.words.core.filter { it.zipf in at - .6..at - .35 }; val half = near[0].word; val sure = near[1].word; a.diary.say(half, Known.HALF); a.diary.say(sure, Known.KNOWN); val t = a.days.today(); assertTrue("$half is not in ${t.words}", half in t.words); assertFalse(sure in t.words)
        // "I knew this", and taken back: everything is as it was.
        val w = t.words[2]; val new = a.days.swap(w)!!; assertTrue(a.diary.taste.value.level < at); assertFalse(w in a.days.today().words); a.days.back(w, new); assertEquals(at, a.diary.taste.value.level, 1e-9); assertEquals(t.words, a.days.today().words); assertEquals(0L, a.diary.mark(w).met)
        // Thirty fading words: twenty are saved in the lesson, between all ten new ones, the weakest first.
        val old = a.words.core.filter { it.word !in t.words && it.word != sure }.take(30).map { it.word }; old.forEachIndexed { i, x -> a.diary.put(tenfold.core.Mark(x, Known.HALF, now - 40 * day, now - (10 + i) * day, now - day, 5.0, 5.0, 2, 0)) }
        fun steps() = Sitting(a).let { s -> generateSequence { s.now.also { s.next() } }.toList() }
        val l = steps(); assertEquals(20, l.count { it is Ask && it.word in old }); assertEquals(t.words, l.filterIsInstance<Meet>().map { it.word }); assertEquals(old.last(), l[0].word)
        // Answered wrong in a message: it comes back in this very lesson. Right: it is left in peace.
        kotlinx.coroutines.runBlocking { a.cues.touched("pick", old[3], "something else"); a.cues.touched("pick", old[29], old[29]) }; assertTrue(a.diary.mark(old[3]).due < now + 15 * 60_000); assertEquals(1, a.diary.mark(old[3]).wrong); assertTrue(a.diary.mark(old[29]).due > System.currentTimeMillis() + 5 * day); assertFalse(steps().any { it.word == old[29] })
        // A strong word, called half known: tomorrow it is asked.
        val s = a.words.core.first { it.word !in t.words && it.word !in old && it.word != sure }.word; a.diary.put(tenfold.core.Mark(s, Known.KNOWN, 1, now - day, now + 300 * day, 300.0, 5.0, 7, 0)); a.diary.say(s, Known.HALF); assertTrue(a.diary.due(now + day).any { it.word == s })
        // All ten learnt: the lesson goes on with what fades, and the evening speaks of it.
        t.words.forEach { a.days.answer(it, Grade.GOOD) }; assertTrue(a.days.today().over); d.pressHome(); a.cues.fire(Cues.What.EVENING); assertTrue("the evening says nothing of them", Hand.shade(By.textContains("older words are fading"))); shot("80-fading"); d.pressBack(); a.cues.clear()
        // No message twice in a row while there are others.
        a.diary.wipe(); known(); a.days.today(); val sp = a.getSharedPreferences("cues", 0); val said = (1..4).map { a.cues.fire(); sp.getString("shown", null) }; assertEquals("$said", 4, said.distinct().size); a.cues.clear() } finally { a.diary.restore(keep) } }

    /** Words that were handed out and never opened come again; a known one makes room; an answer after three in the morning counts for the evening before. */
    @Test fun l_days() { known(); val keep = a.diary.copy(); try { a.diary.wipe(); known(); val old = a.words.core.filter { it.hand }.take(10).map { it.word }; val y = dayOf().minusDays(1); a.diary.put(Day("$y", old)); a.diary.put(a.diary.mark(old[0]).copy(met = 5, last = 5)); val t = a.days.today(); assertEquals(10, t.words.distinct().size); assertFalse(old[0] in t.words); assertTrue("nothing came back: ${t.words}", t.words.any { it in old })
        val new = a.days.swap(t.words[3]); assertNotNull(new); assertEquals(10, a.days.today().words.distinct().size); assertTrue(new!! in a.days.today().words); assertEquals(Known.KNOWN, a.diary.mark(t.words[3]).known); val w = old.first { it !in a.days.today().words }; a.days.answer(w, Grade.GOOD); assertTrue(w in a.diary.days.value["$y"]!!.done); assertTrue(a.days.today().done.isEmpty()) } finally { a.diary.restore(keep) } }
}
