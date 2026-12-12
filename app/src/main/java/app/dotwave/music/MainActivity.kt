package app.dotwave.music

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.dotwave.music.ui.DotwaveRoot
import app.dotwave.music.ui.MainViewModel
import app.dotwave.music.ui.theme.DotwaveTheme

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settings by vm.settings.collectAsStateWithLifecycle()
            DotwaveTheme(settings.theme) { DotwaveRoot(vm) }
        }
        if (savedInstanceState == null) handleShare(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShare(intent)
    }

    /** "Share → Dotwave" from a browser or another app: look up the shared link. */
    private fun handleShare(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND || intent.type?.startsWith("text/") != true) return
        val text = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty()
        if (text.isNotEmpty()) vm.onSharedText(text)
    }

    override fun onResume() {
        super.onResume()
        // Pick up songs added to the phone while Dotwave was in the background.
        if (vm.settings.value.phoneMusic) vm.refreshPhone()
        // Look for a new version whenever Dotwave is opened or brought back (at most every 10 minutes).
        (application as DotwaveApp).updater.check()
    }
}
