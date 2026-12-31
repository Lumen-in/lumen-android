package com.music.lumen.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.music.lumen.R
import com.music.lumen.data.settings.AppSettings
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/*
 * The 6.7 opening, as the desktop app draws it: the tails streak in and the blade
 * lands with white fireflies beside them; the mark fades, the fireflies go round,
 * gather into "67", a dot makes it "6.7", and it all scatters into the app.
 * A tap skips to the end.
 */
private const val LOGO_OUT = 1.75f
private const val LOGO_FADE = 0.55f
private const val ORBIT = 1.55f
private const val DIGITS = 3.15f
private const val DOT = 4.15f
private const val OUT = 5.35f
private const val SECS = 6f
private const val PER_DIGIT = 62
private const val IN_DOT = 16
private const val FLIES = 2 * PER_DIGIT + IN_DOT
private const val TAU = (2 * PI).toFloat()
private const val HALF_TURN = PI.toFloat()

object LumenSplash {
    private var played = false

    /** Lays the opening over the activity, once each time the app starts. */
    fun play(activity: ComponentActivity) {
        if (played || AppSettings.reduceAnimation.value) return
        played = true
        val view = ComposeView(activity)
        view.setContent {
            Opening { (view.parent as? ViewGroup)?.post { (view.parent as? ViewGroup)?.removeView(view) } }
        }
        activity.addContentView(
            view,
            ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT),
        )
    }
}

@Composable
private fun Opening(onClose: () -> Unit) {
    var t by remember { mutableFloatStateOf(0f) }
    var skip by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var last = withFrameNanos { it }
        while (t < SECS) {
            val now = withFrameNanos { it }
            // A frame at a time, so a slow start doesn't skip the animation.
            t = max(t + min((now - last) / 1e9f, 1f / 30f), skip)
            last = now
        }
    }
    // The thank-you note waits underneath and shows as the opening fades.
    val leaving by remember { derivedStateOf { t >= OUT } }
    val finished by remember { derivedStateOf { t >= SECS } }
    if (leaving) LumenThanks(onClose)
    val tails = ImageBitmap.imageResource(R.drawable.splash_tails)
    val blade = ImageBitmap.imageResource(R.drawable.splash_blade)
    val glow = remember { glowSprite() }
    val shapes = remember { six() to seven() }
    val text = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT_BOLD
        }
    }
    if (!finished) Canvas(
        Modifier.fillMaxSize().pointerInput(Unit) {
            detectTapGestures { if (t > 0.2f) skip = OUT }
        },
    ) {
        if (t >= SECS) return@Canvas
        val leave = 1f - smooth((t - OUT) / (SECS - OUT))
        val logo = 1f - smooth((t - LOGO_OUT) / LOGO_FADE)
        drawRect(Color.Black, alpha = leave)
        val side = minOf(size.height * 0.42f, size.width * 0.62f, 340.dp.toPx())
        val c = center - Offset(0f, side * 0.12f)
        val swell = ease(t, 0.25f, 0.9f) * logo
        for (i in 0 until 28) {
            val f = i / 28f
            drawCircle(
                Color(200, 0, 30),
                side * (0.85f - 0.7f * f) * (0.7f + 0.3f * ease(t, 0.25f, 1.4f)),
                c,
                alpha = (4f / 255f) * swell,
            )
        }
        for (delay in floatArrayOf(0.62f, 0.8f)) {
            val w = ((t - delay) / 0.8f).coerceIn(0f, 1f)
            if (w > 0f && w < 1f) {
                drawCircle(
                    Color(255, 50, 60), side * (0.3f + w * 0.9f), c,
                    alpha = (1f - w) * 0.7f * logo, style = Stroke(2.5.dp.toPx() * (1f - w)),
                )
            }
        }
        if (logo > 0f) {
            val a = ease(t, 0f, 0.7f)
            val flutter = sin(t * 9f) * side * 0.008f * a
            art(tails, c - Offset((1f - a) * size.width * 0.6f, -flutter), side, a * logo)
            val b = ease(t, 0.3f, 0.55f)
            val pop = 1f + (1f - logo) * 0.35f +
                sin((t - 0.75f).coerceIn(0f, 0.35f) / 0.35f * HALF_TURN) * 0.06f
            art(blade, c - Offset((1f - b) * size.width * 0.45f, 0f), side * pop, b * logo)
            text.textSize = side * 0.13f
            drawIntoCanvas { canvas ->
                "LUMEN".forEachIndexed { i, ch ->
                    val k = ease(t, 0.85f + i * 0.09f, 0.45f)
                    text.alpha = (255 * k * logo).toInt()
                    canvas.nativeCanvas.drawText(
                        ch.toString(),
                        c.x + (i - 2) * side * 0.17f,
                        c.y + side * 0.66f + (1f - k) * 24.dp.toPx() + text.textSize * 0.35f,
                        text,
                    )
                }
            }
        }
        fireflies(t, c, side, leave, shapes, glow)
    }
}

private fun DrawScope.art(image: ImageBitmap, at: Offset, side: Float, alpha: Float) {
    if (alpha <= 0f) return
    drawImage(
        image,
        dstOffset = IntOffset((at.x - side / 2).toInt(), (at.y - side / 2).toInt()),
        dstSize = IntSize(side.toInt(), side.toInt()),
        alpha = alpha.coerceIn(0f, 1f),
    )
}

/** One soft white light, drawn once and stamped for every glow: cheap to repeat. */
private fun glowSprite(): ImageBitmap {
    val bitmap = android.graphics.Bitmap.createBitmap(64, 64, android.graphics.Bitmap.Config.ARGB_8888)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.shader = android.graphics.RadialGradient(
        32f, 32f, 32f,
        intArrayOf(-0x1, 0x66ffffff, 0x00ffffff), floatArrayOf(0f, 0.4f, 1f),
        android.graphics.Shader.TileMode.CLAMP,
    )
    android.graphics.Canvas(bitmap).drawCircle(32f, 32f, 32f, paint)
    return bitmap.asImageBitmap()
}

private fun DrawScope.light(glow: ImageBitmap, at: Offset, radius: Float, alpha: Float) {
    if (alpha <= 0.004f) return
    drawImage(
        glow,
        dstOffset = IntOffset((at.x - radius).toInt(), (at.y - radius).toInt()),
        dstSize = IntSize((radius * 2).toInt(), (radius * 2).toInt()),
        alpha = alpha.coerceIn(0f, 1f),
        blendMode = BlendMode.Plus,
    )
}

private fun DrawScope.fireflies(
    t: Float,
    c: Offset,
    side: Float,
    leave: Float,
    shapes: Pair<List<Offset>, List<Offset>>,
    glow: ImageBitmap,
) {
    val unit = 1.dp.toPx()
    val height = minOf(size.height * 0.36f, size.width * 0.42f, 300.dp.toPx())
    for (i in 0 until FLIES) {
        val born = ((t - noise(i, 1) * 0.4f) / 0.35f).coerceIn(0f, 1f)
        val shown = if (i < 2 * PER_DIGIT) born else smooth((t - DOT + 0.1f) / 0.25f)
        if (shown <= 0f) continue
        val settled = smooth((t - DIGITS - 0.3f) / 0.6f)
        val blink = 1f - (0.45f - 0.3f * settled) *
            (0.5f + 0.5f * sin(t * (2f + noise(i, 17) * 4f) + noise(i, 18) * TAU))
        val a = shown * blink * leave
        val r = (1.1f + noise(i, 19) * 1.3f) * unit
        val at = place(i, t, c, side, height, shapes)
        for ((back, part) in trail) {
            val was = place(i, max(t - back, 0f), c, side, height, shapes)
            if ((was - at).getDistance() > r) light(glow, was, r * 3f, a * part)
        }
        light(glow, at, r * 7f, a * 0.30f)
        light(glow, at, r * 2.8f, a * 0.65f)
        drawCircle(Color.White, r, at, alpha = a.coerceIn(0f, 1f))
    }
    val flash = ((t - DOT - 0.38f) / 0.7f).coerceIn(0f, 1f)
    if (flash > 0f && flash < 1f) {
        val dot = center + Offset(0f, 0.44f * height)
        light(glow, dot, height * (0.15f + 0.35f * flash), (1f - flash) * 0.8f * leave)
        drawCircle(
            Color.White, height * (0.08f + 0.40f * outQuart(flash)), dot,
            alpha = (1f - flash) * 0.6f * leave, style = Stroke(2f * unit * (1f - flash)),
        )
    }
}

private val trail = listOf(0.035f to 0.30f, 0.07f to 0.15f)

/** Where firefly [i] is at [t]: beside the mark, then round the circle, then in its digit. */
private fun DrawScope.place(
    i: Int,
    t: Float,
    c: Offset,
    side: Float,
    height: Float,
    shapes: Pair<List<Offset>, List<Offset>>,
): Offset {
    val gap = 0.40f + 0.12f * smooth((t - DOT) / 0.45f)
    val centre = center
    val lag = noise(i, 1) * 0.45f
    val arrive = outQuart((t - lag * 0.6f) / (0.75f + 0.3f * noise(i, 2)))
    val around = noise(i, 3) * TAU + t * (0.5f + noise(i, 4)) * if (i % 2 == 0) 1f else -1f
    val reach = side * (0.36f + 0.34f * noise(i, 5))
    val beside = c + Offset(cos(around) * reach * 1.15f, sin(around) * reach * 0.85f) -
        Offset(
            (1f - arrive) * size.width * (0.62f + 0.3f * noise(i, 6)),
            sin(t * 3f + noise(i, 7) * TAU) * side * 0.05f * (1f - arrive),
        )
    val spun = max(t - ORBIT, 0f)
    val angle = i.toFloat() / FLIES * TAU * 5f + noise(i, 8) * 0.5f + spun * 2.4f + spun * spun * 0.55f
    val radius = height * (0.70f + 0.11f * (noise(i, 9) - 0.5f) * 2f + 0.04f * sin(t * 4f + noise(i, 10) * TAU))
    val ring = centre + angled(angle) * radius
    val toRing = smooth((t - ORBIT - noise(i, 11) * 0.35f) / 0.8f)
    var at = beside + (ring - beside) * toRing

    val target: Offset
    val start: Float
    val long: Float
    if (i < 2 * PER_DIGIT) {
        val first = i < PER_DIGIT
        val point = (if (first) shapes.first else shapes.second)[i % PER_DIGIT]
        target = centre + Offset((point.x + (if (first) -gap else gap)) * height, point.y * height)
        start = DIGITS + noise(i, 12) * 0.35f
        long = 0.6f
    } else {
        val n = i - 2 * PER_DIGIT
        val r = if (n == 0) 0f else if (n <= 5) 0.022f else 0.047f
        val a = if (n == 0) 0f else if (n <= 5) n / 5f * TAU else (n - 6) / 10f * TAU
        target = centre + Offset(0f, 0.44f * height) + angled(a + t * 1.5f) * (r * height)
        start = DOT + noise(i, 12) * 0.15f
        long = 0.45f
    }
    val k = smooth((t - start) / long)
    if (k > 0f) {
        val way = target - at
        at = at + way * k + Offset(way.y, -way.x) * (sin(k * HALF_TURN) * 0.18f)
    }
    at += Offset(sin(t * 5f + noise(i, 13) * TAU), cos(t * 4.3f + noise(i, 14) * TAU)) * (height * 0.006f)
    if (t > OUT) {
        val gone = ((t - OUT) / (SECS - OUT)).coerceIn(0f, 1f)
        val from = at - centre
        val length = hypot(from.x, from.y)
        val out = if (length > 0f) from / length else Offset.Zero
        val away = out + angled(noise(i, 15) * TAU) * 0.6f
        at += away * (gone * gone * height * (0.8f + noise(i, 16)))
    }
    return at
}

private fun angled(a: Float) = Offset(cos(a), sin(a))

/** A number from 0 to 1 that stays the same for firefly [i]'s trait [k]. */
private fun noise(i: Int, k: Int): Float {
    var x = (i * 0x9e3779b9.toInt()) xor (k * 0x85ebca6b.toInt()) xor 0x2545f491
    x = x xor (x ushr 16)
    x *= 0x7feb352d
    x = x xor (x ushr 15)
    return (x.toUInt() % 10_000u).toFloat() / 10_000f
}

private fun smooth(value: Float): Float {
    val x = value.coerceIn(0f, 1f)
    return x * x * x * (x * (x * 6f - 15f) + 10f)
}

private fun outQuart(value: Float): Float {
    val y = 1f - value.coerceIn(0f, 1f)
    return 1f - y * y * y * y
}

private fun ease(t: Float, from: Float, length: Float) = outQuart((t - from) / length)

/** Points spaced evenly along a digit's strokes, in a box 1 tall centred on the origin. */
private fun digit(strokes: List<List<Offset>>, count: Int): List<Offset> {
    val segments = strokes.flatMap { it.zipWithNext() }
    val total = segments.fold(0f) { sum, (a, b) -> sum + (b - a).getDistance() }
    return List(count) { n ->
        var left = total * (n + 0.5f) / count
        var point = segments.last().second
        for ((a, b) in segments) {
            val length = (b - a).getDistance()
            if (left <= length) {
                point = a + (b - a) * (left / max(length, 1e-6f))
                break
            }
            left -= length
        }
        point
    }
}

private fun arc(x: Float, y: Float, rx: Float, ry: Float, from: Float, to: Float) =
    List(29) { i ->
        val a = from + (to - from) * i / 28f
        Offset(x + rx * cos(a), y + ry * sin(a))
    }

private fun six() = digit(
    listOf(
        arc(0.03f, 0.21f, 0.31f, 0.71f, HALF_TURN, HALF_TURN * 1.62f),
        arc(0f, 0.21f, 0.28f, 0.29f, HALF_TURN, HALF_TURN + TAU),
    ),
    PER_DIGIT,
)

private fun seven() = digit(
    listOf(
        listOf(Offset(-0.29f, -0.49f), Offset(0.30f, -0.49f)),
        listOf(Offset(0.30f, -0.49f), Offset(0.14f, -0.14f), Offset(0f, 0.20f), Offset(-0.08f, 0.50f)),
    ),
    PER_DIGIT,
)
