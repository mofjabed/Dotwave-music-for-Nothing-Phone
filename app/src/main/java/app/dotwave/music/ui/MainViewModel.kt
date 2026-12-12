package app.dotwave.music.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.dotwave.music.DotwaveApp
import app.dotwave.music.data.AppSettings
import app.dotwave.music.data.DownloadProgress
import app.dotwave.music.data.StreamQuality
import app.dotwave.music.data.ThemeMode
import app.dotwave.music.data.online.LinkResolver
import app.dotwave.music.data.online.LinkResult
import app.dotwave.music.data.online.Lyrics
import app.dotwave.music.model.Track
import app.dotwave.music.playback.AudioFx
import app.dotwave.music.playback.PlayerConnection
import app.dotwave.music.playback.PlayerUi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SearchState(val query: String = "", val offline: List<Track> = emptyList(), val online: List<Track> = emptyList(), val loading: Boolean = false)
data class OnlineState(val tracks: List<Track> = emptyList(), val loading: Boolean = false, val error: String? = null, val genre: String? = null)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as DotwaveApp
    private val repo = app.repo
    val player = PlayerConnection.get(application).also { it.connect() }

    val settings: StateFlow<AppSettings> = app.settingsState
    val playerUi: StateFlow<PlayerUi> = player.ui
    val phone: StateFlow<List<Track>> = repo.phoneTracks
    val downloads: StateFlow<List<Track>> = repo.downloads.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val liked: StateFlow<List<Track>> = repo.liked.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val likedIds: StateFlow<Set<String>> = repo.likedIds.stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())
    val recent: StateFlow<List<Track>> = repo.recent.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val activeDownloads: StateFlow<Map<String, DownloadProgress>> = app.downloads.active

    private val _online = MutableStateFlow(OnlineState())
    val online: StateFlow<OnlineState> = _online
    private val _search = MutableStateFlow(SearchState())
    val search: StateFlow<SearchState> = _search
    private val _lyrics = MutableStateFlow<Pair<String, Lyrics?>?>(null)
    val lyrics: StateFlow<Pair<String, Lyrics?>?> = _lyrics
    private var searchJob: Job? = null
    val update: StateFlow<app.dotwave.music.data.UpdateState> = app.updater.state

    init { app.updater.check() }

    fun checkUpdate() = app.updater.check(force = true)
    fun downloadUpdate(u: app.dotwave.music.data.AppUpdate) = app.updater.download(u)
    fun installUpdate() = app.updater.install()
    fun dismissUpdate() = app.updater.dismiss()

    fun storageBytes() = app.downloads.storageBytes()

    // ---- Playlists ----
    val playlists: StateFlow<List<app.dotwave.music.data.db.PlaylistSummary>> = repo.playlists.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    fun playlist(id: Long) = repo.playlist(id)
    fun playlistTracks(id: Long) = repo.playlistTracks(id)
    private val _toast = MutableStateFlow<String?>(null)
    /** Short confirmation shown at the bottom ("Added to Gym mode"). */
    val toast: StateFlow<String?> = _toast
    private var toastJob: Job? = null
    fun toast(msg: String) {
        _toast.value = msg
        toastJob?.cancel(); toastJob = viewModelScope.launch { delay(2200); _toast.value = null }
    }
    fun createPlaylist(name: String, tracks: List<Track> = emptyList(), onCreated: (Long) -> Unit = {}) = viewModelScope.launch {
        val id = repo.createPlaylist(name, tracks)
        if (tracks.isNotEmpty()) toast("Added to ${name.trim().ifBlank { "New playlist" }}")
        onCreated(id)
    }
    fun renamePlaylist(id: Long, name: String) = viewModelScope.launch { repo.renamePlaylist(id, name) }
    fun deletePlaylist(id: Long) = viewModelScope.launch { repo.deletePlaylist(id) }
    fun addToPlaylist(id: Long, name: String, tracks: List<Track>) = viewModelScope.launch {
        val n = repo.addToPlaylist(id, tracks)
        toast(if (n == 0) "Already in $name" else "Added to $name")
    }
    fun removeFromPlaylist(id: Long, index: Int) = viewModelScope.launch { repo.removeFromPlaylist(id, index) }
    fun movePlaylistTrack(id: Long, from: Int, to: Int) = viewModelScope.launch { repo.movePlaylistTrack(id, from, to) }
    fun playNext(t: Track) { player.playNext(t); toast("Plays next") }
    fun addToQueue(t: Track) { player.addToQueue(t); toast("Added to queue") }

    // Recently played: remove one, clear all, and a short-lived undo.
    private val _recentUndo = MutableStateFlow<String?>(null)
    /** Message for the undo bar ("Removed …"), or null when there is nothing to undo. */
    val recentUndo: StateFlow<String?> = _recentUndo
    private var undoEntries: List<app.dotwave.music.data.db.HistoryEntry> = emptyList()
    private var undoJob: Job? = null

    fun removeRecent(t: Track) = viewModelScope.launch { offerUndo(repo.removeRecent(t.id), "Removed “${t.title}”") }
    fun clearRecent() = viewModelScope.launch { offerUndo(repo.clearRecent(), "Recently played cleared") }
    fun undoRecent() {
        val e = undoEntries
        undoEntries = emptyList(); undoJob?.cancel(); _recentUndo.value = null
        viewModelScope.launch { repo.restoreRecent(e) }
    }

    private fun offerUndo(removed: List<app.dotwave.music.data.db.HistoryEntry>, message: String) {
        if (removed.isEmpty()) return
        // A second removal while the bar is up adds to what one tap on Undo brings back.
        undoEntries = if (_recentUndo.value != null) undoEntries + removed else removed
        _recentUndo.value = message
        undoJob?.cancel()
        undoJob = viewModelScope.launch { delay(5000); _recentUndo.value = null; undoEntries = emptyList() }
    }

    fun refreshPhone() = viewModelScope.launch { repo.refreshPhone() }

    fun loadOnline(genre: String? = _online.value.genre, force: Boolean = false) {
        val s = settings.value
        if (!s.freeMusic || s.offlineMode) return
        if (!force && _online.value.tracks.isNotEmpty() && genre == _online.value.genre) return
        _online.value = _online.value.copy(loading = true, error = null, genre = genre)
        viewModelScope.launch {
            val list = repo.trending(s.audius, s.jamendo && s.jamendoClientId.isNotBlank(), genre)
            _online.value = OnlineState(list, false, if (list.isEmpty()) "Couldn't reach the free catalogues. Check your internet." else null, genre)
        }
    }

    fun search(q: String) {
        _search.value = _search.value.copy(query = q)
        searchJob?.cancel()
        if (q.isBlank()) { _search.value = SearchState(); return }
        if (LinkResolver.looksLikeLink(q)) { _search.value = SearchState(query = q); return }
        searchJob = viewModelScope.launch {
            delay(300)
            val off = repo.searchOffline(q, phone.value, downloads.value + liked.value)
            _search.value = _search.value.copy(offline = off, loading = true)
            val s = settings.value
            val on = if (s.freeMusic && !s.offlineMode) repo.searchOnline(q, s.audius, s.jamendo && s.jamendoClientId.isNotBlank()) else emptyList()
            _search.value = _search.value.copy(online = on, loading = false)
        }
    }

    fun play(list: List<Track>, start: Int = 0) = player.play(list, start)
    fun shuffle(list: List<Track>) = player.play(list, 0, shuffle = true)
    fun toggleLike(t: Track) = viewModelScope.launch { repo.toggleLike(t) }
    fun download(t: Track) = app.downloads.download(t)

    // ── Paste link ──────────────────────────────────────────────
    /** The link being looked up, and what Dotwave found. Null result = nothing to show. */
    data class LinkState(val text: String = "", val loading: Boolean = false, val result: LinkResult? = null)
    private val _link = MutableStateFlow(LinkState())
    val link: StateFlow<LinkState> = _link
    private var linkJob: Job? = null
    /** Set when a link arrives from another app's Share menu; the UI opens Downloads for it. */
    private val _sharedLink = MutableStateFlow<String?>(null)
    val sharedLink: StateFlow<String?> = _sharedLink

    fun setLinkText(text: String) { _link.value = _link.value.copy(text = text) }
    fun resolveLink(text: String = _link.value.text) {
        val t = text.trim()
        if (t.isEmpty()) return
        linkJob?.cancel()
        _link.value = LinkState(t, loading = true)
        linkJob = viewModelScope.launch {
            val r = app.links.resolve(t)
            _link.value = _link.value.copy(loading = false, result = r)
        }
    }
    fun closeLink() { linkJob?.cancel(); _link.value = _link.value.copy(loading = false, result = null) }
    fun onSharedText(text: String) { _sharedLink.value = text; resolveLink(text) }
    fun sharedLinkHandled() { _sharedLink.value = null }
    /** Saves the chosen songs; only songs the artist lets you download are passed in. */
    fun downloadLinked(tracks: List<Track>, site: String) {
        val saved = downloads.value.map { it.id }.toSet()
        val todo = tracks.filter { it.downloadable && it.id !in saved && it.id !in activeDownloads.value }
        todo.forEach { app.downloads.download(it) }
        toast(when (todo.size) { 0 -> "Already saved"; 1 -> "Saving “${todo[0].title}”"; else -> "Saving ${todo.size} songs from $site" })
        closeLink()
    }
    fun cancelDownload(id: String) = app.downloads.cancel(id)
    fun removeDownload(t: Track) = viewModelScope.launch { app.downloads.remove(t) }

    fun loadLyrics(t: Track) {
        if (_lyrics.value?.first == t.id) return
        _lyrics.value = t.id to null
        viewModelScope.launch {
            val l = runCatching { app.lyrics.find(t.title, t.artist, t.durationMs) }.getOrNull()
            _lyrics.value = t.id to (l ?: Lyrics(emptyList(), null))
        }
    }

    // Settings
    fun setOnboarded() = viewModelScope.launch { app.settings.setOnboarded(true) }
    fun setTheme(m: ThemeMode) = viewModelScope.launch { app.settings.setTheme(m) }
    fun setOffline(v: Boolean) = viewModelScope.launch { app.settings.setOffline(v) }
    fun setPhoneMusic(v: Boolean) = viewModelScope.launch { app.settings.setPhoneMusic(v) }
    fun setFreeMusic(v: Boolean) = viewModelScope.launch { app.settings.setFreeMusic(v) }
    fun setAudius(v: Boolean) = viewModelScope.launch { app.settings.setAudius(v) }
    fun setJamendo(v: Boolean) = viewModelScope.launch { app.settings.setJamendo(v) }
    fun setJamendoId(v: String) = viewModelScope.launch { app.settings.setJamendoClientId(v); _online.value = OnlineState() }
    fun setSpotify(v: Boolean) = viewModelScope.launch { app.settings.setSpotify(v) }
    fun setQuality(v: StreamQuality) = viewModelScope.launch { app.settings.setQuality(v); _online.value = OnlineState() }
    fun setSleepMinutes(v: Int) = viewModelScope.launch { app.settings.setSleepMinutes(v) }
    fun setGlyph(v: Boolean) = viewModelScope.launch { app.settings.setGlyph(v) }
    fun setSpeed(v: Float) = viewModelScope.launch { app.settings.setSpeed(v) }
    fun setPitch(v: Int) = viewModelScope.launch { app.settings.setPitch(v) }
    fun setUserName(v: String) = viewModelScope.launch { app.settings.setUserName(v) }
    fun saveEq() = viewModelScope.launch {
        val st = AudioFx.state.value
        app.settings.setEq(st.enabled, settings.value.eqPreset, AudioFx.bandsCsv())
    }
    fun saveEqPreset(name: String) = viewModelScope.launch {
        AudioFx.applyPreset(name)
        app.settings.setEq(AudioFx.state.value.enabled, name, AudioFx.bandsCsv())
    }
}
