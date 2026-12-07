package app.dotwave.music.playback

import android.app.PendingIntent
import android.content.Intent
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import app.dotwave.music.DotwaveApp
import app.dotwave.music.MainActivity
import app.dotwave.music.R
import app.dotwave.music.data.online.Http
import app.dotwave.music.model.Track
import app.dotwave.music.widget.NowPlayingWidget
import app.dotwave.music.widget.WidgetState
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val app = application as DotwaveApp
        val http = OkHttpDataSource.Factory(Http.client)
        val dataSource = DefaultDataSource.Factory(this, http)
        // Adds the spectrum analyser (for the dot animation) in front of the speaker.
        val renderers = object : androidx.media3.exoplayer.DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: android.content.Context, enableFloatOutput: Boolean, enableAudioTrackPlaybackParams: Boolean,
            ): androidx.media3.exoplayer.audio.AudioSink =
                androidx.media3.exoplayer.audio.DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioProcessors(arrayOf(SpectrumProcessor()))
                    .build()
        }
        val player = ExoPlayer.Builder(this, renderers)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSource))
            .setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(),
                true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()

        val openApp = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        session = MediaSession.Builder(this, player)
            .setSessionActivity(openApp)
            .setCallback(Callback())
            .build()

        setMediaNotificationProvider(
            DefaultMediaNotificationProvider.Builder(this).build().apply { setSmallIcon(R.drawable.ic_stat_dotwave) }
        )

        val s = app.settingsState.value
        AudioFx.attach(player.audioSessionId, s.eqEnabled, s.eqBands)

        SleepTimer.onFire = { player.pause() }
        SleepTimer.onChange = { pushWidget(player) }

        player.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                mediaItem?.let { item -> app.scope.launch { app.repo.recordPlay(Track.fromMediaItem(item)) } }
                pushWidget(player)
            }
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                AudioLevels.setPlaying(isPlaying)
                pushWidget(player)
            }
            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) = pushWidget(player)
            override fun onRepeatModeChanged(repeatMode: Int) = pushWidget(player)
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                val st = app.settingsState.value
                AudioFx.attach(audioSessionId, st.eqEnabled, st.eqBands)
            }
            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                // Skip songs that cannot be played (e.g. online song while offline).
                if (player.hasNextMediaItem()) { player.seekToNextMediaItem(); player.prepare(); player.play() }
            }
        })
        pushWidget(player)
    }

    private fun pushWidget(player: Player) {
        val item = player.currentMediaItem
        WidgetState.save(
            this,
            title = item?.mediaMetadata?.title?.toString(),
            artist = item?.mediaMetadata?.artist?.toString(),
            playing = player.isPlaying,
            shuffle = player.shuffleModeEnabled,
            repeat = player.repeatMode != Player.REPEAT_MODE_OFF,
            offline = item?.let { Track.fromMediaItem(it).isOffline } ?: false,
        )
        NowPlayingWidget.updateAll(this)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        val p = session?.player
        if (p == null || !p.playWhenReady || p.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        // The queue goes away with the service: show "nothing playing" so the widget opens the app.
        WidgetState.save(this, title = null, artist = null, playing = false, shuffle = false, repeat = false, offline = false)
        NowPlayingWidget.updateAll(this)
        SleepTimer.onFire = null
        SleepTimer.onChange = null
        AudioFx.release()
        session?.run { player.release(); release() }
        session = null
        super.onDestroy()
    }

    private inner class Callback : MediaSession.Callback {
        @OptIn(UnstableApi::class)
        override fun onConnect(session: MediaSession, controller: MediaSession.ControllerInfo): MediaSession.ConnectionResult {
            val cmds = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
                .add(SessionCommand(CMD_SLEEP_TOGGLE, Bundle.EMPTY))
                .build()
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session).setAvailableSessionCommands(cmds).build()
        }

        override fun onCustomCommand(
            session: MediaSession, controller: MediaSession.ControllerInfo, customCommand: SessionCommand, args: Bundle,
        ): ListenableFuture<SessionResult> {
            if (customCommand.customAction == CMD_SLEEP_TOGGLE) {
                SleepTimer.toggle((application as DotwaveApp).settingsState.value.sleepMinutes)
                return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
            }
            return super.onCustomCommand(session, controller, customCommand, args)
        }

        // Lets Android Auto / assistants / "resume" re-create items from ids.
        override fun onAddMediaItems(
            mediaSession: MediaSession, controller: MediaSession.ControllerInfo, mediaItems: MutableList<MediaItem>,
        ): ListenableFuture<MutableList<MediaItem>> =
            Futures.immediateFuture(mediaItems.map { if (it.localConfiguration == null) it.buildUpon().setUri(it.requestMetadata.mediaUri).build() else it }.toMutableList())
    }

    companion object {
        const val CMD_SLEEP_TOGGLE = "dotwave.SLEEP_TOGGLE"
    }
}
