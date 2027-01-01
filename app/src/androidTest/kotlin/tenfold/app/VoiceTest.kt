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
        runBlocking(Dispatchers.Default) { val v = IndianVoice(a.packs.dir(Pack.ENGLISH), 2); var good = 0; var kind = 0; var fools = 0; val l = listOf("frugal", "debris", "reluctant", "havoc", "cumbersome", "scrutinize", "candid", "resilient"); for (w in l) { val x = v.speak(w, "female", .96f) { false }; val y = FloatArray((x.size.toLong() * 16000 / v.rate).toInt()) { i -> val p = i.toDouble() * v.rate / 16000; val k = p.toInt().coerceAtMost(x.size - 2); (x[k] + (x[k + 1] - x[k]) * (p - k)).toFloat() }; val s = System.currentTimeMillis(); val h = a.ear.understand(y); val r = Heard.compare(w, h); val hint = Heard.compare(w, a.ear.understand(y, w)).share; val other = l[(l.indexOf(w) + 3) % l.size]; val lie = a.ear.understand(y, other); val fooled = Heard.compare(other, lie).share >= .9; Hand.say("said $w, heard “$h”, ${"%.2f".format(r.share)}, waiting for it ${"%.2f".format(hint)}, waiting for $other “$lie”${if (fooled) " FOOLED" else ""}, ${System.currentTimeMillis() - s} ms"); if (fooled) fools++; if (r.good || hint >= .9) kind++; if (r.good) good++; assertTrue("$w is not told from nonsense", Heard.compare("bicycle", h).share < .6) }; Hand.say("$good right without help, $kind with, $fools fooled"); assertTrue("only $good of ${l.size}", good >= 5); assertTrue("believes what it wants to hear: $fools", fools <= 1)
            // The whole talk, with a voice in place of the microphone.
            Hand.i.uiAutomation.grantRuntimePermission(a.packageName, android.Manifest.permission.RECORD_AUDIO); fun wave(w: String): FloatArray { val x = v.speak(w, "female", .96f) { false }; return FloatArray((x.size.toLong() * 16000 / v.rate).toInt()) { i -> x[(i.toLong() * v.rate / 16000).toInt().coerceAtMost(x.size - 1)] } }; val right = wave("resilient"); val wrong = wave("frugal"); var turn = 0; a.ear.fake = { if (turn++ == 0) wrong else right }; v.close()
            try { Hand.word("resilient"); Hand.touch("Say it yourself"); Hand.see("Your turn"); Hand.shot("81-listening"); Hand.see("Not yet.", 60); Hand.shot("82-not-yet"); Hand.see("Spot on", 90); Thread.sleep(700); Hand.shot("83-spot-on"); assertTrue(Hand.has("There it is. Spot on!")); Hand.d.pressBack(); Thread.sleep(800)
                a.ear.fake = { null }; Hand.word("frugal"); Hand.touch("Say it yourself"); Hand.see("I did not hear you.", 30); Hand.shot("84-silence"); Hand.d.pressBack(); Thread.sleep(900) } finally { a.ear.fake = null } }
        Hand.touch("Settings"); Hand.touch("Voices and speaking", scroll = true); Thread.sleep(900); Hand.shot("80-voices-here"); a.packs.remove(Pack.ENGLISH); Thread.sleep(1500); assertFalse(a.packs.has(Pack.ENGLISH)); assertFalse(a.packs.dir(Pack.ENGLISH).exists()) } }
