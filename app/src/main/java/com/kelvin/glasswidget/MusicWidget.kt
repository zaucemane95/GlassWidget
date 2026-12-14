package com.kelvin.glasswidget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.PlaybackState
import android.os.SystemClock
import android.view.KeyEvent
import android.view.View
import android.widget.RemoteViews

private const val PREV = "com.kelvin.glasswidget.PREV"
private const val TOGGLE = "com.kelvin.glasswidget.TOGGLE"
private const val NEXT = "com.kelvin.glasswidget.NEXT"

class MusicWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = render(context)

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val key = when (intent.action) {
            PREV -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
            TOGGLE -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
            NEXT -> KeyEvent.KEYCODE_MEDIA_NEXT
            else -> return
        }
        val c = MediaListener.controller
        if (c != null) {
            when (intent.action) {
                PREV -> c.transportControls.skipToPrevious()
                NEXT -> c.transportControls.skipToNext()
                else -> if (c.playbackState?.state == PlaybackState.STATE_PLAYING)
                    c.transportControls.pause() else c.transportControls.play()
            }
        } else {
            // Sin permiso todavía: botón multimedia del sistema
            val audio = context.getSystemService(AudioManager::class.java)
            audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, key))
            audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, key))
        }
    }

    companion object {
        fun render(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val name = ComponentName(context, MusicWidget::class.java)
            val v = RemoteViews(context.packageName, R.layout.widget)
            val c = MediaListener.controller
            val meta = c?.metadata
            val playing = c?.playbackState?.state == PlaybackState.STATE_PLAYING

            v.setTextViewText(R.id.title,
                meta?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: "Nada sonando")
            v.setTextViewText(R.id.artist,
                meta?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: "Toca ▶ para empezar")

            val art = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            if (art != null) v.setImageViewBitmap(R.id.art, rounded(art))
            else v.setImageViewResource(R.id.art, R.drawable.art_empty)

            v.setImageViewResource(R.id.toggle, if (playing) R.drawable.ic_pause else R.drawable.ic_play)
            v.setViewVisibility(R.id.eq, if (playing) View.VISIBLE else View.INVISIBLE)

            val alpha = context.getSharedPreferences("glass", Context.MODE_PRIVATE).getInt("alpha", 170)
            v.setInt(R.id.glass, "setImageAlpha", alpha)
            setProgress(v)

            v.setOnClickPendingIntent(R.id.prev, action(context, PREV))
            v.setOnClickPendingIntent(R.id.toggle, action(context, TOGGLE))
            v.setOnClickPendingIntent(R.id.next, action(context, NEXT))

            val open = c?.let { context.packageManager.getLaunchIntentForPackage(it.packageName) }
                ?: Intent(context, MainActivity::class.java)
            v.setOnClickPendingIntent(R.id.art, PendingIntent.getActivity(
                context, 0, open,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))

            manager.updateAppWidget(name, v)
        }

        /** Actualiza solo la barra de progreso, sin redibujar todo. */
        fun tick(context: Context) {
            val v = RemoteViews(context.packageName, R.layout.widget)
            setProgress(v)
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, MusicWidget::class.java))
            manager.partiallyUpdateAppWidget(ids, v)
        }

        private fun setProgress(v: RemoteViews) {
            val c = MediaListener.controller
            val state = c?.playbackState
            val total = c?.metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
            var pos = state?.position ?: 0L
            if (state?.state == PlaybackState.STATE_PLAYING) {
                val elapsed = SystemClock.elapsedRealtime() - state.lastPositionUpdateTime
                pos += (elapsed * state.playbackSpeed).toLong()
            }
            val value = if (total > 0) (pos * 1000 / total).toInt().coerceIn(0, 1000) else 0
            v.setProgressBar(R.id.progress, 1000, value, false)
        }

        private fun action(context: Context, name: String) = PendingIntent.getBroadcast(
            context, 0, Intent(context, MusicWidget::class.java).setAction(name),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

        private fun rounded(src: Bitmap): Bitmap {
            val size = 240
            val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            val rect = RectF(0f, 0f, size.toFloat(), size.toFloat())
            canvas.drawRoundRect(rect, 52f, 52f, paint)
            paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
            val side = minOf(src.width, src.height)
            val left = (src.width - side) / 2
            val top = (src.height - side) / 2
            val soft = if (src.config == Bitmap.Config.HARDWARE)
                src.copy(Bitmap.Config.ARGB_8888, false) else src
            paint.isFilterBitmap = true
            canvas.drawBitmap(soft, Rect(left, top, left + side, top + side), rect, paint)
            return out
        }
    }
}
