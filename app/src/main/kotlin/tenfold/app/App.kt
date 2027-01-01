package tenfold.app

import android.app.Application
import android.content.Context
import androidx.lifecycle.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.File

class App : Application() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate); val started = MutableStateFlow(false); /** Why the app could not come up. */ val trouble = MutableStateFlow("")
    val diary by lazy { Diary(this) }; val words by lazy { Words(this) }; val days by lazy { Days(this) }; val packs by lazy { Packs(this) }; val sounds by lazy { Sounds(this) }; val ear by lazy { Ear(this) }; val cues by lazy { Cues(this) }; val reel by lazy { Reel(this) }; val updates by lazy { Updater(this) }
    var visible = false; private set; private var later: Job? = null
    override fun onCreate() { super.onCreate(); updates.start(); scope.launch { begin() }
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver { override fun onStart(owner: LifecycleOwner) { visible = true; scope.launch { if (ready()) cues.came() } }; override fun onStop(owner: LifecycleOwner) { visible = false; scope.launch { if (ready()) { cues.left(); Poster.widgets(this@App) } } } }) }
    suspend fun begin() { trouble.value = ""; try { withContext(Dispatchers.IO) { diary.open(); words.open(); packs.look(); ear.look() }; started.value = true; cues.plan(); withContext(Dispatchers.IO) { words.index; words.scale } } catch (e: CancellationException) { throw e } catch (e: Exception) { android.util.Log.e("Tenfold", "begin", e); trouble.value = if (noBackupFilesDir.usableSpace < 400_000_000) "The dictionary needs about 300 MB of room on the phone, and there is not enough." else "The dictionary could not be opened. Please try again." } }
    /** Waits until everything is open; for receivers that wake a sleeping app. */
    suspend fun ready() = withTimeoutOrNull(60_000) { while (!started.value && trouble.value.isEmpty()) delay(40); started.value } == true
    /** Something was learnt: the picture on the home screen follows a little later. */
    fun changed() { later?.cancel(); later = scope.launch { delay(1200); Poster.widgets(this@App) } }
    /** The last three copies stay on the phone, for the worst case. */
    fun keepCopy() { val d = File(filesDir, "copies"); d.mkdirs(); File(d, "${System.currentTimeMillis()}.json").writeText(diary.copy()); d.listFiles()?.sortedByDescending { it.name }?.drop(3)?.forEach { it.delete() } }
}
val Context.app get() = applicationContext as App
