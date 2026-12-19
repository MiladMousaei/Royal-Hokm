package com.example.hokm.ui.components

import android.graphics.Bitmap
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.hokm.data.AvatarStorageManager
import com.example.hokm.engine.PlayerManager
import com.example.hokm.engine.TimerColorTier
import com.example.hokm.engine.TurnTimerState
import com.example.hokm.engine.toPersianDigits
import com.example.ui.theme.GoldDeep
import com.example.ui.theme.GoldHighlight
import com.example.ui.theme.ObsidianGreen
import com.example.ui.theme.RoyalGold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@DrawableRes
fun avatarDrawableForStyle(styleKey: String): Int = when (styleKey) {
    "avatar_king" -> R.drawable.img_avatar_king
    "avatar_gamer_m" -> R.drawable.img_avatar_gamer_m
    "avatar_gentleman" -> R.drawable.img_avatar_gentleman
    "avatar_queen_f" -> R.drawable.img_avatar_queen_f
    "avatar_gamer_f" -> R.drawable.img_avatar_gamer_f
    "avatar_classic_f" -> R.drawable.img_avatar_classic_f
    else -> R.drawable.img_avatar_king
}

/**
 * Circular luxury portrait badge displaying:
 * 1) Bluetooth remote synced bitmap (if provided)
 * 2) Local uploaded custom profile photo (if set)
 * 3) One of the 6 bespoke studio 3D royal avatars
 *
 * When [turnTimer] is active for this seat:
 * - Draws a smoothly draining circular timer arc around the portrait (GREEN -> GOLD -> ORANGE -> RED).
 * - In the first 35 seconds (40..6s), shows ONLY the ring with NO countdown number.
 * - In the final 5 seconds (5..1s), switches the ring to RED and shows the crisp countdown digit centered over the avatar.
 */
@Composable
fun AvatarBadge(
    avatarId: Int,
    size: Dp = 44.dp,
    isActiveTurn: Boolean = false,
    isHakem: Boolean = false,
    isHakemHighlighted: Boolean = false,
    customAvatarPath: String? = null,
    overrideBitmap: Bitmap? = null,
    contentDescOverride: String? = null,
    turnTimer: TurnTimerState? = null,
    modifier: Modifier = Modifier
) {
    val avatar = PlayerManager.avatarById(avatarId)
    val accent = Color(avatar.accentColorHex)
    val secondary = Color(avatar.secondaryColorHex)

    val loadedLocalBitmap by produceState<Bitmap?>(initialValue = null, customAvatarPath) {
        value = if (customAvatarPath.isNullOrBlank()) null
        else withContext(Dispatchers.IO) { AvatarStorageManager.loadAvatarBitmap(customAvatarPath) }
    }

    val effectiveBitmap = overrideBitmap ?: loadedLocalBitmap
    val effectiveImageBitmap = remember(effectiveBitmap) { effectiveBitmap?.asImageBitmap() }

    val activeTimer = if (isActiveTurn && turnTimer != null && turnTimer.isRunning && turnTimer.activeSeat != null) {
        turnTimer
    } else null
    val showTimerRing = activeTimer != null
    val showUrgentNumber = activeTimer?.shouldShowCountdownNumber == true

    val animatedProgress by animateFloatAsState(
        targetValue = activeTimer?.progress ?: 0f,
        animationSpec = tween(durationMillis = 100, easing = LinearEasing),
        label = "turn_timer_progress"
    )

    val timerColors = remember(activeTimer?.colorTier) {
        when (activeTimer?.colorTier) {
            TimerColorTier.RED -> Pair(Color(0xFFFF5263), Color(0xFFD62235))
            TimerColorTier.ORANGE -> Pair(Color(0xFFFFAE52), Color(0xFFE67E22))
            TimerColorTier.GOLD -> Pair(GoldHighlight, RoyalGold)
            else -> Pair(Color(0xFF39E08D), Color(0xFF17A661))
        }
    }

    val urgentPulse by animateFloatAsState(
        targetValue = if (activeTimer != null && showUrgentNumber && (activeTimer.remainingSecondsCeil % 2 == 1)) 1.12f else 1.0f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 420f),
        label = "urgent_digit_scale"
    )

    val pulseScale = if ((isActiveTurn && !showTimerRing) || isHakemHighlighted) {
        val transition = rememberInfiniteTransition(label = "turn_pulse")
        val s by transition.animateFloat(
            initialValue = 1.0f,
            targetValue = if (isHakemHighlighted) 1.24f else 1.13f,
            animationSpec = infiniteRepeatable(
                animation = tween(if (isHakemHighlighted) 620 else 780),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulse_scale"
        )
        s
    } else 1f

    val crownPopScale by animateFloatAsState(
        targetValue = if (isHakemHighlighted) 1.28f else 1.0f,
        animationSpec = spring(dampingRatio = 0.52f, stiffness = 340f),
        label = "hakem_crown_scale"
    )

    Box(
        modifier = modifier.semantics {
            contentDescription = contentDescOverride ?: avatar.persianName
        },
        contentAlignment = Alignment.Center
    ) {
        if (isHakemHighlighted) {
            Box(
                modifier = Modifier
                    .size(size + 14.dp)
                    .scale(pulseScale)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(GoldHighlight.copy(alpha = 0.42f), RoyalGold.copy(alpha = 0.16f), Color.Transparent)
                        )
                    )
                    .border(2.2.dp, GoldHighlight.copy(alpha = 0.92f), CircleShape)
                    .testTag("hakem_ceremony_glow")
            )
        }
        if (showTimerRing) {
            // Animated circular 40s turn timer ring around active player's avatar
            val ringSize = size + 11.dp
            Canvas(
                modifier = Modifier
                    .size(ringSize)
                    .testTag("turn_timer_ring")
            ) {
                val strokePx = 3.3.dp.toPx()
                val inset = strokePx / 2f
                val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
                val topLeft = Offset(inset, inset)

                // Dark royal translucent track
                drawArc(
                    color = ObsidianGreen.copy(alpha = 0.72f),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )

                // Soft glow under active draining arc
                val sweep = (animatedProgress * 360f).coerceIn(0f, 360f)
                if (sweep > 0.5f) {
                    drawArc(
                        color = timerColors.first.copy(alpha = if (showUrgentNumber) 0.36f else 0.22f),
                        startAngle = -90f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx + 2.5.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        brush = Brush.sweepGradient(
                            colors = listOf(timerColors.second, timerColors.first, timerColors.second)
                        ),
                        startAngle = -90f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                }
            }
        } else if (isActiveTurn && !isHakemHighlighted) {
            Box(
                modifier = Modifier
                    .size(size + 8.dp)
                    .scale(pulseScale)
                    .clip(CircleShape)
                    .border(2.dp, GoldHighlight.copy(alpha = 0.85f), CircleShape)
                    .background(RoyalGold.copy(alpha = 0.14f))
            )
        }

        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.52f), secondary, ObsidianGreen)
                    )
                )
                .border(
                    width = if (isActiveTurn) 2.0.dp else 1.5.dp,
                    brush = Brush.linearGradient(
                        colors = when {
                            showUrgentNumber -> listOf(Color(0xFFFF6B7A), Color(0xFFD62235))
                            isActiveTurn -> listOf(GoldHighlight, RoyalGold, GoldDeep)
                            else -> listOf(RoyalGold.copy(alpha = 0.86f), GoldDeep.copy(alpha = 0.6f))
                        }
                    ),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (effectiveImageBitmap != null) {
                Image(
                    bitmap = effectiveImageBitmap,
                    contentDescription = contentDescOverride ?: avatar.persianName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Image(
                    painter = painterResource(id = avatarDrawableForStyle(avatar.styleKey)),
                    contentDescription = contentDescOverride ?: avatar.persianName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Countdown digit shown STRICTLY in the final 5 seconds (5..1) — NEVER in the first 35 seconds!
            if (activeTimer != null && showUrgentNumber) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.58f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = activeTimer.remainingSecondsCeil.toPersianDigits(),
                        color = Color(0xFFFFEEF0),
                        fontSize = (size.value * 0.54f).coerceIn(14f, 26f).sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier
                            .scale(urgentPulse)
                            .testTag("turn_timer_countdown_text")
                    )
                }
            }
        }

        if (isHakem) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 4.dp, y = (-4).dp)
                    .scale(crownPopScale)
                    .size(size * 0.40f)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(GoldHighlight, RoyalGold, GoldDeep)))
                    .border(1.dp, ObsidianGreen, CircleShape)
                    .testTag("hakem_crown_badge"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.WorkspacePremium,
                    contentDescription = "حاکم",
                    tint = ObsidianGreen,
                    modifier = Modifier.size(size * 0.25f)
                )
            }
        }
    }
}
