package com.music.lumen.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.lumen.R

/** The song's colours drifting over the whole app, like the aurora on Windows. */
@Composable
fun LumenAurora(colors: List<Color>, moving: Boolean) {
    val fallback = listOf(Color(0xFFE5142E), Color(0xFF7A1FA2), Color(0xFF1E5BD6))
    val source = colors.ifEmpty { fallback }
    val first by animateColorAsState(source[0], tween(900), label = "aurora1")
    val second by animateColorAsState(source[1 % source.size], tween(900), label = "aurora2")
    val third by animateColorAsState(source[2 % source.size], tween(900), label = "aurora3")
    val turn = if (moving) {
        rememberInfiniteTransition(label = "aurora").animateFloat(
            initialValue = 0f,
            targetValue = (2 * PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(14_000, easing = LinearEasing)),
            label = "auroraTurn",
        )
    } else {
        null
    }
    // A layer of its own, so each frame redraws this wash and nothing under it.
    Box(
        Modifier.fillMaxSize().graphicsLayer().drawBehind {
            val t = turn?.value ?: 0f
            // Screen blend: dark backgrounds take the colour, text and covers stay readable.
            fun glow(color: Color, x: Float, y: Float, alpha: Float) {
                val centre = Offset(size.width * x, size.height * y)
                val radius = size.maxDimension * 0.55f
                drawCircle(
                    Brush.radialGradient(listOf(color.copy(alpha = alpha), Color.Transparent), centre, radius),
                    radius,
                    centre,
                    blendMode = BlendMode.Screen,
                )
            }
            glow(first, 0.25f + 0.35f * cos(t), 0.20f + 0.15f * sin(t), 0.34f)
            glow(second, 0.75f + 0.30f * cos(t + 2.1f), 0.50f + 0.25f * sin(t + 2.1f), 0.28f)
            glow(third, 0.40f + 0.40f * cos(t + 4.2f), 0.85f + 0.12f * sin(t + 4.2f), 0.32f)
        },
    )
}

private fun glass(accent: Color) = Brush.verticalGradient(
    listOf(Color.White.copy(alpha = 0.16f), accent.copy(alpha = 0.16f), accent.copy(alpha = 0.34f)),
)

/** The bar under the mini player: the sidebar button, where you are, and search. */
@Composable
fun LumenNavBar(
    current: BottomTab,
    accent: Color,
    onOpenMenu: () -> Unit,
    search: BottomTab,
    onSearch: () -> Unit,
    onTitleTap: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        GlassButton(accent, onOpenMenu, Modifier.size(52.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                repeat(3) {
                    Box(Modifier.size(20.dp, 2.dp).background(Color.White, RoundedCornerShape(1.dp)))
                }
            }
        }
        GlassButton(accent, onTitleTap, Modifier.weight(1f).height(52.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(current.icon, null, tint = Color.White, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text(current.label, color = Color.White, fontWeight = FontWeight.SemiBold)
            }
        }
        GlassButton(accent, onSearch, Modifier.size(52.dp)) {
            Icon(search.icon, search.label, tint = Color.White, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun GlassButton(
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier
            .clip(shape)
            .background(Color(0xE60E0E14))
            .background(glass(accent))
            .border(1.dp, Color.White.copy(alpha = 0.18f), shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** An entry of the sidebar. */
data class SidebarItem(val label: String, val icon: ImageVector, val selected: Boolean, val onClick: () -> Unit)

/** The Windows app's sidebar, sliding in from the left. */
@Composable
fun LumenSidebar(open: Boolean, accent: Color, items: List<SidebarItem>, onDismiss: () -> Unit) {
    BackHandler(enabled = open, onBack = onDismiss)
    AnimatedVisibility(open, enter = fadeIn(tween(200)), exit = fadeOut(tween(200))) {
        Box(
            Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f))
                .clickable(remember { MutableInteractionSource() }, null, onClick = onDismiss),
        )
    }
    AnimatedVisibility(
        open,
        enter = slideInHorizontally(spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)) { -it },
        exit = slideOutHorizontally(tween(180)) { -it },
    ) {
        val pane = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp)
        Column(
            Modifier
                .fillMaxHeight()
                .width(264.dp)
                .clip(pane)
                .background(Color(0xF20C0C12))
                .background(Brush.verticalGradient(listOf(accent.copy(alpha = 0.22f), Color.Transparent, accent.copy(alpha = 0.14f))))
                .border(1.dp, Color.White.copy(alpha = 0.14f), pane)
                // Taps on the pane stay on it.
                .clickable(remember { MutableInteractionSource() }, null) {}
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(Modifier.padding(start = 6.dp, bottom = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(R.drawable.ic_logo), null, Modifier.size(38.dp))
                Spacer(Modifier.width(12.dp))
                Text("Lumen", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            }
            items.forEach { item ->
                val shape = RoundedCornerShape(14.dp)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .then(if (item.selected) Modifier.shadow(14.dp, shape, ambientColor = accent, spotColor = accent) else Modifier)
                        .clip(shape)
                        .then(
                            if (item.selected) {
                                Modifier.background(Color(0xFF16161F)).background(glass(accent))
                                    .border(1.5.dp, accent.copy(alpha = 0.85f), shape)
                            } else {
                                Modifier
                            },
                        )
                        .clickable {
                            onDismiss()
                            item.onClick()
                        }
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(item.icon, null, tint = Color.White, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(14.dp))
                    Text(item.label, color = Color.White, fontWeight = if (item.selected) FontWeight.Bold else FontWeight.Normal)
                }
            }
        }
    }
}
