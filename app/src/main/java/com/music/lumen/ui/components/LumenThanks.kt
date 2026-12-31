package com.music.lumen.ui.components

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/** The note after the opening, with a sad tune behind it until it is closed. */
@Composable
internal fun LumenThanks(onClose: () -> Unit) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val music = remember { SadMusic(context.applicationContext) }
    LaunchedEffect(Unit) {
        val samples = withContext(Dispatchers.Default) { composeSadTune(Random.Default) }
        music.start(samples)
    }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> music.pause()
                Lifecycle.Event.ON_START -> music.resume()
                else -> {}
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            music.release()
        }
    }
    val close = {
        music.release()
        onClose()
    }
    BackHandler(onBack = close)
    val shape = RoundedCornerShape(28.dp)
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF05050A), Color(0xFF2A0610), Color(0xFF05050A))))
            // Nothing behind gets the taps.
            .clickable(remember { MutableInteractionSource() }, null) {},
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .padding(28.dp)
                .widthIn(max = 420.dp)
                .background(Color.White.copy(alpha = 0.08f), shape)
                .border(1.dp, Color.White.copy(alpha = 0.22f), shape)
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                "Thanks for using Lumen",
                color = Color.White,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(16.dp))
            Text(
                "This app just uses BitChord's Listen Together server.\nThe Windows app is built with Rust.",
                color = Color.White.copy(alpha = 0.82f),
                fontSize = 15.sp,
                lineHeight = 22.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(28.dp))
            Text(
                "Close",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFE5142E), RoundedCornerShape(50))
                    .clickable(onClick = close)
                    .padding(vertical = 14.dp),
            )
        }
    }
}

private const val RATE = 22_050

/**
 * A short, slow piece in a minor key, made on the spot so no recording is needed.
 * The chords, key and melody are picked at random each time; it loops cleanly.
 */
private fun composeSadTune(random: Random): ShortArray {
    // Each chord as semitones above the key's A.
    val minor = listOf(0, 3, 7)
    fun chord(root: Int, major: Boolean) = (if (major) listOf(0, 4, 7) else minor).map { it + root }
    val progressions = listOf(
        listOf(chord(0, false), chord(-4, true), chord(3, true), chord(-2, true)),
        listOf(chord(0, false), chord(5, false), chord(-2, true), chord(3, true)),
        listOf(chord(0, false), chord(-2, true), chord(-4, true), chord(-5, true)),
    )
    val progression = progressions[random.nextInt(progressions.size)]
    val key = 220f * 2f.pow(random.nextInt(-3, 3) / 12f)
    val beat = RATE * 3 / 4
    val mix = FloatArray(beat * 4 * progression.size)

    fun note(at: Int, semitone: Int, loud: Float) {
        val step = 2f * PI.toFloat() * key * 2f.pow(semitone / 12f) / RATE
        for (n in 0 until RATE * 3) {
            val s = n.toFloat() / RATE
            val envelope = min(s / 0.012f, 1f) * exp(-s * 1.6f) * min((3f - s) / 0.3f, 1f)
            val wave = sin(step * n) + 0.35f * sin(step * n * 2) + 0.12f * sin(step * n * 3)
            // Tails run on into the start, so the loop has no seam.
            mix[(at + n) % mix.size] += wave * envelope * loud
        }
    }

    progression.forEachIndexed { bar, notes ->
        val start = bar * beat * 4
        note(start, notes[0] - 12, 0.30f)
        listOf(notes[0], notes[1], notes[2], notes[1]).forEachIndexed { i, semitone ->
            note(start + i * beat, semitone, 0.16f)
        }
        note(start, notes[random.nextInt(3)] + 12, 0.24f)
        note(start + beat * 2 + beat / 2 * random.nextInt(2), notes[random.nextInt(3)] + 12, 0.20f)
    }
    val peak = mix.maxOf { kotlin.math.abs(it) }.coerceAtLeast(1f)
    return ShortArray(mix.size) { (mix[it] / peak * 0.7f * Short.MAX_VALUE).toInt().toShort() }
}

/** Plays one looping buffer, holding audio focus only while it does. */
private class SadMusic(context: Context) {
    private val manager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
        .setAudioAttributes(attributes)
        .setOnAudioFocusChangeListener { if (it < 0) pause() else resume() }
        .build()
    private var track: AudioTrack? = null
    private var closed = false

    fun start(samples: ShortArray) {
        if (closed) return
        runCatching {
            val built = AudioTrack.Builder()
                .setAudioAttributes(attributes)
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(RATE)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                )
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(samples.size * 2)
                .build()
            track = built
            built.write(samples, 0, samples.size)
            built.setLoopPoints(0, samples.size, -1)
            manager.requestAudioFocus(focus)
            built.play()
        }
    }

    fun pause() {
        runCatching { track?.pause() }
    }

    fun resume() {
        runCatching { track?.play() }
    }

    fun release() {
        if (closed) return
        closed = true
        runCatching {
            track?.pause()
            track?.release()
        }
        track = null
        manager.abandonAudioFocusRequest(focus)
    }
}
