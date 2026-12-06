package app.dotwave.music.playback

import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import app.dotwave.music.DotwaveApp
import app.dotwave.music.model.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PlayerUi(
    val track: Track? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val shuffle: Boolean = false,
    val repeat: Int = Player.REPEAT_MODE_OFF,
    val queue: List<Track> = emptyList(),
    val index: Int = 0,
    val buffering: Boolean = false,
)

/** UI-side handle to the playback service. One per process. */
class PlayerConnection private constructor(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var controller: MediaController? = null
    private val _ui = MutableStateFlow(PlayerUi())
    val ui: StateFlow<PlayerUi> = _ui
    private var ticker: Job? = null

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = publish()
    }

    fun connect() {
        if (controller != null) return
        scope.launch {
            val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
            val c = runCatching { MediaController.Builder(context, token).buildAsync().await() }.getOrNull() ?: return@launch
            controller = c
            c.addListener(listener)
            publish()
        }
    }

    private fun publish() {
        val c = controller ?: return
        val items = (0 until c.mediaItemCount).map { Track.fromMediaItem(c.getMediaItemAt(it)) }
        _ui.value = PlayerUi(
            track = c.currentMediaItem?.let(Track::fromMediaItem),
            isPlaying = c.isPlaying,
            positionMs = c.currentPosition.coerceAtLeast(0),
            durationMs = c.duration.takeIf { it > 0 } ?: (c.currentMediaItem?.let { Track.fromMediaItem(it).durationMs } ?: 0),
            shuffle = c.shuffleModeEnabled,
            repeat = c.repeatMode,
            queue = items,
            index = c.currentMediaItemIndex,
            buffering = c.playbackState == Player.STATE_BUFFERING,
        )
        if (c.isPlaying && ticker?.isActive != true) {
            ticker = scope.launch { while (isActive) { delay(500); publishPosition() } }
        } else if (!c.isPlaying) ticker?.cancel()
    }

    private fun publishPosition() {
        val c = controller ?: return
        _ui.value = _ui.value.copy(positionMs = c.currentPosition.coerceAtLeast(0), durationMs = c.duration.takeIf { it > 0 } ?: _ui.value.durationMs)
    }

    /** Plays a list. Offline mode skips anything that needs the internet. */
    fun play(tracks: List<Track>, start: Int = 0, shuffle: Boolean = false) {
        scope.launch {
            val app = DotwaveApp.instance
            val offline = app.settingsState.value.offlineMode
            val startId = tracks.getOrNull(start)?.id
            val resolved = tracks.map { app.repo.resolve(it) }.filter { !offline || it.isOffline }
            if (resolved.isEmpty()) return@launch
            val idx = resolved.indexOfFirst { it.id == startId }.coerceAtLeast(0)
            val c = controller ?: run { connect(); delay(600); controller } ?: return@launch
            c.shuffleModeEnabled = shuffle
            c.setMediaItems(resolved.map(Track::toMediaItem), if (shuffle) 0 else idx, 0)
            c.prepare()
            c.play()
        }
    }

    fun playNext(t: Track) = scope.launch {
        val c = controller ?: return@launch
        val r = DotwaveApp.instance.repo.resolve(t)
        if (c.mediaItemCount == 0) { play(listOf(r)); return@launch }
        c.addMediaItem(c.currentMediaItemIndex + 1, r.toMediaItem())
    }

    fun addToQueue(t: Track) = scope.launch {
        val c = controller ?: return@launch
        val r = DotwaveApp.instance.repo.resolve(t)
        if (c.mediaItemCount == 0) play(listOf(r)) else c.addMediaItem(r.toMediaItem())
    }

    fun toggle() { controller?.let { if (it.isPlaying) it.pause() else { if (it.playbackState == Player.STATE_IDLE) it.prepare(); it.play() } } }
    fun next() { controller?.seekToNext() }
    fun previous() { controller?.seekToPrevious() }
    fun seekTo(ms: Long) { controller?.seekTo(ms); publishPosition() }
    fun skipTo(index: Int) { controller?.seekToDefaultPosition(index) }
    fun toggleShuffle() { controller?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled } }
    fun cycleRepeat() {
        controller?.let {
            it.repeatMode = when (it.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
        }
    }
    fun toggleSleep() {
        val c = controller
        if (c != null) c.sendCustomCommand(SessionCommand(PlaybackService.CMD_SLEEP_TOGGLE, Bundle.EMPTY), Bundle.EMPTY)
        else SleepTimer.toggle(DotwaveApp.instance.settingsState.value.sleepMinutes)
    }

    companion object {
        @Volatile private var inst: PlayerConnection? = null
        fun get(context: Context) = inst ?: synchronized(this) {
            inst ?: PlayerConnection(context.applicationContext).also { inst = it }
        }
    }
}
