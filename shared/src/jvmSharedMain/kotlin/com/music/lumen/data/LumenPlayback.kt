package com.music.lumen.data

import kotlinx.coroutines.flow.MutableStateFlow

/** A-B repeat: a stretch of the playing song, played over and over. */
object LumenPlayback {
    data class Loop(val startMs: Long, val endMs: Long? = null)

    /** Shorter than this is no loop. */
    const val MIN_LOOP_MS = 2_000L

    val loop = MutableStateFlow<Loop?>(null)

    /** The button's one gesture: set A, then B, then clear. */
    fun tap(positionMs: Long) {
        val now = loop.value
        loop.value = when {
            now == null -> Loop(positionMs)
            now.endMs != null -> null
            positionMs >= now.startMs + MIN_LOOP_MS -> now.copy(endMs = positionMs)
            else -> Loop(positionMs)
        }
    }
}
