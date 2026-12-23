package io.github.omegadestroyer.pairfree.status

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class PlayingTrack(val title: String, val artist: String, val playing: Boolean)

/** Android grants active-session access when the user enables this listener in Settings. */
class C30MediaListener : NotificationListenerService() {
    private var manager: MediaSessionManager? = null
    private var controller: MediaController? = null
    private val callback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) = publish()
        override fun onPlaybackStateChanged(state: PlaybackState?) = publish()
    }
    private val sessions = MediaSessionManager.OnActiveSessionsChangedListener { choose(it.orEmpty()) }

    override fun onListenerConnected() {
        manager = getSystemService(MediaSessionManager::class.java)
        val component = ComponentName(this, C30MediaListener::class.java)
        try {
            manager?.addOnActiveSessionsChangedListener(sessions, component)
            choose(manager?.getActiveSessions(component).orEmpty())
        } catch (_: SecurityException) { }
    }

    private fun choose(list: List<MediaController>) {
        controller?.unregisterCallback(callback)
        controller = list.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING } ?: list.firstOrNull()
        controller?.registerCallback(callback)
        active = controller
        publish()
    }

    private fun publish() {
        val c = controller
        val m = c?.metadata
        _track.value = if (c == null) null else PlayingTrack(
            m?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: "Unknown track",
            m?.getString(MediaMetadata.METADATA_KEY_ARTIST).orEmpty(),
            c.playbackState?.state == PlaybackState.STATE_PLAYING,
        )
    }

    override fun onListenerDisconnected() {
        manager?.removeOnActiveSessionsChangedListener(sessions)
        controller?.unregisterCallback(callback)
        controller = null
        active = null
        _track.value = null
        super.onListenerDisconnected()
    }

    companion object {
        private val _track = MutableStateFlow<PlayingTrack?>(null)
        val track = _track.asStateFlow()
        private var active: MediaController? = null
        fun toggle() {
            val c = active ?: return
            if (_track.value?.playing == true) c.transportControls.pause() else c.transportControls.play()
        }
        fun next() { active?.transportControls?.skipToNext() }
    }
}
