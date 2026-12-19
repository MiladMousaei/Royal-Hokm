package com.example.hokm.ui.components

import android.graphics.Bitmap
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.hokm.data.AvatarStorageManager
import com.example.hokm.engine.PlayerManager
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
 */
@Composable
fun AvatarBadge(
    avatarId: Int,
    size: Dp = 44.dp,
    isActiveTurn: Boolean = false,
    isHakem: Boolean = false,
    customAvatarPath: String? = null,
    overrideBitmap: Bitmap? = null,
    contentDescOverride: String? = null,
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

    val pulseScale = if (isActiveTurn) {
        val transition = rememberInfiniteTransition(label = "turn_pulse")
        val s by transition.animateFloat(
            initialValue = 1.0f,
            targetValue = 1.13f,
            animationSpec = infiniteRepeatable(
                animation = tween(780),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulse_scale"
        )
        s
    } else 1f

    Box(
        modifier = modifier.semantics {
            contentDescription = contentDescOverride ?: avatar.persianName
        },
        contentAlignment = Alignment.Center
    ) {
        if (isActiveTurn) {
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
                    width = if (isActiveTurn) 2.2.dp else 1.5.dp,
                    brush = Brush.linearGradient(
                        colors = if (isActiveTurn) listOf(GoldHighlight, RoyalGold, GoldDeep)
                        else listOf(RoyalGold.copy(alpha = 0.86f), GoldDeep.copy(alpha = 0.6f))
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
        }

        if (isHakem) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 4.dp, y = (-4).dp)
                    .size(size * 0.40f)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(GoldHighlight, RoyalGold, GoldDeep)))
                    .border(1.dp, ObsidianGreen, CircleShape),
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
