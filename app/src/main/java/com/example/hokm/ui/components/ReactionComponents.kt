package com.example.hokm.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.hokm.engine.ActiveReaction
import com.example.hokm.engine.ReactionType
import com.example.hokm.engine.toPersianDigits
import com.example.ui.theme.DeepEmerald
import com.example.ui.theme.EmeraldSurface
import com.example.ui.theme.GoldDeep
import com.example.ui.theme.GoldHighlight
import com.example.ui.theme.IvoryText
import com.example.ui.theme.IvoryTextMuted
import com.example.ui.theme.ObsidianGreen
import com.example.ui.theme.RoyalGold
import kotlinx.coroutines.delay

/**
 * Maps custom 3D luxury reaction stickers to their transparent RGBA PNG drawables.
 * Returns null for [ReactionType.MIDDLE_FINGER] which renders as a crisp emoji glyph.
 */
fun reactionDrawableFor(type: ReactionType): Int? = when (type) {
    ReactionType.LAUGHING -> R.drawable.img_reaction_laughing
    ReactionType.COOL -> R.drawable.img_reaction_cool
    ReactionType.ANGRY -> R.drawable.img_reaction_angry
    ReactionType.SHOCKED -> R.drawable.img_reaction_shocked
    ReactionType.THINKING -> R.drawable.img_reaction_thinking
    ReactionType.LOVE -> R.drawable.img_reaction_love
    ReactionType.APPLAUSE -> R.drawable.img_reaction_applause
    ReactionType.FIRE -> R.drawable.img_reaction_fire
    ReactionType.MIDDLE_FINGER -> null
    ReactionType.CROWN -> R.drawable.img_reaction_crown
    ReactionType.CRYING -> R.drawable.img_reaction_crying
    ReactionType.LAUGHING_HARD -> R.drawable.img_reaction_laughing_hard
}

@Composable
fun ReactionVisual(
    reaction: ReactionType,
    size: Dp,
    modifier: Modifier = Modifier
) {
    val drawableRes = reactionDrawableFor(reaction)
    if (drawableRes != null) {
        Image(
            painter = painterResource(drawableRes),
            contentDescription = reaction.persianLabel,
            contentScale = ContentScale.Fit,
            modifier = modifier.size(size)
        )
    } else {
        Box(
            modifier = modifier.size(size),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "🖕🏻",
                fontSize = (size.value * 0.72f).sp,
                lineHeight = (size.value * 0.85f).sp
            )
        }
    }
}

/**
 * Sleek semi-transparent luxury picker displaying all 12 custom 3D stickers in a clean 4x3 grid.
 */
@Composable
fun ReactionPickerPanel(
    visible: Boolean,
    cooldownRemainingMs: Long,
    onSelect: (ReactionType) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(170)) + scaleIn(
            initialScale = 0.86f,
            animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium)
        ),
        exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.9f),
        modifier = modifier
    ) {
        Surface(
            modifier = Modifier
                .widthIn(min = 270.dp, max = 328.dp)
                .testTag("reaction_picker_panel"),
            shape = RoundedCornerShape(22.dp),
            color = EmeraldSurface.copy(alpha = 0.94f),
            border = BorderStroke(
                width = 1.4.dp,
                brush = Brush.linearGradient(listOf(GoldHighlight, RoyalGold, GoldDeep))
            ),
            shadowElevation = 20.dp
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "واکنش سریع",
                            style = MaterialTheme.typography.titleSmall,
                            color = GoldHighlight,
                            fontWeight = FontWeight.Bold
                        )
                        val cooldownSec = ((cooldownRemainingMs + 999L) / 1000L).toInt()
                        Text(
                            text = if (cooldownRemainingMs > 0L) {
                                "لطفاً ${cooldownSec.toPersianDigits()} ثانیه صبر کنید"
                            } else {
                                "یکی از ۱۲ استیکر را انتخاب کنید"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (cooldownRemainingMs > 0L) Color(0xFFFFD166) else IvoryTextMuted
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("reaction_picker_close")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "بستن پنل ایموجی",
                            tint = IvoryTextMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    contentPadding = PaddingValues(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(216.dp)
                        .testTag("reaction_picker_grid")
                ) {
                    items(ReactionType.entries, key = { it.id }) { reaction ->
                        val isOnCooldown = cooldownRemainingMs > 0L
                        Surface(
                            modifier = Modifier
                                .height(66.dp)
                                .alpha(if (isOnCooldown) 0.55f else 1f)
                                .testTag("reaction_item_${reaction.id}"),
                            shape = RoundedCornerShape(14.dp),
                            color = DeepEmerald.copy(alpha = 0.72f),
                            border = BorderStroke(0.8.dp, RoyalGold.copy(alpha = 0.25f)),
                            onClick = { onSelect(reaction) }
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 2.dp, vertical = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                ReactionVisual(
                                    reaction = reaction,
                                    size = 38.dp
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = reaction.persianLabel,
                                    fontSize = 9.sp,
                                    color = IvoryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Floating 3D sticker bubble that pops next to the sender's avatar,
 * holds for ~2 seconds, and smoothly fades away without blocking play cards.
 */
@Composable
fun FloatingReactionBubble(
    reaction: ActiveReaction,
    stickerSize: Dp = 54.dp,
    modifier: Modifier = Modifier
) {
    val scale = remember(reaction.eventId) { Animatable(0.2f) }
    val alpha = remember(reaction.eventId) { Animatable(0f) }

    LaunchedEffect(reaction.eventId) {
        alpha.animateTo(1f, animationSpec = tween(140))
        scale.animateTo(
            targetValue = 1.12f,
            animationSpec = spring(dampingRatio = 0.52f, stiffness = Spring.StiffnessMedium)
        )
        scale.animateTo(
            targetValue = 1.0f,
            animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow)
        )
        delay(1750L)
        alpha.animateTo(0f, animationSpec = tween(320))
    }

    Box(
        modifier = modifier
            .scale(scale.value)
            .alpha(alpha.value)
            .testTag("active_reaction_${reaction.seat.name.lowercase()}"),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(stickerSize + 14.dp)
                .shadow(10.dp, CircleShape, ambientColor = RoyalGold, spotColor = RoyalGold)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(
                            ObsidianGreen.copy(alpha = 0.90f),
                            DeepEmerald.copy(alpha = 0.72f),
                            Color.Transparent
                        )
                    )
                )
        )
        ReactionVisual(
            reaction = reaction.reaction,
            size = stickerSize
        )
    }
}

/**
 * Full-screen invisible scrim used to close the reaction picker when tapping outside.
 */
@Composable
fun ReactionDismissScrim(onDismiss: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
    )
}
