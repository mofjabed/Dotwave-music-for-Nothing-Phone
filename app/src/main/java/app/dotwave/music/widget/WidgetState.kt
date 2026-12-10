package app.dotwave.music.widget

import android.content.Context

/** Last known player state, written by the service and read by the widget (which lives in the launcher). */
object WidgetState {
    private const val PREFS = "dotwave_widget"

    data class S(
        val title: String?, val artist: String?, val playing: Boolean,
        val shuffle: Boolean, val repeat: Boolean, val offline: Boolean,
        val id: String? = null, val art: String? = null,
        val positionMs: Long = 0, val durationMs: Long = 0, val savedAt: Long = 0,
    ) {
        /** Where the song is now: the saved position, moved on by the time since it was saved while playing. */
        fun positionNow(now: Long = System.currentTimeMillis()): Long {
            val p = if (playing && savedAt > 0) positionMs + (now - savedAt) else positionMs
            return if (durationMs > 0) p.coerceIn(0, durationMs) else p.coerceAtLeast(0)
        }
    }

    fun save(
        ctx: Context, title: String?, artist: String?, playing: Boolean, shuffle: Boolean, repeat: Boolean, offline: Boolean,
        id: String? = null, art: String? = null, positionMs: Long = 0, durationMs: Long = 0,
    ) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("title", title).putString("artist", artist)
            .putBoolean("playing", playing).putBoolean("shuffle", shuffle)
            .putBoolean("repeat", repeat).putBoolean("offline", offline)
            .putString("id", id).putString("art", art)
            .putLong("pos", positionMs).putLong("dur", durationMs).putLong("at", System.currentTimeMillis())
            .apply()
    }

    fun load(ctx: Context): S {
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return S(
            p.getString("title", null), p.getString("artist", null), p.getBoolean("playing", false),
            p.getBoolean("shuffle", false), p.getBoolean("repeat", false), p.getBoolean("offline", false),
            p.getString("id", null), p.getString("art", null),
            p.getLong("pos", 0), p.getLong("dur", 0), p.getLong("at", 0),
        )
    }
}
