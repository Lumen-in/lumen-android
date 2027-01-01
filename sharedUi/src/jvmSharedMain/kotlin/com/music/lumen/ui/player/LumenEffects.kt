package com.music.lumen.ui.player

import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Seconds since this first showed, ticking every frame. Read it only while drawing. */
private fun Modifier.ticking(draw: androidx.compose.ui.graphics.drawscope.ContentDrawScope.(Float) -> Unit): Modifier = composed {
    var nanos by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (true) withFrameNanos { nanos = it - start }
    }
    drawWithContent { draw(nanos / 1_000_000_000f) }
}

/** A glowing ring in the song's colours, turning round the cover. */
fun Modifier.lumenRing(colors: List<Color>, shown: () -> Boolean, corner: () -> androidx.compose.ui.unit.Dp): Modifier =
    ticking { t ->
        drawContent()
        if (!shown() || colors.isEmpty()) return@ticking
        val turn = t * 0.6f
        val reach = size.maxDimension
        val from = Offset(center.x + cos(turn) * reach / 2, center.y + sin(turn) * reach / 2)
        val to = Offset(center.x - cos(turn) * reach / 2, center.y - sin(turn) * reach / 2)
        val brush = Brush.linearGradient(colors + Color.White + colors.first(), start = from, end = to)
        // Three strokes, wide and faint to thin and bright: a glow without a costly blur.
        for ((width, alpha) in listOf(10.dp to 0.18f, 6.dp to 0.35f, 2.5.dp to 1f)) {
            val out = 4.dp.toPx()
            drawRoundRect(
                brush = brush,
                topLeft = Offset(-out, -out),
                size = Size(size.width + out * 2, size.height + out * 2),
                cornerRadius = CornerRadius(corner().toPx() + out),
                style = Stroke(width.toPx()),
                alpha = alpha,
            )
        }
    }

/** White fireflies drifting over the content, each glowing at its own pace. */
fun Modifier.lumenFireflies(count: Int = 28): Modifier = ticking { t ->
    drawContent()
    fun noise(i: Int, k: Int): Float {
        var x = i * -1640531535 xor k * -2048144789
        x = x xor (x ushr 16)
        x *= 2146121005
        return ((x xor (x ushr 15)).toUInt() % 10_000u).toFloat() / 10_000f
    }
    for (i in 0 until count) {
        val x = (noise(i, 1) + t * (noise(i, 2) - 0.5f) * 0.045f).mod(1f) + sin(t * (0.3f + noise(i, 5))) * 0.03f
        val y = (noise(i, 3) + t * (noise(i, 4) - 0.5f) * 0.035f).mod(1f) + cos(t * (0.3f + noise(i, 6))) * 0.04f
        val blink = 0.55f + 0.45f * sin(t * (0.8f + noise(i, 7) * 1.7f) + noise(i, 8) * 2f * PI.toFloat())
        val r = (1.2f + noise(i, 9) * 1.4f).dp.toPx()
        val at = Offset(x * size.width, y * size.height)
        drawCircle(Color.White, r * 5f, at, alpha = 0.06f * blink)
        drawCircle(Color.White, r * 2.4f, at, alpha = 0.14f * blink)
        drawCircle(Color.White, r, at, alpha = 0.25f + 0.65f * blink)
    }
}

/** What is playing, for every screen that takes its colours from the song. */
object LumenLive {
    var art by mutableStateOf<String?>(null)
    var accent by mutableStateOf(Color(0xFFE5142E))
}

/** [color] brought up to full brightness, so a dark cover still gives a light that shows. */
fun lumenVivid(color: Color): Color {
    val top = maxOf(color.red, color.green, color.blue)
    if (top < 0.05f) return Color(0xFFE5142E)
    return Color(color.red / top, color.green / top, color.blue / top)
}
