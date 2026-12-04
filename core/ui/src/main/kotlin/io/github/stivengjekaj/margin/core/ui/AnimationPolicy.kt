package io.github.stivengjekaj.margin.core.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState

/** When an animated background moves. In all other cases it shows its first frame. */
object AnimationPolicy {
    /**
     * True when the background can move: the app is on the screen, battery saver is off,
     * and the user did not turn off animations in the system settings.
     */
    fun shouldAnimate(resumed: Boolean, powerSave: Boolean, animatorScale: Float): Boolean = resumed && !powerSave && animatorScale > 0f
}

/** Follows the conditions of [AnimationPolicy] and gives true when an animation can run now. */
@Composable
fun rememberCanAnimate(): Boolean {
    val context = LocalContext.current
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val resumed = lifecycle.isAtLeast(Lifecycle.State.RESUMED)
    var powerSave by remember { mutableStateOf(isPowerSave(context)) }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                powerSave = isPowerSave(c)
            }
        }
        ContextCompat.registerReceiver(context, receiver, IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { context.unregisterReceiver(receiver) }
    }
    // The user can change the animation setting only outside the app, so a read on each resume is enough.
    val scale = remember(resumed) { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) }
    return AnimationPolicy.shouldAnimate(resumed, powerSave, scale)
}

private fun isPowerSave(context: Context): Boolean = context.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true
