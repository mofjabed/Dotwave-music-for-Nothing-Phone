package app.dotwave.music.widget

import android.content.Context

/** Last known player state, written by the service and read by the widget (which lives in the launcher). */
object WidgetState {
    private const val PREFS = "dotwave_widget"

    data class S(
        val title: String?, val artist: String?, val playing: Boolean,
        val shuffle: Boolean, val repeat: Boolean, val offline: Boolean,
    )

    fun save(ctx: Context, title: String?, artist: String?, playing: Boolean, shuffle: Boolean, repeat: Boolean, offline: Boolean) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("title", title).putString("artist", artist)
            .putBoolean("playing", playing).putBoolean("shuffle", shuffle)
            .putBoolean("repeat", repeat).putBoolean("offline", offline)
            .apply()
    }

    fun load(ctx: Context): S {
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return S(
            p.getString("title", null), p.getString("artist", null), p.getBoolean("playing", false),
            p.getBoolean("shuffle", false), p.getBoolean("repeat", false), p.getBoolean("offline", false),
        )
    }
}
