package app.dotwave.music

import android.app.Application
import app.dotwave.music.data.Downloads
import app.dotwave.music.data.MusicRepository
import app.dotwave.music.data.SettingsStore
import app.dotwave.music.data.db.DotwaveDb
import app.dotwave.music.data.local.LocalMusic
import app.dotwave.music.data.online.Audius
import app.dotwave.music.data.online.Jamendo
import app.dotwave.music.data.online.LyricsApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import app.dotwave.music.data.AppSettings

/** Tiny service locator: one instance of each dependency for the whole app. */
class DotwaveApp : Application() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    lateinit var settings: SettingsStore; private set
    lateinit var db: DotwaveDb; private set
    lateinit var repo: MusicRepository; private set
    lateinit var downloads: Downloads; private set
    lateinit var lyrics: LyricsApi; private set
    lateinit var links: app.dotwave.music.data.online.LinkResolver; private set
    lateinit var updater: app.dotwave.music.data.Updater; private set
    lateinit var settingsState: kotlinx.coroutines.flow.StateFlow<AppSettings>; private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        settings = SettingsStore(this)
        settingsState = settings.settings.stateIn(scope, SharingStarted.Eagerly, AppSettings())
        db = DotwaveDb.create(this)
        val audius = Audius()
        val jamendo = Jamendo({ settingsState.value.jamendoClientId }, { settingsState.value.quality == app.dotwave.music.data.StreamQuality.DATA_SAVER })
        repo = MusicRepository(db, LocalMusic(this), audius, jamendo)
        links = app.dotwave.music.data.online.LinkResolver(audius, jamendo)
        downloads = Downloads(this, db.saved(), scope)
        lyrics = LyricsApi()
        updater = app.dotwave.music.data.Updater(this, scope)
    }

    companion object {
        lateinit var instance: DotwaveApp; private set
    }
}
