package com.music.lumen.playback

import androidx.media3.common.Player
import com.music.lumen.data.LumenPlayback
import com.music.lumen.data.listentogether.ListenTogether
import com.music.lumen.data.settings.AppSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import kotlin.math.abs

/** A-B repeat and SponsorBlock, watching whichever player is current. */
internal object LumenExtras {
    private class Segment(val startMs: Long, val endMs: Long, val videoMs: Long)

    private val videoId = Regex("[A-Za-z0-9_-]{11}")

    fun start(scope: CoroutineScope, player: () -> Player?) {
        scope.launch {
            var id: String? = null
            var segments = emptyList<Segment>()
            var asked: String? = null
            while (true) {
                delay(250)
                val p = player() ?: continue
                val now = p.currentMediaItem?.mediaId
                if (now != id) {
                    id = now
                    segments = emptyList()
                    asked = null
                    LumenPlayback.loop.value = null
                }
                if (now != null && asked != now && AppSettings.sponsorBlock.value && videoId.matches(now)) {
                    asked = now
                    launch {
                        val found = withContext(Dispatchers.IO) { runCatching { fetch(now) }.getOrDefault(emptyList()) }
                        if (id == now) segments = found
                    }
                }
                // A party shares one playhead: nobody skips or loops it on their own.
                if (!p.isPlaying || ListenTogether.state.value.inParty) continue
                val at = p.currentPosition
                val loop = LumenPlayback.loop.value
                val end = loop?.endMs
                if (loop != null && end != null) {
                    // Also catches a song ending before B is reached on the next tick.
                    val last = p.duration.takeIf { it > 0 }?.minus(400) ?: end
                    if (at >= minOf(end, last)) p.seekTo(loop.startMs)
                    continue
                }
                if (!AppSettings.sponsorBlock.value) continue
                val length = p.duration
                segments.firstOrNull {
                    at >= it.startMs && at < it.endMs - 500 &&
                        (it.videoMs <= 0 || (length > 0 && abs(it.videoMs - length) < 3_000))
                }?.let { p.seekTo(if (length > 0) minOf(it.endMs, length) else it.endMs) }
            }
        }
    }

    /** Asked for by a hash prefix, so the server never learns which song plays. */
    private fun fetch(id: String): List<Segment> {
        val prefix = MessageDigest.getInstance("SHA-256").digest(id.toByteArray())
            .take(2).joinToString("") { "%02x".format(it) }
        val categories = URLEncoder.encode("""["music_offtopic","sponsor","selfpromo","interaction"]""", "UTF-8")
        val connection = URL("https://sponsor.ajay.app/api/skipSegments/$prefix?categories=$categories&actionType=skip")
            .openConnection() as HttpURLConnection
        connection.connectTimeout = 10_000
        connection.readTimeout = 10_000
        try {
            if (connection.responseCode != 200) return emptyList()
            val videos = JSONArray(connection.inputStream.bufferedReader().readText())
            val out = mutableListOf<Segment>()
            for (i in 0 until videos.length()) {
                val video = videos.getJSONObject(i)
                if (video.getString("videoID") != id) continue
                val list = video.getJSONArray("segments")
                for (j in 0 until list.length()) {
                    val s = list.getJSONObject(j)
                    val range = s.getJSONArray("segment")
                    val from = (range.getDouble(0) * 1000).toLong()
                    val to = (range.getDouble(1) * 1000).toLong()
                    if (s.optString("actionType") == "skip" && to > from + 500) {
                        out += Segment(from, to, (s.optDouble("videoDuration", 0.0) * 1000).toLong())
                    }
                }
            }
            return out.sortedBy { it.startMs }
        } finally {
            connection.disconnect()
        }
    }
}
