package app.dotwave.music.widget

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import app.dotwave.music.DotwaveApp
import app.dotwave.music.MainActivity
import app.dotwave.music.playback.PlaybackService
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.launch

/** Handles taps on the home-screen widget by talking to the playback service. */
class WidgetActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val app = context.applicationContext as DotwaveApp
        if (action == GLYPH) {
            val pending = goAsync()
            app.scope.launch {
                app.settings.setGlyph(!app.settingsState.value.glyphSync)
                kotlinx.coroutines.delay(150)
                NowPlayingWidget.updateAll(context)
                pending.finish()
            }
            return
        }
        val state = WidgetState.load(context)
        if (state.title == null && action == PLAY) {
            context.startActivity(Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        }
        val pending = goAsync()
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener({
            val c = runCatching { future.get() }.getOrNull()
            if (c != null && c.mediaItemCount == 0 && action != SLEEP) {
                // Queue was lost (app closed): open Dotwave so the user can pick music.
                c.release(); pending.finish()
                context.startActivity(Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } else if (c != null) {
                when (action) {
                    PLAY -> if (c.isPlaying) c.pause() else { if (c.playbackState == Player.STATE_IDLE) c.prepare(); c.play() }
                    NEXT -> c.seekToNext()
                    PREV -> c.seekToPrevious()
                    SHUFFLE -> c.shuffleModeEnabled = !c.shuffleModeEnabled
                    REPEAT -> c.repeatMode = if (c.repeatMode == Player.REPEAT_MODE_OFF) Player.REPEAT_MODE_ALL else Player.REPEAT_MODE_OFF
                    SLEEP -> c.sendCustomCommand(SessionCommand(PlaybackService.CMD_SLEEP_TOGGLE, Bundle.EMPTY), Bundle.EMPTY)
                }
                // Give the service a moment to apply the change before letting go.
                android.os.Handler(context.mainLooper).postDelayed({ c.release(); pending.finish() }, 400)
            } else pending.finish()
        }, MoreExecutors.directExecutor())
    }

    companion object {
        const val PLAY = "dotwave.widget.PLAY"
        const val NEXT = "dotwave.widget.NEXT"
        const val PREV = "dotwave.widget.PREV"
        const val SHUFFLE = "dotwave.widget.SHUFFLE"
        const val REPEAT = "dotwave.widget.REPEAT"
        const val SLEEP = "dotwave.widget.SLEEP"
        const val GLYPH = "dotwave.widget.GLYPH"
    }
}
