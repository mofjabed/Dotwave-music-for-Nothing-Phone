package app.dotwave.music.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView

/**
 * Short vibrations for the player. Uses the view's haptic feedback, so the phone's own
 * "Touch feedback" setting turns them off too.
 */
class Haptics(private val view: View) {
    /** A light tap: play/pause, skip, like. */
    fun tap() = perform(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY)
    /** The faintest tick: passing a dot while dragging the seek bar. */
    fun tick() = perform(HapticFeedbackConstants.CLOCK_TICK)
    /** A firmer bump: a swipe that changed the song. */
    fun bump() = perform(HapticFeedbackConstants.LONG_PRESS)

    private fun perform(type: Int) { view.performHapticFeedback(type) }
}

@Composable
fun rememberHaptics(): Haptics {
    val view = LocalView.current
    return remember(view) { Haptics(view) }
}
