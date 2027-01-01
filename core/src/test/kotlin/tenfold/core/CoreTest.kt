package tenfold.core

import org.junit.Assert.*
import org.junit.Test

class CoreTest {
    private val now = 1_800_000_000_000L; private val day = Memory.DAY
    @Test fun intervalsGrowAndForgettingBringsBack() {
        var m = Memory.meet(Mark("wane"), now); var t = now + 600_000; val gaps = ArrayList<Long>()
        repeat(5) { m = Memory.answer(m, Grade.GOOD, t); gaps += m.due - t; t = m.due }
        assertEquals(gaps.sorted(), gaps); assertTrue(gaps[0] in 2 * day..5 * day); assertEquals(Known.KNOWN, m.known)
        assertEquals(0.9, Memory.chance(m, m.due), 0.02)
        val f = Memory.answer(m, Grade.FORGOT, t); assertTrue(f.due - t < day); assertTrue(f.stability < m.stability); assertEquals(Known.HALF, f.known); assertEquals(1, f.wrong)
    }
    @Test fun chanceFallsWithTimeAndAClockSetBackHarmsNothing() {
        val m = Memory.answer(Mark("x"), Grade.GOOD, now); assertTrue(Memory.chance(m, now + 30 * day) < Memory.chance(m, now + day)); assertEquals(1.0, Memory.chance(m, now - 9 * day), 1e-9)
    }
    @Test fun levelFollowsTheAnswers() {
        val words = listOf(4.6, 4.2, 3.9, 3.6, 3.3, 3.0, 2.7, 2.4, 2.1)
        for (true_ in listOf(2.6, 3.3, 4.0)) { val e = Level.estimate(words.map { it to if (it > true_ + .2) Known.KNOWN else if (it < true_ - .2) Known.NEW else Known.HALF }); assertEquals(true_, e, 0.35) }
        assertEquals(Level.START, Level.estimate(emptyList()), 0.1); assertEquals(Known.KNOWN, Level.guess(5.0, 3.4)); assertEquals(Known.NEW, Level.guess(2.0, 3.4))
    }
    @Test fun tenAreTenAndDiffer() {
        val acts = listOf("fall", "burn", "glow", "still", "rush", "dark", "flow"); val all = (0 until 900).map { Candidate("w$it", 1.9 + it % 250 / 100.0, acts[it % 7], listOf("noun", "verb", "adjective")[it % 3], it % 9 == 0) }
        val taken = HashSet<String>(); repeat(80) { d -> val t = Ten.pick(all, 3.4, taken, listOf(all[d]), 10, d.toLong()); assertEquals(10, t.map { it.word }.distinct().size); assertTrue(t.none { it.word in taken }); taken += t.map { it.word } }
        val one = Ten.pick(all, 3.4, emptySet(), all.take(9), 10, 5); assertEquals(4, one.take(4).count { it in all.take(4) }); assertTrue(one.groupBy { it.act }.values.all { it.size <= 3 })
        assertEquals(3, Ten.pick(all.take(3), 3.4, emptySet(), emptyList(), 10, 1).size)
    }
    @Test fun hearing() {
        for ((w, h) in listOf("ephemeral" to "Ephemeral.", "fathom" to "fathom", "resilient" to "it is resilient", "psychology" to "psychology", "wane" to "wain", "knack" to "nack", "serene" to "sereen", "quay" to "quay", "ajar" to "a jar")) assertTrue("$w $h ${Heard.compare(w, h).share}", Heard.compare(w, h).good)
        for ((w, h) in listOf("ephemeral" to "a funeral", "fathom" to "phantom menace", "plummet" to "summit", "wane" to "rain", "serene" to "", "candid" to "can did it", "dread" to "bread", "lull" to "hello")) { val r = Heard.compare(w, h); if (w != "candid") assertFalse("$w $h ${r.share}", r.good) }
        val r = Heard.compare("plummet", "plum"); assertTrue(r.letters.take(4).all { it }); assertFalse(r.letters.last()); val v = Coach.judge("plummet", "plum·met", "PLUM-it", r, false, 1); assertEquals(1, v.weak); assertTrue(v.more, "the end, “it”" in v.more); assertTrue(v.again); assertEquals(Rate.SPOT, Coach.judge("plummet", "plum·met", "PLUM-it", Heard.compare("plummet", "Plummet."), false, 1).rate); assertEquals(Rate.GOOD, Coach.judge("plummet", "plum·met", "PLUM-it", Heard.compare("plummet", "summit"), true, 1).rate); assertEquals(Rate.NOTHING, Coach.judge("plummet", "plummet", "", Heard.compare("plummet", ""), false, 1).rate); assertFalse(Coach.judge("plummet", "plum·met", "PLUM-it", Heard.compare("plummet", "hello"), false, 3).again); assertEquals(listOf(0..3, 4..6), Coach.parts("plummet", "plum·met")); assertEquals(listOf(0..6), Coach.parts("plummet", "pl·met"))
    }
    @Test fun momentsStayInsideTheDay() {
        val quiet = List(24) { 0 }; val r = Rhythm(times = 5); val p = Moments.plan(r, quiet, 0); assertEquals(5, p.size); assertEquals(p.sorted(), p); assertTrue(p.all { it in r.wake..r.sleep })
        assertTrue(Moments.plan(r, quiet, 7).size < 5); assertEquals(1, Moments.plan(r, quiet, 40).size); assertTrue(Moments.plan(r.copy(on = false), quiet, 0).isEmpty())
        val night = Moments.plan(Rhythm(wake = 20 * 60, sleep = 4 * 60), quiet, 0); assertTrue(night.all { it >= 20 * 60 || it <= 4 * 60 })
        assertEquals(180, Moments.turn(Rhythm())); val nurse = Rhythm(wake = 18 * 60, sleep = 9 * 60); assertEquals(13 * 60 + 30, Moments.turn(nurse)); assertEquals(180, Moments.turn(Rhythm(wake = 6 * 60, sleep = 2 * 60)))
        val shift = Moments.plan(nurse, quiet, 0); assertEquals(8, shift.size); val turn = Moments.turn(nurse); assertEquals(7, Moments.ahead(shift, 17 * 60, turn)); val late = Moments.ahead(shift, 30, turn); assertTrue("$late", late in 2..5); assertTrue(Moments.ahead(shift, 20 * 60, turn) > late); assertEquals(0, Moments.ahead(shift, 8 * 60 + 50, turn))
        val hours = quiet.toMutableList().also { it[12] = 30 }; assertTrue(Moments.plan(r, hours, 0).any { it / 60 == 12 })
    }
    @Test fun releasesFromElsewhereAreRefused() {
        val from = "https://github.com/vikramma27/tenfold/releases/"; fun t(url: String, code: Int = 2, sum: String = "a".repeat(64)) = """{"code":$code,"name":"1.1.0","size":5000,"sha256":"$sum","url":"$url","news":{"en":["x"]}}"""
        assertNotNull(Releases.read(t(from + "download/v1.1.0/tenfold.apk"), from)); assertNull(Releases.read(t("https://evil.example/tenfold.apk"), from)); assertNull(Releases.read(t(from + "../../x.apk"), from)); assertNull(Releases.read(t(from + "a.apk", sum = "zz"), from)); assertNull(Releases.read("<html>", from))
        val r = Releases.read(t(from + "a.apk"), from)!!; assertEquals(Releases.Fit.NEW, Releases.fit(r, 1, 34)); assertEquals(Releases.Fit.SAME, Releases.fit(r, 2, 34)); assertEquals(Releases.Fit.PHONE_TOO_OLD, Releases.fit(r, 1, 26))
    }
}
