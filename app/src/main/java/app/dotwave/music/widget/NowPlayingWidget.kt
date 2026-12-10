package app.dotwave.music.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.widget.RemoteViews
import app.dotwave.music.DotwaveApp
import app.dotwave.music.MainActivity
import app.dotwave.music.R
import app.dotwave.music.playback.SleepTimer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class NowPlayingWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { manager.updateAppWidget(it, build(context)) }
    }

    companion object {
        fun hasWidgets(context: Context): Boolean =
            AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, NowPlayingWidget::class.java)).isNotEmpty()

        fun updateAll(context: Context) {
            val m = AppWidgetManager.getInstance(context)
            val ids = m.getAppWidgetIds(ComponentName(context, NowPlayingWidget::class.java))
            if (ids.isNotEmpty()) m.updateAppWidget(ids, build(context))
        }

        private fun action(ctx: Context, a: String, code: Int) = PendingIntent.getBroadcast(
            ctx, code, Intent(ctx, WidgetActionReceiver::class.java).setAction(a),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        fun build(ctx: Context): RemoteViews {
            val s = WidgetState.load(ctx)
            val glyph = runCatching { DotwaveApp.instance.settingsState.value.glyphSync }.getOrDefault(true)
            val sleepMin = runCatching { DotwaveApp.instance.settingsState.value.sleepMinutes }.getOrDefault(30)
            val sleepEnd = SleepTimer.endsAt.value
            return RemoteViews(ctx.packageName, R.layout.widget_now_playing).apply {
                setTextViewText(R.id.w_title, (s.title ?: ctx.getString(R.string.nothing_playing)).lowercase())
                setTextViewText(R.id.w_artist, s.artist ?: ctx.getString(R.string.tap_to_open))
                setTextViewText(R.id.w_badge, if (s.offline) "● OFFLINE" else "● ONLINE")
                setImageViewBitmap(R.id.w_art, WidgetArt.art(ctx, s))
                val pos = s.positionNow()
                setImageViewBitmap(R.id.w_progress, WidgetArt.progress(if (s.durationMs > 0) pos.toFloat() / s.durationMs else 0f))
                setTextViewText(R.id.w_elapsed, WidgetArt.time(pos))
                setTextViewText(R.id.w_total, if (s.durationMs > 0) WidgetArt.time(s.durationMs) else "--:--")
                setImageViewResource(R.id.w_play, if (s.playing) R.drawable.ic_pause else R.drawable.ic_play)
                setInt(R.id.w_shuffle, "setColorFilter", if (s.shuffle) 0xFFFF4D55.toInt() else 0xFFBDBDBD.toInt())
                setInt(R.id.w_repeat, "setColorFilter", if (s.repeat) 0xFFFF4D55.toInt() else 0xFFBDBDBD.toInt())

                val on = sleepEnd != null
                setInt(R.id.w_sleep, "setBackgroundResource", if (on) R.drawable.pill_white else R.drawable.pill_glass)
                setTextViewText(R.id.w_sleep_title, "Sleep ${sleepMin}m")
                setTextColor(R.id.w_sleep_title, if (on) 0xFF000000.toInt() else 0xFFFFFFFF.toInt())
                setTextViewText(
                    R.id.w_sleep_sub,
                    if (on) "ON · STOPS " + SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(sleepEnd!!)) else "TAP TO START",
                )
                setTextColor(R.id.w_sleep_sub, if (on) 0x99000000.toInt() else 0x99FFFFFF.toInt())
                setInt(R.id.w_glyph, "setBackgroundResource", if (glyph) R.drawable.circle_white else R.drawable.circle_glass)

                val open = PendingIntent.getActivity(
                    ctx, 1, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
                setOnClickPendingIntent(R.id.w_card, open)
                setOnClickPendingIntent(R.id.w_play, if (s.title == null) open else action(ctx, WidgetActionReceiver.PLAY, 10))
                setOnClickPendingIntent(R.id.w_next, action(ctx, WidgetActionReceiver.NEXT, 11))
                setOnClickPendingIntent(R.id.w_prev, action(ctx, WidgetActionReceiver.PREV, 12))
                setOnClickPendingIntent(R.id.w_shuffle, action(ctx, WidgetActionReceiver.SHUFFLE, 13))
                setOnClickPendingIntent(R.id.w_repeat, action(ctx, WidgetActionReceiver.REPEAT, 14))
                setOnClickPendingIntent(R.id.w_sleep, action(ctx, WidgetActionReceiver.SLEEP, 15))
                setOnClickPendingIntent(R.id.w_glyph, action(ctx, WidgetActionReceiver.GLYPH, 16))
                setOnClickPendingIntent(
                    R.id.w_output,
                    PendingIntent.getActivity(
                        ctx, 17, Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        PendingIntent.FLAG_IMMUTABLE,
                    ),
                )
            }
        }
    }
}
