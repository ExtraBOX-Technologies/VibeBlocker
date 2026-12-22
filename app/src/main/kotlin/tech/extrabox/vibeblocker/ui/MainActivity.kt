package tech.extrabox.vibeblocker.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import tech.extrabox.vibeblocker.VibeBlockerApp

/** The app's one window: the calls, the list and the settings, as tabs. */
class MainActivity : ComponentActivity() {

    private val model: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        VibeBlockerApp.from(this).blockNotifier.createChannel()
        setContent { VibeTheme { AppRoot(model) } }
    }

    override fun onResume() {
        super.onResume()
        model.onResume()
    }

    override fun onPause() {
        super.onPause()
        model.onPause()
    }
}
