package io.github.stivengjekaj.margin

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import dagger.hilt.android.AndroidEntryPoint
import io.github.stivengjekaj.margin.core.data.reminders.ReminderReceiver
import io.github.stivengjekaj.margin.ui.MarginRoot
import io.github.stivengjekaj.margin.ui.OpenRequest

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    /** A note to open, for example from a reminder notification. */
    private val openRequest = mutableStateOf<OpenRequest?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) readOpenRequest(intent)
        setContent { MarginRoot(openRequest = openRequest.value, onOpenHandled = { openRequest.value = null }) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readOpenRequest(intent)
    }

    private fun readOpenRequest(intent: Intent?) {
        val path = intent?.getStringExtra(ReminderReceiver.EXTRA_OPEN_PATH) ?: return
        openRequest.value = OpenRequest(path, intent.getIntExtra(ReminderReceiver.EXTRA_OPEN_OFFSET, -1))
    }
}
