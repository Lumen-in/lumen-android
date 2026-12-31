package com.music.lumen.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.music.lumen.R

/** Lumen's icon rushing across the screen, once each time [shown] turns on. */
@Composable
fun LumenIconRush(shown: Boolean) {
    val progress = remember { Animatable(1f) }
    LaunchedEffect(shown) {
        if (shown) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
        } else {
            progress.snapTo(1f)
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
        val width = constraints.maxWidth.toFloat()
        Image(
            painterResource(R.mipmap.ic_launcher),
            contentDescription = null,
            modifier = Modifier.size(96.dp).graphicsLayer {
                val p = progress.value
                translationX = -size.width + (width + size.width * 2) * p
                rotationZ = 360f * p
                alpha = if (p < 1f) 1f else 0f
            },
        )
    }
}
