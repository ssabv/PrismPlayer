package com.prism.player.core.player

import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState as SystemState
import android.os.SystemClock

/** One system transport for both engines, scoped to the active player including PiP. */
internal class SystemPlaybackSession(context: Context, private val controller: DualEngineController) {
    private val session = MediaSession(context.applicationContext, "Prism")
    private var previous: PlaybackState? = null
    private var lastUpdate = 0L

    private val callbacks = object : MediaSession.Callback() {
        override fun onPlay() = controller.play()
        override fun onPause() = controller.pause()
        override fun onSeekTo(pos: Long) {
            val duration = controller.state.value.durationMs
            if (duration > 0) {
                previous = null
                controller.seekTo(pos.coerceIn(0L, duration))
            }
        }
        override fun onFastForward() = onSeekTo(controller.state.value.positionMs + PlaybackMediaSessionLogic.SEEK_STEP_MS)
        override fun onRewind() = onSeekTo(controller.state.value.positionMs - PlaybackMediaSessionLogic.SEEK_STEP_MS)
    }

    suspend fun runUntilClosed() {
        try {
            session.setCallback(callbacks)
            controller.state.collect { update(it) }
        } finally {
            session.isActive = false
            session.setCallback(null)
            session.release()
        }
    }

    private fun update(state: PlaybackState) {
        val src = state.currentSource
        if (src == null || state.isEnded || state.errorMessage != null) {
            previous = null
            session.isActive = false
            return
        }
        val prev = previous
        val now = SystemClock.elapsedRealtime()
        if (prev?.currentSource !== src || prev.durationMs != state.durationMs) {
            val title = src.displayName.substringBefore('?').takeUnless { it.contains("://") || it.startsWith("/") }
            val info = PlaybackMediaSessionLogic.buildMetadataSpec(title, null, src.seasonNumber,
                src.episodeNumber, null, null, emptyList(), state.durationMs)
            session.setMetadata(MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, info.title)
                .putLong(MediaMetadata.METADATA_KEY_DURATION, info.durationMs).build())
        } else if (!PlaybackMediaSessionLogic.shouldPushPlaybackStateUpdate(
                prev.isPlaying, prev.isBuffering, prev.speed, prev.currentSource.mediaItemId.orEmpty(),
                false, false, prev.positionMs, lastUpdate, state.isPlaying, state.isBuffering,
                state.speed, src.mediaItemId.orEmpty(), false, false, state.positionMs, now
            )) return
        val status = when {
            state.isBuffering -> SystemState.STATE_BUFFERING
            state.isPlaying -> SystemState.STATE_PLAYING
            else -> SystemState.STATE_PAUSED
        }
        var actions = SystemState.ACTION_PLAY_PAUSE or SystemState.ACTION_PLAY or SystemState.ACTION_PAUSE
        if (state.durationMs > 0) actions = actions or SystemState.ACTION_SEEK_TO or
            SystemState.ACTION_FAST_FORWARD or SystemState.ACTION_REWIND
        session.setPlaybackState(SystemState.Builder().setActions(actions)
            .setBufferedPosition(state.bufferedMs)
            .setState(status, state.positionMs, if (status == SystemState.STATE_PLAYING) state.speed else 0f, now)
            .build())
        if (!session.isActive) session.isActive = true
        previous = state
        lastUpdate = now
    }
}
