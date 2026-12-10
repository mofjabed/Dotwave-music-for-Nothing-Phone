package app.dotwave.music.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log
import android.widget.RemoteViews
import app.dotwave.music.MainActivity
import app.dotwave.music.R
import app.dotwave.music.playback.PlaybackService

/** Slim 4×1 home-screen widget: dot art, name, dot progress, prev / play / next. */
class NowPlayingWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        safe { manager.updateAppWidget(ids, build(context)) }
    }

    companion object {
        private const val DOTS = 22

        private fun ids(context: Context): IntArray =
            AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, NowPlayingWidget::class.java))

        fun hasWidgets(context: Context): Boolean = ids(context).isNotEmpty()

        /** A failed update must never crash the app or the service; the next update fixes the widget. */
        private inline fun safe(block: () -> Unit) {
            try { block() } catch (e: Exception) { Log.w("DotwaveWidget", "widget update failed", e) }
        }

        fun updateAll(context: Context) = safe {
            val ids = ids(context)
            if (ids.isNotEmpty()) AppWidgetManager.getInstance(context).updateAppWidget(ids, build(context))
        }

        /** Only the dot progress row: a small update, sent every few seconds while a song plays. */
        fun updateProgress(context: Context) = safe {
            val ids = ids(context)
            if (ids.isEmpty()) return@safe
            val views = RemoteViews(context.packageName, R.layout.widget_now_playing)
            setProgress(views, state(context))
            AppWidgetManager.getInstance(context).partiallyUpdateAppWidget(ids, views)
        }

        /** The saved state, but never "playing" when the player service is not running (e.g. the app was killed). */
        private fun state(ctx: Context): WidgetState.S {
            val s = WidgetState.load(ctx)
            return if (s.playing && !PlaybackService.running) s.copy(playing = false) else s
        }

        private fun setProgress(v: RemoteViews, s: WidgetState.S) {
            val frac = if (s.durationMs > 0) s.positionNow().toFloat() / s.durationMs else 0f
            v.setImageViewBitmap(R.id.w_progress, WidgetArt.progress(frac, DOTS))
        }

        private fun action(ctx: Context, a: String, code: Int) = PendingIntent.getBroadcast(
            ctx, code, Intent(ctx, WidgetActionReceiver::class.java).setAction(a),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        fun build(ctx: Context): RemoteViews {
            val s = state(ctx)
            return RemoteViews(ctx.packageName, R.layout.widget_now_playing).apply {
                setTextViewText(R.id.w_title, (s.title ?: ctx.getString(R.string.nothing_playing)).lowercase())
                setTextViewText(R.id.w_artist, s.artist ?: ctx.getString(R.string.tap_to_open))
                setImageViewBitmap(R.id.w_art, WidgetArt.art(ctx, s))
                setProgress(this, s)
                setImageViewResource(R.id.w_play, if (s.playing) R.drawable.ic_pause else R.drawable.ic_play)

                val open = PendingIntent.getActivity(
                    ctx, 1, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
                setOnClickPendingIntent(R.id.w_card, open)
                setOnClickPendingIntent(R.id.w_play, if (s.title == null) open else action(ctx, WidgetActionReceiver.PLAY, 10))
                setOnClickPendingIntent(R.id.w_next, action(ctx, WidgetActionReceiver.NEXT, 11))
                setOnClickPendingIntent(R.id.w_prev, action(ctx, WidgetActionReceiver.PREV, 12))
            }
        }
    }
}
