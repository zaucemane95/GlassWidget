package com.kelvin.glasswidget

import android.content.ComponentName
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.service.notification.NotificationListenerService

/** Android solo deja ver las sesiones de música a apps con acceso a notificaciones. */
class MediaListener : NotificationListenerService() {

    private val handler = Handler(Looper.getMainLooper())
    private val component by lazy { ComponentName(this, MediaListener::class.java) }
    private val sessions by lazy { getSystemService(MediaSessionManager::class.java) }
    private var watched: List<MediaController> = emptyList()

    private val callback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) = refresh()
        override fun onPlaybackStateChanged(state: PlaybackState?) = pick()
        override fun onSessionDestroyed() = watch(sessions.getActiveSessions(component))
    }

    private val changed = MediaSessionManager.OnActiveSessionsChangedListener { watch(it.orEmpty()) }

    private val ticker = object : Runnable {
        override fun run() {
            if (getSystemService(PowerManager::class.java).isInteractive)
                MusicWidget.tick(this@MediaListener)
            handler.postDelayed(this, 1000)
        }
    }

    override fun onListenerConnected() {
        sessions.addOnActiveSessionsChangedListener(changed, component, handler)
        watch(sessions.getActiveSessions(component))
    }

    override fun onListenerDisconnected() {
        sessions.removeOnActiveSessionsChangedListener(changed)
        watch(emptyList())
    }

    private fun watch(list: List<MediaController>) {
        watched.forEach { it.unregisterCallback(callback) }
        watched = list
        watched.forEach { it.registerCallback(callback, handler) }
        pick()
    }

    private fun pick() {
        controller = watched.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?: watched.firstOrNull { it.sessionToken == controller?.sessionToken }
            ?: watched.firstOrNull()
        refresh()
    }

    private fun refresh() {
        MusicWidget.render(this)
        handler.removeCallbacks(ticker)
        if (controller?.playbackState?.state == PlaybackState.STATE_PLAYING) handler.post(ticker)
    }

    companion object {
        var controller: MediaController? = null
    }
}
