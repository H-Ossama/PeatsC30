package io.github.omegadestroyer.pairfree.status

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.graphics.Bitmap
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class C30MediaState(val title: String? = null, val artist: String? = null, val artwork: Bitmap? = null, val playing: Boolean = false, val available: Boolean = false, val accessGranted: Boolean = false)

/** Optional Android notification access is used only to read active media sessions. */
class C30MediaListener : NotificationListenerService() {
    private val handler = Handler(Looper.getMainLooper())
    private var manager: MediaSessionManager? = null
    private var controller: MediaController? = null
    private val callback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) = publish()
        override fun onPlaybackStateChanged(state: PlaybackState?) = publish()
        override fun onSessionDestroyed() = select(null)
    }
    private val sessions = MediaSessionManager.OnActiveSessionsChangedListener { list -> choose(list.orEmpty()) }

    override fun onListenerConnected() {
        super.onListenerConnected()
        val service = getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
        val component = ComponentName(this, C30MediaListener::class.java)
        try {
            service.addOnActiveSessionsChangedListener(sessions, component, handler)
            manager = service
            choose(service.getActiveSessions(component))
            active = this
        } catch (_: SecurityException) {
            disconnect()
        }
    }

    private fun choose(list: List<MediaController>) {
        select(list.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING } ?: list.firstOrNull())
    }

    private fun select(next: MediaController?) {
        controller?.unregisterCallback(callback)
        controller = next
        next?.registerCallback(callback, handler)
        publish()
    }

    private fun publish() {
        val current = controller
        val metadata = current?.metadata
        mutable.value = C30MediaState(
            title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE),
            artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST),
            artwork = metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)
                ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART),
            playing = current?.playbackState?.state == PlaybackState.STATE_PLAYING,
            available = current != null,
            accessGranted = true
        )
    }

    private fun disconnect() {
        manager?.removeOnActiveSessionsChangedListener(sessions)
        manager = null
        controller?.unregisterCallback(callback)
        controller = null
        if (active === this) active = null
        mutable.value = C30MediaState()
    }

    override fun onListenerDisconnected() {
        disconnect()
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        disconnect()
        super.onDestroy()
    }

    companion object {
        private val mutable = MutableStateFlow(C30MediaState())
        val state = mutable.asStateFlow()
        private var active: C30MediaListener? = null

        fun playPause() {
            val current = active?.controller ?: return
            if (current.playbackState?.state == PlaybackState.STATE_PLAYING) current.transportControls.pause()
            else current.transportControls.play()
        }

        fun next() { active?.controller?.transportControls?.skipToNext() }
    }
}
