package tenfold.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.*
import androidx.activity.compose.setContent
import tenfold.app.ui.*

class Main : ComponentActivity() { private val nav = Nav()
    override fun onCreate(s: Bundle?) { enableEdgeToEdge(SystemBarStyle.dark(0), SystemBarStyle.dark(0)); super.onCreate(s); if (s == null) come(intent); setContent { Stage(app, nav) } }
    override fun onNewIntent(i: Intent) { super.onNewIntent(i); setIntent(i); come(i) }
    /** From a message, the home screen, or another app. */
    private fun come(i: Intent) { when { i.getStringExtra("tell") == "update" -> nav.go(Page.News); i.getStringExtra("tell") == "voices" -> nav.go(Page.Voices); i.getBooleanExtra("show", false) -> nav.go(Page.Show()); else -> i.getStringExtra("word")?.let { nav.go(Page.Word(it)) } } }
}
