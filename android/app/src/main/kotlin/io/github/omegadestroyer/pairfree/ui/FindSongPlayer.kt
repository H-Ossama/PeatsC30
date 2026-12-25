package io.github.omegadestroyer.pairfree.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri

/** Plays a document chosen by the user, with the opposite stereo channel muted. */
internal class FindSongPlayer(private val context: Context) {
    private var player: MediaPlayer? = null

    fun play(uri: Uri, left: Boolean, onError: () -> Unit) {
        stop()
        try {
            val next = MediaPlayer()
            player = next
            next.setAudioAttributes(
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build(),
            )
            next.setDataSource(context, uri)
            next.setOnErrorListener { source, _, _ ->
                if (source === player) {
                    stop()
                    onError()
                }
                true
            }
            next.setOnPreparedListener { source ->
                if (source === player) {
                    try {
                        source.setVolume(if (left) 1f else 0f, if (left) 0f else 1f)
                        source.isLooping = true
                        source.start()
                    } catch (_: IllegalStateException) {
                        stop()
                        onError()
                    }
                }
            }
            next.prepareAsync()
        } catch (_: Exception) {
            stop()
            onError()
        }
    }

    fun stop() {
        val previous = player
        player = null
        previous?.release()
    }
}
