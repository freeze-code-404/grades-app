package com.valutami.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.valutami.app.ui.theme.LocalValutaMiVisuals
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

enum class CelebrationKind { GOAL_REACHED, GREAT_GRADE, HONORS }

data class CelebrationEvent(
    val id: Long = System.nanoTime(),
    val title: String,
    val subtitle: String,
    val badgeText: String,
    val kind: CelebrationKind
)

private data class ConfettiParticle(
    val angleRad: Float,
    val speed: Float,
    val color: Color,
    val sizeDp: Float,
    val rotationSpeed: Float,
    val isCircle: Boolean
)

@Composable
fun CelebrationOverlay(
    event: CelebrationEvent?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val progress = remember { Animatable(0f) }

    val particles = remember(event?.id) {
        if (event == null) emptyList() else {
            val palette = when (event.kind) {
                CelebrationKind.GOAL_REACHED -> listOf(
                    Color(0xFF10B981), Color(0xFF34D399), Color(0xFFFBBF24),
                    Color(0xFF38BDF8), Color(0xFFF97316), Color(0xFF6366F1)
                )
                CelebrationKind.HONORS -> listOf(
                    Color(0xFFF59E0B), Color(0xFFFDE047), Color(0xFF10B981),
                    Color(0xFFEC4899), Color(0xFF38BDF8), Color(0xFFFFFFFF)
                )
                CelebrationKind.GREAT_GRADE -> listOf(
                    Color(0xFF60A5FA), Color(0xFF34D399), Color(0xFFFBBF24),
                    Color(0xFFFB7185), Color(0xFFA78BFA), Color(0xFF2DD4BF)
                )
            }
            val rng = Random(event.id)
            List(42) {
                ConfettiParticle(
                    angleRad = (rng.nextFloat() * 3.14159f * 1.4f) - 2.27f,
                    speed = 0.25f + rng.nextFloat() * 0.65f,
                    color = palette[it % palette.size],
                    sizeDp = 5f + rng.nextFloat() * 5f,
                    rotationSpeed = (rng.nextFloat() - 0.5f) * 540f,
                    isCircle = it % 3 == 0
                )
            }
        }
    }

    LaunchedEffect(event?.id) {
        if (event != null) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            progress.snapTo(0f)
            progress.animateTo(1f, animationSpec = tween(durationMillis = 2200, easing = LinearEasing))
            delay(1000L)
            onDismiss()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (event != null && progress.value < 0.99f) {
            val t = progress.value
            Canvas(modifier = Modifier.fillMaxSize()) {
                val originX = size.width * 0.5f
                val originY = size.height * 0.14f
                val maxSpread = size.minDimension * 0.92f
                val gravity = size.height * 0.55f
                val alpha = (1f - ((t - 0.55f) / 0.45f).coerceIn(0f, 1f)).coerceIn(0f, 1f)

                particles.forEach { p ->
                    val dist = p.speed * maxSpread * FastOutSlowInEasing.transform(t)
                    val px = originX + cos(p.angleRad) * dist
                    val py = originY + sin(p.angleRad) * dist * 0.55f + gravity * t * t
                    val sz = p.sizeDp.dp.toPx()
                    val c = p.color.copy(alpha = alpha)
                    if (p.isCircle) {
                        drawCircle(color = c, radius = sz * 0.45f, center = Offset(px, py))
                    } else {
                        rotate(degrees = p.rotationSpeed * t, pivot = Offset(px, py)) {
                            drawRoundRect(
                                color = c,
                                topLeft = Offset(px - sz * 0.6f, py - sz * 0.35f),
                                size = Size(sz * 1.2f, sz * 0.7f),
                                cornerRadius = CornerRadius(3f, 3f)
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = event != null,
            enter = slideInVertically(
                initialOffsetY = { -it },
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)
            ) + fadeIn(tween(180)),
            exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(tween(180)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            val ev = event ?: return@AnimatedVisibility
            val accentBg = when (ev.kind) {
                CelebrationKind.GOAL_REACHED -> Color(0xFF047857)
                CelebrationKind.HONORS -> Color(0xFFB45309)
                CelebrationKind.GREAT_GRADE -> MaterialTheme.colorScheme.primary
            }
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = accentBg,
                contentColor = Color.White,
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(12.dp, RoundedCornerShape(20.dp))
                    .clickable { onDismiss() }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = when (ev.kind) {
                                CelebrationKind.GOAL_REACHED -> Icons.Default.EmojiEvents
                                CelebrationKind.HONORS -> Icons.Default.AutoAwesome
                                CelebrationKind.GREAT_GRADE -> Icons.Default.CheckCircle
                            },
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(ev.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color.White)
                        Text(ev.subtitle, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.9f))
                    }
                    Surface(
                        color = Color.White.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            ev.badgeText,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Chiudi", tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun TargetReachedPill(
    text: String = "Obiettivo raggiunto",
    modifier: Modifier = Modifier
) {
    val visuals = LocalValutaMiVisuals.current
    AnimatedVisibility(
        visible = true,
        enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(),
        modifier = modifier
    ) {
        Surface(
            color = visuals.successContainer,
            contentColor = visuals.successColor,
            shape = RoundedCornerShape(999.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = visuals.successColor,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = visuals.successColor,
                    maxLines = 1
                )
            }
        }
    }
}
