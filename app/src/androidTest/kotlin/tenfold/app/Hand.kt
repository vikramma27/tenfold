package tenfold.app

import android.content.Intent
import android.graphics.Bitmap
import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import java.io.File
import java.util.regex.Pattern

/** Finger and eye of the tests. */
object Hand {
    val i = InstrumentationRegistry.getInstrumentation(); val d: UiDevice = UiDevice.getInstance(i); val app get() = i.targetContext.applicationContext as App; private val dir by lazy { File(i.targetContext.getExternalFilesDir(null), "shots").apply { mkdirs() } }
    init { Configurator.getInstance().run { waitForIdleTimeout = 0; waitForSelectorTimeout = 0; actionAcknowledgmentTimeout = 200 } }
    fun say(s: String) { Log.e("Journey", s) }
    fun shot(n: String) { runCatching { val b = i.uiAutomation.takeScreenshot(); File(dir, "$n.jpg").outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 88, it) } }.onFailure { say("no picture $n: $it") } }
    fun by(w: String): BySelector = By.text(w); private fun find(w: String) = d.findObject(By.text(w)) ?: d.findObject(By.desc(w))
    fun on(w: String) = find(w) != null; fun has(w: String) = d.hasObject(By.textContains(w)) || d.hasObject(By.descContains(w))
    fun see(w: String, s: Int = 20) { val end = System.currentTimeMillis() + s * 1000; while (System.currentTimeMillis() < end) { if (has(w)) return; Thread.sleep(200) }; shot("missing"); fail("never saw “$w”. On screen: ${all()}") }
    fun gone(w: String, s: Int = 15) { val end = System.currentTimeMillis() + s * 1000; while (has(w)) { if (System.currentTimeMillis() > end) { shot("missing"); fail("“$w” does not go away. On screen: ${all()}") }; Thread.sleep(200) } }
    fun all() = d.findObjects(By.pkg(Pattern.compile(".*tenfold.*"))).mapNotNull { runCatching { it.text ?: it.contentDescription }.getOrNull() }.filter { it.isNotBlank() }.distinct().joinToString(" | ").take(1500)
    fun touch(w: String, s: Int = 20, scroll: Boolean = false) { val end = System.currentTimeMillis() + s * 1000; var n = 0; while (System.currentTimeMillis() < end) { try { find(w)?.let { it.click(); say("touched $w"); Thread.sleep(700); return } } catch (_: StaleObjectException) {}; if (scroll) { val up = n++ < 14; d.swipe(d.displayWidth / 2, d.displayHeight * (if (up) 60 else 35) / 100, d.displayWidth / 2, d.displayHeight * (if (up) 35 else 60) / 100, 18) }; Thread.sleep(250) }; shot("missing"); say("windows: " + i.uiAutomation.windows.map { "${it.title} ${it.root?.packageName} ${it.root?.childCount}" }); fail("nothing to touch: “$w”. On screen: ${all()}") }
    fun down(n: Int = 1) = repeat(n) { d.swipe(d.displayWidth / 2, d.displayHeight * 75 / 100, d.displayWidth / 2, d.displayHeight * 28 / 100, 25); Thread.sleep(500) }
    /** How long the pictures of the last seconds took. */
    fun pace(n: String, s: Long = 5000) { d.executeShellCommand("dumpsys gfxinfo ${app.packageName} reset"); var cpu = 0L; var wall = 0L; i.runOnMainSync { cpu = android.os.SystemClock.currentThreadTimeMillis(); wall = android.os.SystemClock.uptimeMillis() }; Thread.sleep(s); i.runOnMainSync { cpu = android.os.SystemClock.currentThreadTimeMillis() - cpu; wall = android.os.SystemClock.uptimeMillis() - wall }; say("main thread busy $n: ${cpu * 100 / wall} % of $wall ms"); print(n) }
    private fun print(n: String) = say("pace $n: " + d.executeShellCommand("dumpsys gfxinfo ${app.packageName}").lines().filter { Regex("Total frames|Janky frames:|50th|90th|Number (Slow|Missed|High)").containsMatchIn(it) }.joinToString(" ") { it.trim() })
    fun open(f: Intent.() -> Unit = {}) { i.targetContext.startActivity(Intent(i.targetContext, Main::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).apply(f)); Thread.sleep(1500) }
    fun ready() = runBlocking { assertTrue("the dictionary does not open: ${app.trouble.value}", app.ready()) }
    fun known() { ready(); app.diary.taste { it.copy(ready = true, level = 3.6) }; app.packs.look() }
    fun word(w: String) = open { putExtra("word", w); action = "t$w${System.nanoTime()}" }
}
