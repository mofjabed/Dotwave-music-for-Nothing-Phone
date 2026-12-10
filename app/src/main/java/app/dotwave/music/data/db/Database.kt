package app.dotwave.music.data.db

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Index
import androidx.room.Transaction
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import app.dotwave.music.model.Source
import app.dotwave.music.model.Track
import kotlinx.coroutines.flow.Flow

/** A song Dotwave saved for offline, or a liked song (online or offline). */
@Entity(tableName = "saved_tracks")
data class SavedTrack(
    @PrimaryKey val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val artworkUrl: String?,
    val streamUrl: String,
    val source: String,
    val downloadable: Boolean,
    val genre: String,
    val localPath: String?,
    val sizeBytes: Long,
    val liked: Boolean,
    val likedAt: Long,
    val downloadedAt: Long,
) {
    fun toTrack() = Track(
        id = id, title = title, artist = artist, album = album, durationMs = durationMs,
        artworkUrl = artworkUrl, streamUrl = streamUrl,
        source = runCatching { Source.valueOf(source) }.getOrDefault(Source.PHONE),
        downloadable = downloadable, localPath = localPath, genre = genre,
    )

    companion object {
        fun from(t: Track, liked: Boolean = false, localPath: String? = t.localPath, size: Long = 0) = SavedTrack(
            id = t.id, title = t.title, artist = t.artist, album = t.album, durationMs = t.durationMs,
            artworkUrl = t.artworkUrl, streamUrl = t.streamUrl, source = t.source.name,
            downloadable = t.downloadable, genre = t.genre, localPath = localPath, sizeBytes = size,
            liked = liked, likedAt = if (liked) System.currentTimeMillis() else 0,
            downloadedAt = if (localPath != null) System.currentTimeMillis() else 0,
        )
    }
}

@Entity(tableName = "history")
data class HistoryEntry(
    @PrimaryKey val id: String,
    val title: String,
    val artist: String,
    val artworkUrl: String?,
    val playedAt: Long,
    val trackJson: String,
)

@Dao
interface SavedDao {
    @Query("SELECT * FROM saved_tracks WHERE localPath IS NOT NULL ORDER BY downloadedAt DESC")
    fun downloads(): Flow<List<SavedTrack>>

    @Query("SELECT * FROM saved_tracks WHERE liked = 1 ORDER BY likedAt DESC")
    fun liked(): Flow<List<SavedTrack>>

    @Query("SELECT id FROM saved_tracks WHERE liked = 1")
    fun likedIds(): Flow<List<String>>

    @Query("SELECT * FROM saved_tracks WHERE id = :id")
    suspend fun get(id: String): SavedTrack?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(t: SavedTrack)

    @Query("DELETE FROM saved_tracks WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface HistoryDao {
    @Query("SELECT * FROM history ORDER BY playedAt DESC LIMIT :limit")
    fun recent(limit: Int = 30): Flow<List<HistoryEntry>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun add(e: HistoryEntry)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addAll(e: List<HistoryEntry>)

    @Query("SELECT * FROM history WHERE id = :id")
    suspend fun get(id: String): HistoryEntry?

    @Query("SELECT * FROM history")
    suspend fun all(): List<HistoryEntry>

    @Query("DELETE FROM history WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM history")
    suspend fun clear()

    @Query("DELETE FROM history WHERE id NOT IN (SELECT id FROM history ORDER BY playedAt DESC LIMIT 200)")
    suspend fun trim()
}

@Entity(tableName = "playlists")
data class Playlist(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long,
    val updatedAt: Long,
)

/** One song in a playlist. [position] orders the songs; the same song may appear twice. */
@Entity(tableName = "playlist_tracks", primaryKeys = ["playlistId", "position"], indices = [Index("playlistId")])
data class PlaylistTrack(
    val playlistId: Long,
    val position: Int,
    val trackId: String,
    val trackJson: String,
)

data class PlaylistSummary(
    @Embedded val playlist: Playlist,
    val count: Int,
    /** First song, for the cover. */
    val firstJson: String?,
)

@Dao
interface PlaylistDao {
    @Query(
        """SELECT p.*, (SELECT COUNT(*) FROM playlist_tracks t WHERE t.playlistId = p.id) AS count,
           (SELECT trackJson FROM playlist_tracks t WHERE t.playlistId = p.id ORDER BY position LIMIT 1) AS firstJson
           FROM playlists p ORDER BY p.updatedAt DESC"""
    )
    fun all(): Flow<List<PlaylistSummary>>

    @Query("SELECT * FROM playlists WHERE id = :id")
    fun observe(id: Long): Flow<Playlist?>

    @Query("SELECT * FROM playlist_tracks WHERE playlistId = :id ORDER BY position")
    fun tracks(id: Long): Flow<List<PlaylistTrack>>

    @Query("SELECT * FROM playlist_tracks WHERE playlistId = :id ORDER BY position")
    suspend fun tracksNow(id: Long): List<PlaylistTrack>

    @Insert
    suspend fun insert(p: Playlist): Long

    @Query("UPDATE playlists SET name = :name, updatedAt = :now WHERE id = :id")
    suspend fun rename(id: Long, name: String, now: Long = System.currentTimeMillis())

    @Query("UPDATE playlists SET updatedAt = :now WHERE id = :id")
    suspend fun touch(id: Long, now: Long = System.currentTimeMillis())

    @Query("DELETE FROM playlists WHERE id = :id")
    suspend fun deletePlaylist(id: Long)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :id")
    suspend fun clearTracks(id: Long)

    @Insert
    suspend fun insertTracks(t: List<PlaylistTrack>)

    /** Replaces a playlist's songs with [entries] in this order (used for add, remove and reorder). */
    @Transaction
    suspend fun setTracks(id: Long, entries: List<Pair<String, String>>) {
        clearTracks(id)
        insertTracks(entries.mapIndexed { i, (tid, json) -> PlaylistTrack(id, i, tid, json) })
        touch(id)
    }

    @Transaction
    suspend fun delete(id: Long) { clearTracks(id); deletePlaylist(id) }
}

@Database(
    entities = [SavedTrack::class, HistoryEntry::class, Playlist::class, PlaylistTrack::class],
    version = 2, exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
abstract class DotwaveDb : RoomDatabase() {
    abstract fun saved(): SavedDao
    abstract fun history(): HistoryDao
    abstract fun playlists(): PlaylistDao

    companion object {
        fun create(context: Context) =
            Room.databaseBuilder(context, DotwaveDb::class.java, "dotwave.db").build()
    }
}
