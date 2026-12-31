package tenfold.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import tenfold.core.Heard
import tenfold.voice.IndianVoice

/** The downloads as they are in the world: the app's own voice says a word, and the app's own ear has to hear it. */
@RunWith(AndroidJUnit4::class) class VoiceTest { private val a get() = Hand.app
    private fun get(p: Pack) { a.packs.get(p); val end = System.currentTimeMillis() + 8 * 60_000; while (System.currentTimeMillis() < end) { when (val s = a.packs.states.getValue(p).value) { Packs.State.Here -> return; is Packs.State.Failed -> fail("$p: ${s.why}"); else -> Thread.sleep(500) } }; fail("$p never came") }
    @Test fun speaksAndHears() { Hand.known(); Hand.open(); val t = System.currentTimeMillis(); get(Pack.EAR); get(Pack.ENGLISH); Hand.say("both here after ${System.currentTimeMillis() - t} ms"); assertTrue(a.ear.ready.value); val need = a.packs.need(Pack.TAMIL); assertTrue("the shared part is loaded twice: $need", need < 60_000_000)
        runBlocking(Dispatchers.Default) { val v = IndianVoice(a.packs.dir(Pack.ENGLISH), 2); var good = 0; val l = listOf("frugal", "debris", "reluctant", "havoc", "cumbersome", "scrutinize", "candid", "resilient"); for (w in l) { val x = v.speak(w, "female", .96f) { false }; val y = FloatArray((x.size.toLong() * 16000 / v.rate).toInt()) { i -> val p = i.toDouble() * v.rate / 16000; val k = p.toInt().coerceAtMost(x.size - 2); (x[k] + (x[k + 1] - x[k]) * (p - k)).toFloat() }; val s = System.currentTimeMillis(); val h = a.ear.understand(y); val r = Heard.compare(w, h); Hand.say("said $w, heard “$h”, ${"%.2f".format(r.share)}, ${System.currentTimeMillis() - s} ms"); if (r.good) good++; assertTrue("$w is not told from nonsense", Heard.compare("bicycle", h).share < .6) }; v.close(); assertTrue("only $good of ${l.size}", good >= 5) }
        Hand.touch("Settings"); Hand.touch("Voices and speaking", scroll = true); Thread.sleep(900); Hand.shot("80-voices-here"); a.packs.remove(Pack.ENGLISH); Thread.sleep(1500); assertFalse(a.packs.has(Pack.ENGLISH)); assertFalse(a.packs.dir(Pack.ENGLISH).exists()) } }
