package com.example.hokm.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.hokm.engine.TrumpCutEvent
import com.example.ui.theme.GoldDeep
import com.example.ui.theme.GoldHighlight
import com.example.ui.theme.ObsidianGreen
import com.example.ui.theme.RoyalGold
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * Computes a short, low-amplitude, damped horizontal/vertical table shake offset
 * strictly bounded to ~310ms and scaled by [intensityMultiplier].
 * Always returns cleanly to (0, 0) so the table never shifts permanently.
 */
@Composable
fun rememberTableShakeOffset(
    cutEvent: TrumpCutEvent?,
    enabled: Boolean,
    intensityMultiplier: Float,
    durationMs: Int = 310,
    maxAmplitudeDp: Float = 5.5f
): Pair<Float, Float> {
    val progress = remember(cutEvent?.eventId) { Animatable(0f) }

    LaunchedEffect(cutEvent?.eventId, enabled) {
        if (cutEvent != null && enabled) {
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = durationMs, easing = LinearEasing)
            )
            progress.snapTo(0f)
        } else {
            progress.snapTo(0f)
        }
    }

    val p = progress.value
    if (p <= 0f || p >= 1f || !enabled) return 0f to 0f

    val damping = exp(-p * 4.4f)
    val amp = maxAmplitudeDp * intensityMultiplier.coerceIn(0.4f, 1.5f) * damping
    val x = (sin(p * 6.0 * PI) * amp).toFloat()
    val y = (cos(p * 4.5 * PI) * amp * 0.45f).toFloat()
    return x to y
}

/**
 * Luxury golden trump cut («بُریدم!») effect overlay rendered cleanly over the trick arena:
 * - Radiant golden impact aura around the cut card
 * - Lightweight radiating golden spark particles (14 particles max for rock-solid 60 FPS)
 * - Short crisp «بُریدم!» royal badge with suit emblem
 */
@Composable
fun TrumpCutOverlay(
    event: TrumpCutEvent,
    intensityMultiplier: Float,
    reducedMotion: Boolean = false,
    modifier: Modifier = Modifier
) {
    val burst = remember(event.eventId) { Animatable(0f) }
    val badgeScale = remember(event.eventId) { Animatable(if (reducedMotion) 1f else 0.4f) }
    val badgeAlpha = remember(event.eventId) { Animatable(0f) }
    val intensity = intensityMultiplier.coerceIn(0.4f, 1.5f)

    LaunchedEffect(event.eventId, reducedMotion) {
        badgeAlpha.animateTo(1f, tween(if (reducedMotion) 80 else 110))
        if (!reducedMotion) {
            badgeScale.animateTo(
                targetValue = 1.08f,
                animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium)
            )
            badgeScale.animateTo(
                targetValue = 1.0f,
                animationSpec = spring(dampingRatio = 0.72f)
            )
        }
    }

    LaunchedEffect(event.eventId, reducedMotion) {
        burst.snapTo(0f)
        burst.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 820, easing = FastOutSlowInEasing)
        )
        badgeAlpha.animateTo(0f, tween(if (reducedMotion) 140 else 220))
    }

    val p = burst.value

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("trump_cut_overlay"),
        contentAlignment = Alignment.Center
    ) {
        // Golden aura ring + lightweight radial spark particles (skipped when reducedMotion is ON)
        if (!reducedMotion) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val maxRadius = (size.minDimension * 0.48f) * intensity.coerceAtMost(1.25f)
                val auraAlpha = ((1f - p) * 0.55f).coerceIn(0f, 0.55f)

                if (auraAlpha > 0.01f) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                GoldHighlight.copy(alpha = auraAlpha),
                                RoyalGold.copy(alpha = auraAlpha * 0.45f),
                                Color.Transparent
                            ),
                            center = center,
                            radius = maxRadius * (0.45f + p * 0.75f)
                        ),
                        center = center,
                        radius = maxRadius * (0.45f + p * 0.75f)
                    )

                    // Expanding thin shockwave ring
                    drawCircle(
                        color = GoldHighlight.copy(alpha = auraAlpha * 0.9f),
                        radius = maxRadius * (0.28f + p * 0.68f),
                        center = center,
                        style = Stroke(width = (4.5f * (1f - p * 0.7f)).coerceAtLeast(1f))
                    )

                    // 14 subtle golden sparks radiating smoothly
                    val sparkCount = 14
                    for (i in 0 until sparkCount) {
                        val angle = (i * (2.0 * PI / sparkCount)) + (i % 2) * 0.14
                        val distance = maxRadius * (0.22f + p * (0.68f + (i % 3) * 0.12f))
                        val sx = center.x + (cos(angle) * distance).toFloat()
                        val sy = center.y + (sin(angle) * distance).toFloat()
                        val sparkRadius = (if (i % 2 == 0) 4.2f else 2.8f) * (1f - p * 0.55f) * intensity.coerceAtMost(1.2f)
                        drawCircle(
                            color = if (i % 3 == 0) Color.White.copy(alpha = auraAlpha * 1.4f) else GoldHighlight.copy(alpha = auraAlpha * 1.3f),
                            radius = sparkRadius.coerceAtLeast(1.2f),
                            center = Offset(sx, sy)
                        )
                    }
                }
            }
        }

        // Crisp «بُریدم!» badge
        Surface(
            modifier = Modifier
                .scale(badgeScale.value)
                .alpha(badgeAlpha.value)
                .testTag("trump_cut_badge"),
            shape = RoundedCornerShape(24.dp),
            color = ObsidianGreen.copy(alpha = 0.94f),
            border = BorderStroke(
                width = 2.dp,
                brush = Brush.linearGradient(listOf(GoldHighlight, RoyalGold, GoldDeep))
            ),
            shadowElevation = 20.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SuitVectorIcon(
                    suit = event.card.suit,
                    color = GoldHighlight,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = "بُریدم!",
                    style = MaterialTheme.typography.headlineMedium,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = GoldHighlight
                )
            }
        }
    }
}
