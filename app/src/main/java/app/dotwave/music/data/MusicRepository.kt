package app.dotwave.music.data

import app.dotwave.music.data.db.DotwaveDb
import app.dotwave.music.data.db.HistoryEntry
import app.dotwave.music.data.db.Playlist
import app.dotwave.music.data.db.PlaylistSummary
import app.dotwave.music.data.db.SavedTrack
import app.dotwave.music.data.local.LocalMusic
import app.dotwave.music.data.online.Audius
import app.dotwave.music.data.online.Http
import app.dotwave.music.data.online.Jamendo
import app.dotwave.music.model.Track
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map

class MusicRepository(
    private val db: DotwaveDb,
    private val local: LocalMusic,
    private val audius: Audius,
    private val jamendo: Jamendo,
) {
    private val _phone = MutableStateFlow<List<Track>>(emptyList())
    val phoneTracks: StateFlow<List<Track>> = _phone

    val downloads: Flow<List<Track>> = db.saved().downloads().map { l -> l.map { it.toTrack() } }
    val liked: Flow<List<Track>> = db.saved().liked().map { l -> l.map { it.toTrack() } }
    val likedIds: Flow<Set<String>> = db.saved().likedIds().map { it.toSet() }
    val recent: Flow<List<Track>> = db.history().recent().map { l ->
        l.mapNotNull { runCatching { Http.json.decodeFromString<Track>(it.trackJson) }.getOrNull() }.distinctBy { it.id }
    }

    suspend fun refreshPhone() { _phone.value = local.scan() }

    suspend fun trending(useAudius: Boolean, useJamendo: Boolean, genre: String? = null): List<Track> = coroutineScope {
        val a = async { if (useAudius) runCatching { audius.trending(genre) }.getOrDefault(emptyList()) else emptyList() }
        val j = async { if (useJamendo && genre == null) runCatching { jamendo.popular() }.getOrDefault(emptyList()) else emptyList() }
        interleave(a.await(), j.await()).distinctBy { it.id }
    }

    suspend fun searchOnline(q: String, useAudius: Boolean, useJamendo: Boolean): List<Track> = coroutineScope {
        val a = async { if (useAudius) runCatching { audius.search(q) }.getOrDefault(emptyList()) else emptyList() }
        val j = async { if (useJamendo) runCatching { jamendo.search(q) }.getOrDefault(emptyList()) else emptyList() }
        interleave(a.await(), j.await()).distinctBy { it.id }
    }

    fun searchOffline(q: String, phone: List<Track>, saved: List<Track>): List<Track> {
        val s = q.trim().lowercase()
        if (s.isEmpty()) return emptyList()
        return (saved + phone).distinctBy { it.id }.filter {
            it.title.lowercase().contains(s) || it.artist.lowercase().contains(s) || it.album.lowercase().contains(s)
        }
    }

    suspend fun toggleLike(track: Track) {
        val dao = db.saved()
        val cur = dao.get(track.id)
        when {
            cur == null -> dao.upsert(SavedTrack.from(track, liked = true, localPath = null))
            cur.liked && cur.localPath == null -> dao.delete(track.id)
            else -> dao.upsert(cur.copy(liked = !cur.liked, likedAt = System.currentTimeMillis()))
        }
    }

    /** Swap in the offline file if we have one, so saved songs never use data. */
    suspend fun resolve(track: Track): Track {
        if (track.localPath != null) return track
        val s = db.saved().get(track.id)
        return if (s?.localPath != null && java.io.File(s.localPath).exists()) track.copy(localPath = s.localPath) else track
    }

    suspend fun recordPlay(track: Track) {
        db.history().add(
            HistoryEntry(track.id, track.title, track.artist, track.artworkUrl, System.currentTimeMillis(), Http.json.encodeToString(Track.serializer(), track))
        )
        db.history().trim()
    }

    // ---- Playlists ----
    val playlists: Flow<List<PlaylistSummary>> = db.playlists().all()
    fun playlist(id: Long): Flow<Playlist?> = db.playlists().observe(id)
    fun playlistTracks(id: Long): Flow<List<Track>> = db.playlists().tracks(id).map { l -> l.mapNotNull { decode(it.trackJson) } }

    suspend fun createPlaylist(name: String, tracks: List<Track> = emptyList()): Long {
        val now = System.currentTimeMillis()
        val id = db.playlists().insert(Playlist(name = name.trim().ifBlank { "New playlist" }, createdAt = now, updatedAt = now))
        if (tracks.isNotEmpty()) addToPlaylist(id, tracks)
        return id
    }
    suspend fun renamePlaylist(id: Long, name: String) { if (name.isNotBlank()) db.playlists().rename(id, name.trim()) }
    suspend fun deletePlaylist(id: Long) = db.playlists().delete(id)

    /** Adds songs not already in the playlist. Returns how many were added. */
    suspend fun addToPlaylist(id: Long, tracks: List<Track>): Int {
        val now = entries(id)
        val have = now.map { it.first }.toHashSet()
        val add = tracks.filter { have.add(it.id) }.map { it.id to encode(it) }
        if (add.isNotEmpty()) db.playlists().setTracks(id, now + add)
        return add.size
    }
    suspend fun removeFromPlaylist(id: Long, index: Int) {
        val now = entries(id).toMutableList()
        if (index in now.indices) { now.removeAt(index); db.playlists().setTracks(id, now) }
    }
    suspend fun movePlaylistTrack(id: Long, from: Int, to: Int) {
        val now = entries(id).toMutableList()
        if (from in now.indices && to in now.indices && from != to) { now.add(to, now.removeAt(from)); db.playlists().setTracks(id, now) }
    }
    private suspend fun entries(id: Long) = db.playlists().tracksNow(id).map { it.trackId to it.trackJson }
    // Saved without a download path: a song deleted later still plays from its source.
    private fun encode(t: Track) = Http.json.encodeToString(Track.serializer(), t.copy(localPath = null))
    private fun decode(json: String) = runCatching { Http.json.decodeFromString<Track>(json) }.getOrNull()

    /** Removes one song from Recently played. Returns what was removed, for undo. */
    suspend fun removeRecent(id: String): List<HistoryEntry> =
        listOfNotNull(db.history().get(id)).also { db.history().delete(id) }

    /** Empties Recently played. Returns what was removed, for undo. */
    suspend fun clearRecent(): List<HistoryEntry> = db.history().all().also { db.history().clear() }

    suspend fun restoreRecent(entries: List<HistoryEntry>) { if (entries.isNotEmpty()) db.history().addAll(entries) }

    private fun <T> interleave(a: List<T>, b: List<T>): List<T> {
        val out = ArrayList<T>(a.size + b.size)
        for (i in 0 until maxOf(a.size, b.size)) { a.getOrNull(i)?.let(out::add); b.getOrNull(i)?.let(out::add) }
        return out
    }
}
