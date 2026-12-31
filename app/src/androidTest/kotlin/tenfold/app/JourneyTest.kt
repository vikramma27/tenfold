package tenfold.app

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.*
import kotlinx.coroutines.*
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
import tenfold.app.Hand.ready
import tenfold.app.Hand.say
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
        for (n in 1..18) { see("$n of 18"); if (n == 2 || n == 9) { Thread.sleep(1600); shot("02-test-$n") }; val w = d.findObject(By.pkg(a.packageName).clazz("android.widget.Button").desc(java.util.regex.Pattern.compile("[a-z' -]+")))?.contentDescription; val z = w?.let { a.words.zipf(it) } ?: 3.0; touch(if (z > 3.8) "I know it" else if (z > 3.2) "Half known" else "New to me") }
        see("You know about", 30); Thread.sleep(2300); shot("03-result"); touch("Continue", scroll = true); see("When are you up?"); Thread.sleep(800); shot("04-rhythm"); touch("Let them come", scroll = true); see("Give it a voice"); Thread.sleep(800); shot("05-voice"); touch("Show me my ten", scroll = true); see("Start today's words", 30); Thread.sleep(1500); shot("06-today"); down(2); shot("07-today-list")
        val level = a.diary.taste.value.level; say("level $level, knows ${a.words.reach(level)}"); assertTrue("level $level", level in 2.9..4.2); val day = a.days.today(); say("ten: ${day.words}"); assertEquals(10, day.words.distinct().size); for (w in day.words) { val e = a.words.entry(w)!!; assertTrue(w, e.meaning.isNotEmpty() && e.lines.isNotEmpty()) } }

    @Test fun b_sitting() { known(); val t = a.days.today(); open(); touch("Start today's words", 40, scroll = true); var met = 0; var asked = 0; val kinds = sortedMapOf<String, Int>(); var swapped = false; val end = System.currentTimeMillis() + 9 * 60_000
        while (System.currentTimeMillis() < end) { if (on("Done")) break; val day = a.days.today()
            fun step(k: String, f: () -> Unit) { kinds.merge(k, 1, Int::plus); if (kinds[k] == 1) { Thread.sleep(900); shot("10-$k") }; f(); asked++ }
            when {
                on("I knew this") -> { if (met == 0) { Thread.sleep(1500); shot("08-meet"); down(); shot("08-meet-2"); down(); shot("08-meet-3"); down(2); shot("08-meet-4") }; met++; if (met == 3 && !swapped) { swapped = true; touch("I knew this"); val n = a.days.today(); assertEquals(10, n.words.size); assertNotEquals(day.words, n.words) } else touch("Got it") }
                on("What does it mean?") -> step("word") { val w = day.words.first { x -> d.hasObject(By.desc(x)) }; touch(a.words.entry(w)!!.meaning, scroll = true) }
                on("Which word is missing?") -> step("gap") { val text = d.findObject(By.textContains("_____")).text; touch(day.words.first { x -> Sitting.gap(a.words.entry(x)!!)?.let { it.first + "_____" + it.third } == text }, scroll = true) }
                on("Which word says this?") -> step("tamil") { touch(day.words.first { x -> d.hasObject(By.text(a.words.entry(x)!!.short)) }, scroll = true) }
                on("Spell the word that means") -> step("spell") { val w = day.words.first { x -> d.hasObject(By.text(a.words.entry(x)!!.meaning)) }; for (ch in w) d.findObjects(By.desc("Letter $ch")).first { it.isEnabled }.click().also { Thread.sleep(250) } }
                on("What did you hear?") -> step("sound") { touch("I don't remember", scroll = true) }
                on("It comes back in a moment.") -> { if (kinds.merge("wrong", 1, Int::plus) == 1) { Thread.sleep(900); shot("11-wrong") }; touch("Carry on") }
                else -> Thread.sleep(250) } }
        say("met $met, answers $asked, $kinds"); see("Done", 5); Thread.sleep(3500); shot("12-curtain"); val day = a.days.today(); assertTrue("done ${day.done}", day.full); assertTrue(met >= 10); touch("Done", scroll = true); see("Ten of ten."); Thread.sleep(1500); shot("13-ten-of-ten"); assertTrue(day.words.all { a.diary.mark(it).asked }) }

    /** Every way of performing, twice: while it moves and when it has settled. */
    @Test fun c_acts() { known(); a.diary.taste { it.copy(self = false) }; for (act in listOf("fall", "rise", "burn", "freeze", "flow", "drift", "shatter")) act(act); a.diary.taste { it.copy(self = true) } }
    @Test fun d_acts() { known(); a.diary.taste { it.copy(self = false) }; for (act in listOf("grow", "glow", "dark", "tremble", "rush", "spin", "press")) act(act); a.diary.taste { it.copy(self = true) } }
    @Test fun e_acts() { known(); a.diary.taste { it.copy(self = false) }; for (act in listOf("spread", "hide", "split", "weave", "pulse", "fade", "still")) act(act); a.diary.taste { it.copy(self = true) } }
    private fun act(act: String) { val w = a.words.core.filter { it.act == act }.let { l -> l.firstOrNull { it.hand } ?: l.first() }.word; word(w); see(w); shot("20-$act-1-$w"); Thread.sleep(1500); shot("20-$act-2-$w"); Thread.sleep(3500); shot("20-$act-3-$w"); d.pressBack(); Thread.sleep(700) }

    @Test fun f_pages() { known(); val day = a.days.today(); val now = System.currentTimeMillis(); for ((n, w) in day.words.take(7).withIndex()) { a.days.meet(w); a.diary.put(a.diary.mark(w).copy(stability = .5 + n * n, last = now - (n + 1) * 40_000_000L, due = now - 1000 + n * 3_000_000L, met = now - 90_000_000L, right = 1)) }
        for (n in 1L..12L) { val x = dayOf().minusDays(n); val l = a.words.core.drop(n.toInt() * 40).take(10).map { it.word }; a.diary.put(Day("$x", l, l.take((n * 7 % 11).toInt()).toSet())) }
        open(); touch("Words"); run { val t = System.currentTimeMillis(); a.words.index; say("the shelf was ready after ${System.currentTimeMillis() - t} ms"); while (!d.hasObject(By.textStartsWith("All ${"%,d".format(a.words.size)}")) && System.currentTimeMillis() - t < 20_000) Thread.sleep(50); say("the shelf was seen after ${System.currentTimeMillis() - t} ms") }; Thread.sleep(1200); shot("30-words"); touch("Search in English or தமிழ்"); d.findObject(By.clazz("android.widget.EditText")).text = "eph"; Thread.sleep(1200); shot("31-search"); see("ephemeral"); d.findObject(By.clazz("android.widget.EditText")).text = "நீர்"; Thread.sleep(1200); shot("32-search-tamil"); d.findObject(By.clazz("android.widget.EditText")).text = "zzqx"; Thread.sleep(900); see("Nothing begins with"); touch("Clear"); d.pressBack(); Thread.sleep(600); if (!on("Grown")) open()
        touch("Grown"); Thread.sleep(2500); shot("33-grown"); down(); shot("34-grown-2"); down(2); shot("34-grown-3"); touch("Settings"); Thread.sleep(1200); shot("35-settings"); down(); shot("36-settings-2"); down(2); shot("36-settings-3")
        touch("Voices and speaking", 60, scroll = true); Thread.sleep(900); shot("37-voices"); d.pressBack(); Thread.sleep(800); touch("Sources and licences", 60, scroll = true); see("The works Tenfold stands on"); shot("38-papers"); d.pressBack(); Thread.sleep(800); touch("New versions", 60, scroll = true); see("On this phone"); Thread.sleep(600); shot("39-updates"); touch("Look now", scroll = true); see("I could not look just now", 40); d.pressBack(); Thread.sleep(800); assertTrue(on("Settings")) }

    @Test fun g_cues() { known(); a.days.today(); d.pressHome(); val w = a.days.today().words.first(); a.diary.put(tenfold.core.Mark(w)); a.cues.word(w); d.openNotification(); assertTrue(d.wait(Until.hasObject(By.textStartsWith(w)), 15_000)); Thread.sleep(1200); shot("40-cue"); widen(w); shot("41-cue-open"); d.findObject(By.text("Got it")).click(); val end = System.currentTimeMillis() + 15_000; while (a.diary.mark(w).met == 0L && System.currentTimeMillis() < end) Thread.sleep(200); assertTrue("the touch was lost", a.diary.mark(w).met > 0)
        d.pressBack(); a.cues.quiz(w); d.openNotification(); assertTrue(d.wait(Until.hasObject(By.text("Which word was this?")), 15_000)); widen("Which word was this?"); shot("42-quiz"); d.findObject(By.text(w)).click(); assertTrue("no answer", d.wait(Until.hasObject(By.text("Yes, $w")), 15_000)); Thread.sleep(1000); shot("43-quiz-right"); assertTrue(a.diary.mark(w).asked); a.cues.fire(Cues.What.EVENING); Thread.sleep(2500); shot("44-evening"); d.pressBack(); d.pressHome() }
    private fun widen(near: String) { repeat(4) { if (d.hasObject(By.text("Got it")) || near.startsWith("Which") && d.findObjects(By.clazz("android.widget.Button")).size >= 3) return; d.findObject(By.textStartsWith(near))?.let { val b = it.visibleBounds; d.swipe(b.centerX(), b.centerY(), b.centerX(), b.centerY() + 500, 30) }; Thread.sleep(1200) } }

    @Test fun h_otherApps() { known(); val c = Hand.i.targetContext; c.startActivity(Intent(c, Wild::class.java).setAction(Intent.ACTION_PROCESS_TEXT).setType("text/plain").putExtra(Intent.EXTRA_PROCESS_TEXT, "Scrutinized").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); see("Teach me this", 30); Thread.sleep(1800); shot("50-lookup"); touch("Teach me this"); assertTrue(a.diary.wishes.value.toString(), a.diary.wishes.value.any { it.startsWith("scrutini") }); touch("Back")
        c.startActivity(Intent(c, Wild::class.java).setAction(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "The frugal minister was reluctant to condone such extravagance, and the subsequent uproar was cacophonous. Critics lambasted the ephemeral truce as a mere facade; the exacerbated feud between both factions festered on.").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); see("for you", 30); Thread.sleep(900); shot("51-shared"); d.pressBack() }

    @Test fun i_copies() { known(); val w = a.days.today().words.first(); a.days.meet(w); a.diary.add(Own(w, "Mine.", 1)); val m = a.diary.marks.value; val t = a.diary.copy(); a.diary.wipe(); assertTrue(a.diary.marks.value.isEmpty()); assertFalse(a.diary.restore("{\"kind\":\"other\"}")); assertFalse(a.diary.restore("nonsense")); assertTrue(a.diary.restore(t)); assertEquals(m, a.diary.marks.value); a.diary.open(); assertEquals(m, a.diary.marks.value); assertEquals(1, a.diary.own.value.count { it.text == "Mine." }); assertTrue(a.diary.taste.value.ready) }

    @Test fun j_listen() { known(); open(); touch("Just listen", 40, scroll = true); Thread.sleep(5000); shot("60-listen"); assertTrue(a.reel.on.value); val at = a.reel.at.value; touch("The next one"); Thread.sleep(1500); assertTrue(a.reel.at.value > at); d.pressHome(); Thread.sleep(6000); assertTrue("it stops with the screen", a.reel.on.value); open(); touch("Stop"); see("That was all."); assertFalse(a.reel.on.value); d.pressBack() }

    @Test fun k_everyWordOpens() { known(); val t = System.nanoTime(); var n = 0; var noTamil = 0; var noSay = 0; for (c in a.words.core) { val e = a.words.entry(c.word)!!; assertTrue(c.word, e.meaning.isNotEmpty()); assertTrue(c.word, e.act in tenfold.app.ui.grades); if (e.short.isEmpty()) noTamil++; if (e.say.isEmpty()) noSay++; assertTrue(c.word, Sitting.others(a, e, 3).size == 3); n++ }; say("$n words opened in ${(System.nanoTime() - t) / 1_000_000} ms, $noTamil without Tamil, $noSay without a respelling")
        fun timed(k: String, f: () -> Any?) { val u = System.nanoTime(); f(); say("$k took ${(System.nanoTime() - u) / 1_000_000} ms") }; timed("search eph") { assertEquals("ephemeral", a.words.search("eph").first().word) }; timed("search நீர்") { assertTrue(a.words.search("நீர்").any { it.word == "water" }) }; timed("search one letter") { a.words.search("s") }; timed("the shelf") { a.words.index }; timed("the level") { a.words.reach(3.5) }
        val dir = File(Hand.i.targetContext.getExternalFilesDir(null), "shots").apply { mkdirs() }; for (c in a.words.core.filter { it.hand }.take(4)) File(dir, "70-poster-${c.word}.jpg").outputStream().use { Poster.draw(a, a.words.entry(c.word)!!, 1000, 480).compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, it) } }

    /** Words that were handed out and never opened come again; a known one makes room; an answer after three in the morning counts for the evening before. */
    @Test fun l_days() { known(); val keep = a.diary.copy(); try { a.diary.wipe(); known(); val old = a.words.core.filter { it.hand }.take(10).map { it.word }; val y = dayOf().minusDays(1); a.diary.put(Day("$y", old)); a.diary.put(a.diary.mark(old[0]).copy(met = 5, last = 5)); val t = a.days.today(); assertEquals(10, t.words.distinct().size); assertFalse(old[0] in t.words); assertTrue("nothing came back: ${t.words}", t.words.any { it in old })
        val new = a.days.swap(t.words[3]); assertNotNull(new); assertEquals(10, a.days.today().words.distinct().size); assertTrue(new!! in a.days.today().words); assertEquals(Known.KNOWN, a.diary.mark(t.words[3]).known); val w = old.first { it !in a.days.today().words }; a.days.answer(w, Grade.GOOD); assertTrue(w in a.diary.days.value["$y"]!!.done); assertTrue(a.days.today().done.isEmpty()) } finally { a.diary.restore(keep) } }
}
