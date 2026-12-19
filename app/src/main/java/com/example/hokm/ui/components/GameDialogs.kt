package com.example.hokm.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.hokm.engine.Card
import com.example.hokm.engine.Difficulty
import com.example.hokm.engine.GameState
import com.example.hokm.engine.HandResult
import com.example.hokm.engine.MatchSummary
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import com.example.hokm.engine.PlayerManager
import com.example.hokm.engine.PlayerSeat
import com.example.hokm.engine.ScoreManager
import com.example.hokm.engine.Suit
import com.example.hokm.engine.Team
import com.example.hokm.engine.TrickRecord
import com.example.hokm.engine.toPersianDigits
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DeepEmerald
import com.example.ui.theme.EmeraldSurface
import com.example.ui.theme.EmeraldSurfaceElevated
import com.example.ui.theme.GoldDeep
import com.example.ui.theme.GoldHighlight
import com.example.ui.theme.IvoryText
import com.example.ui.theme.IvoryTextMuted
import com.example.ui.theme.ObsidianGreen
import com.example.ui.theme.OverlayScrim
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.SuccessEmerald

@Composable
fun LuxuryDialogFrame(
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp),
            shape = RoundedCornerShape(24.dp),
            color = EmeraldSurface,
            border = BorderStroke(1.3.dp, RoyalGold.copy(alpha = 0.65f)),
            shadowElevation = 18.dp
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = GoldHighlight
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("dialog_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "بستن",
                            tint = IvoryTextMuted
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = RoyalGold.copy(alpha = 0.2f))
                Spacer(modifier = Modifier.height(14.dp))
                content()
            }
        }
    }
}

@Composable
fun DifficultyPickerDialog(
    currentDifficulty: Difficulty,
    onSelect: (Difficulty) -> Unit,
    onDismiss: () -> Unit
) {
    LuxuryDialogFrame(title = "سطح هوش مصنوعی", onDismiss = onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Difficulty.entries.forEach { diff ->
                val selected = diff == currentDifficulty
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("difficulty_option_${diff.name.lowercase()}"),
                    shape = RoundedCornerShape(16.dp),
                    color = if (selected) EmeraldSurfaceElevated else DeepEmerald,
                    border = BorderStroke(
                        width = if (selected) 1.6.dp else 0.8.dp,
                        color = if (selected) RoyalGold else RoyalGold.copy(alpha = 0.22f)
                    ),
                    onClick = { onSelect(diff) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = diff.persianName,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (selected) GoldHighlight else IvoryText
                            )
                            Text(
                                text = diff.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = IvoryTextMuted
                            )
                        }
                        if (selected) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(RoyalGold),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "انتخاب شده",
                                    tint = ObsidianGreen,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LastTrickDialog(
    trick: TrickRecord,
    state: GameState,
    onDismiss: () -> Unit
) {
    LuxuryDialogFrame(
        title = "دست قبلی (${trick.trickNumber.toPersianDigits()})",
        onDismiss = onDismiss
    ) {
        Text(
            text = "برنده: ${state.seatName(trick.winner)}",
            style = MaterialTheme.typography.titleSmall,
            color = SuccessEmerald,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            trick.plays.forEach { play ->
                val isWinner = play.seat == trick.winner
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    PlayingCardView(
                        card = play.card,
                        isHokm = play.card.suit == state.hokmSuit,
                        isWinningGlow = isWinner,
                        modifier = Modifier.width(62.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = state.seatName(play.seat),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isWinner) GoldHighlight else IvoryTextMuted
                    )
                }
            }
        }
    }
}

@Composable
fun InGamePauseDialog(
    onResume: () -> Unit,
    onNewGame: () -> Unit,
    onSettings: () -> Unit,
    onMainMenu: () -> Unit
) {
    LuxuryDialogFrame(title = "توقف بازی", onDismiss = onResume) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = onResume,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("pause_resume_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = RoyalGold,
                    contentColor = ObsidianGreen
                ),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("ادامه بازی", style = MaterialTheme.typography.labelLarge)
            }
            OutlinedButton(
                onClick = onNewGame,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("pause_new_game_button"),
                border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.6f)),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, tint = GoldHighlight)
                Spacer(modifier = Modifier.width(8.dp))
                Text("بازی جدید", color = IvoryText, style = MaterialTheme.typography.labelLarge)
            }
            OutlinedButton(
                onClick = onSettings,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("pause_settings_button"),
                border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.35f)),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.Settings, contentDescription = null, tint = IvoryTextMuted)
                Spacer(modifier = Modifier.width(8.dp))
                Text("تنظیمات", color = IvoryText, style = MaterialTheme.typography.labelLarge)
            }
            OutlinedButton(
                onClick = onMainMenu,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("pause_menu_button"),
                border = BorderStroke(1.dp, IvoryTextMuted.copy(alpha = 0.3f)),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("بازگشت به منوی اصلی", color = IvoryTextMuted, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
fun HokmSelectionOverlay(
    handFive: List<Card>,
    hakemName: String,
    onSelectSuit: (Suit) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 360.dp)
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(24.dp),
        color = EmeraldSurface.copy(alpha = 0.96f),
        border = BorderStroke(1.6.dp, Brush.linearGradient(listOf(GoldHighlight, RoyalGold, GoldDeep))),
        shadowElevation = 20.dp
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.WorkspacePremium,
                    contentDescription = null,
                    tint = GoldHighlight,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "خال حکم را انتخاب کنید",
                    style = MaterialTheme.typography.headlineMedium,
                    color = GoldHighlight
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "$hakemName، با توجه به ۵ کارت اول حکم را تعیین کنید",
                style = MaterialTheme.typography.bodySmall,
                color = IvoryTextMuted,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Suit.entries.forEach { suit ->
                    val count = handFive.count { it.suit == suit }
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(92.dp)
                            .testTag("hokm_choice_${suit.name.lowercase()}"),
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFFFCF9F0),
                        border = BorderStroke(
                            width = if (count >= 2) 2.dp else 1.dp,
                            color = if (count >= 2) RoyalGold else Color(0xFFD3C7A9)
                        ),
                        shadowElevation = 6.dp,
                        onClick = { onSelectSuit(suit) }
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            SuitVectorIcon(
                                suit = suit,
                                modifier = Modifier.size(30.dp)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = suit.persianName,
                                style = MaterialTheme.typography.labelMedium,
                                color = suit.displayColor(onDarkBackground = false),
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${count.toPersianDigits()} کارت",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF605B4E)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HandCompleteOverlay(
    result: HandResult,
    scoreTeamA: Int,
    scoreTeamB: Int,
    targetPoints: Int,
    nextHakemName: String,
    reducedMotion: Boolean = false,
    onContinue: () -> Unit
) {
    // Strictly driven by verified HandResult flags (never text parsing)
    val isHakemKot = result.isHakemKot
    val isKot = result.isKot && !result.isHakemKot
    val isSpecialKot = isHakemKot || isKot
    val weWon = result.winnerTeam == Team.TEAM_A
    val winnerLabel = if (weWon) "تیم شما (ما)" else "تیم حریف"
    val winnerTricks = if (weWon) result.tricksTeamA else result.tricksTeamB
    val loserTricks = if (weWon) result.tricksTeamB else result.tricksTeamA

    val cardScale = remember(result.handNumber) { Animatable(if (reducedMotion) 1f else 0.86f) }
    LaunchedEffect(result.handNumber, reducedMotion) {
        if (!reducedMotion) {
            cardScale.animateTo(
                targetValue = 1.0f,
                animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow)
            )
        }
    }

    val shimmerTransition = if (!reducedMotion && isSpecialKot) {
        rememberInfiniteTransition(label = "kot_shimmer")
    } else null
    val particlePhase = if (shimmerTransition != null) {
        val v by shimmerTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "kot_particles"
        )
        v
    } else 0f
    val glowPulse = if (shimmerTransition != null) {
        val v by shimmerTransition.animateFloat(
            initialValue = 0.55f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200),
                repeatMode = RepeatMode.Reverse
            ),
            label = "kot_glow"
        )
        v
    } else 0.85f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                if (isHakemKot) {
                    Brush.radialGradient(
                        listOf(Color(0xE6222008), Color(0xEC03110B), Color(0xF5020A07))
                    )
                } else {
                    Brush.verticalGradient(listOf(OverlayScrim, OverlayScrim))
                }
            )
            .testTag(
                when {
                    isHakemKot -> "hand_complete_hakem_kot"
                    isKot -> "hand_complete_kot"
                    else -> "hand_complete_normal"
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        // Lightweight golden particles for Kot / Hakem Kot (skipped when reducedMotion is ON)
        if (isSpecialKot && !reducedMotion) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val count = if (isHakemKot) 24 else 14
                val cx = size.width / 2f
                val cy = size.height / 2f
                val maxR = size.minDimension * 0.62f
                for (i in 0 until count) {
                    val t = (particlePhase + i / count.toFloat()) % 1f
                    val angle = i * (2.0 * PI / count) + t * 0.9
                    val dist = maxR * (0.28f + 0.72f * t)
                    val px = cx + (cos(angle) * dist).toFloat()
                    val py = cy + (sin(angle) * dist).toFloat()
                    val alpha = (1f - t) * (if (isHakemKot) 0.78f else 0.45f)
                    drawCircle(
                        color = if (i % 3 == 0) Color.White.copy(alpha = alpha) else GoldHighlight.copy(alpha = alpha),
                        radius = if (i % 2 == 0) 4.2f else 2.6f,
                        center = Offset(px, py)
                    )
                }
            }
        }

        Surface(
            modifier = Modifier
                .scale(cardScale.value)
                .fillMaxWidth()
                .widthIn(max = 376.dp)
                .padding(18.dp),
            shape = RoundedCornerShape(28.dp),
            color = if (isHakemKot) Color(0xFF0F2C1E) else EmeraldSurface,
            border = BorderStroke(
                width = if (isSpecialKot) 2.4.dp else 1.6.dp,
                brush = when {
                    isHakemKot -> Brush.linearGradient(listOf(GoldHighlight, RoyalGold, GoldDeep, GoldHighlight))
                    isKot -> Brush.linearGradient(listOf(GoldHighlight.copy(alpha = glowPulse), RoyalGold, GoldHighlight))
                    weWon -> Brush.linearGradient(listOf(RoyalGold, GoldDeep))
                    else -> Brush.linearGradient(listOf(DangerRed.copy(alpha = 0.75f), RoyalGold.copy(alpha = 0.4f)))
                }
            ),
            shadowElevation = if (isSpecialKot) 32.dp else 22.dp
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header visual: 3D Crown for Hakem Kot, glowing Trophy for Kot / Normal
                when {
                    isHakemKot -> {
                        Box(contentAlignment = Alignment.Center) {
                            Box(
                                modifier = Modifier
                                    .size(90.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.radialGradient(
                                            listOf(
                                                GoldHighlight.copy(alpha = 0.45f * glowPulse),
                                                RoyalGold.copy(alpha = 0.14f),
                                                Color.Transparent
                                            )
                                        )
                                    )
                            )
                            Image(
                                painter = painterResource(R.drawable.img_reaction_crown),
                                contentDescription = "تاج حاکم کت",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(72.dp)
                            )
                        }
                    }
                    isKot -> {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        listOf(RoyalGold.copy(alpha = 0.35f * glowPulse), Color.Transparent)
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = "کت",
                                tint = GoldHighlight,
                                modifier = Modifier.size(48.dp)
                            )
                        }
                    }
                    else -> {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = null,
                            tint = if (weWon) GoldHighlight else IvoryTextMuted,
                            modifier = Modifier.size(44.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Main Title
                Text(
                    text = when {
                        isHakemKot -> "حــــاکم کــــت!"
                        isKot -> "کــــت!"
                        else -> "پایان دست"
                    },
                    fontSize = when {
                        isHakemKot -> 28.sp
                        isKot -> 30.sp
                        else -> 22.sp
                    },
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isSpecialKot || weWon) GoldHighlight else IvoryText,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("hand_complete_title")
                )

                Spacer(modifier = Modifier.height(4.dp))

                // Subtitle accurately reflecting Iranian Hokm rules
                Text(
                    text = when {
                        isHakemKot -> "تیم حاکم بدون گرفتن دست شکست خورد."
                        isKot -> "یک تیم هیچ دستی برنده نشد."
                        else -> "دست ${result.handNumber.toPersianDigits()} • برنده: $winnerLabel"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = IvoryTextMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("hand_complete_subtitle")
                )

                // Prominent 7 - 0 score display + Points badge for Kot & Hakem Kot
                if (isSpecialKot) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "${winnerTricks.toPersianDigits()} - ${loserTricks.toPersianDigits()}",
                        fontSize = 36.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = GoldHighlight,
                        letterSpacing = 2.sp,
                        modifier = Modifier.testTag("hand_complete_kot_score")
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "تیم برنده: $winnerLabel",
                        style = MaterialTheme.typography.titleSmall,
                        color = if (weWon) SuccessEmerald else Color(0xFFFF9A9A),
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                } else {
                    Spacer(modifier = Modifier.height(10.dp))
                }

                // Points Awarded Badge (always driven by result.pointsAwarded!)
                Surface(
                    color = if (isSpecialKot) RoyalGold.copy(alpha = 0.24f) else DeepEmerald,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(
                        width = if (isSpecialKot) 1.3.dp else 0.9.dp,
                        color = if (isSpecialKot) GoldHighlight else RoyalGold.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier.testTag("hand_complete_points_badge")
                ) {
                    Text(
                        text = "${result.pointsAwarded.toPersianDigits()} امتیاز",
                        color = if (isSpecialKot) GoldHighlight else IvoryText,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    ScoreColumn("تیم شما", result.tricksTeamA, scoreTeamA, targetPoints, weWon)
                    ScoreColumn("تیم حریف", result.tricksTeamB, scoreTeamB, targetPoints, !weWon)
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "حاکم دست بعدی: $nextHakemName",
                    style = MaterialTheme.typography.bodyMedium,
                    color = IvoryTextMuted
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = onContinue,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RoyalGold,
                        contentColor = ObsidianGreen
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("next_hand_button")
                ) {
                    Text("شروع دست بعدی", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
fun MatchCompleteOverlay(
    summary: MatchSummary,
    onPlayAgain: () -> Unit,
    onBackToMenu: () -> Unit
) {
    val weWon = summary.winnerTeam == Team.TEAM_A
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(OverlayScrim),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 380.dp)
                .padding(20.dp),
            shape = RoundedCornerShape(28.dp),
            color = EmeraldSurface,
            border = BorderStroke(2.dp, if (weWon) GoldHighlight else DangerRed.copy(alpha = 0.7f)),
            shadowElevation = 28.dp
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Rounded.EmojiEvents,
                    contentDescription = null,
                    tint = if (weWon) GoldHighlight else IvoryTextMuted,
                    modifier = Modifier.size(56.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (weWon) "تبریک! قهرمان شدید" else "پایان مسابقه",
                    style = MaterialTheme.typography.displayMedium,
                    color = if (weWon) GoldHighlight else IvoryText
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (weWon) "تیم شما با اقتدار این بازی را برد." else "تیم حریف این مسابقه را پیروز شد.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = IvoryTextMuted,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(18.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(DeepEmerald)
                        .padding(vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    SummaryStat("تیم شما", summary.teamAScore.toPersianDigits(), if (weWon) SuccessEmerald else IvoryText)
                    SummaryStat("تیم حریف", summary.teamBScore.toPersianDigits(), if (!weWon) DangerRed else IvoryText)
                }
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    SummaryStat("دست‌ها", summary.handsPlayed.toPersianDigits(), GoldHighlight)
                    SummaryStat("کت‌ها", summary.kotsByTeamA.toPersianDigits(), GoldHighlight)
                    SummaryStat("زمان", ScoreManager.formatDurationPersian(summary.durationSeconds), IvoryText)
                }
                Spacer(modifier = Modifier.height(22.dp))
                Button(
                    onClick = onPlayAgain,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RoyalGold,
                        contentColor = ObsidianGreen
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("match_play_again_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("بازی جدید", style = MaterialTheme.typography.labelLarge)
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onBackToMenu,
                    border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("match_menu_button")
                ) {
                    Text("منوی اصلی", color = IvoryText, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun ScoreColumn(
    label: String,
    tricks: Int,
    matchScore: Int,
    targetPoints: Int,
    highlight: Boolean
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (highlight) EmeraldSurfaceElevated else DeepEmerald)
            .border(
                width = 1.dp,
                color = if (highlight) RoyalGold.copy(alpha = 0.7f) else Color.Transparent,
                shape = RoundedCornerShape(14.dp)
            )
            .padding(horizontal = 18.dp, vertical = 10.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = IvoryTextMuted)
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "${matchScore.toPersianDigits()} / ${targetPoints.toPersianDigits()}",
            style = MaterialTheme.typography.headlineMedium,
            color = if (highlight) GoldHighlight else IvoryText
        )
        Text(
            text = "${tricks.toPersianDigits()} دست گرفته",
            style = MaterialTheme.typography.labelSmall,
            color = IvoryTextMuted
        )
    }
}

@Composable
private fun SummaryStat(label: String, value: String, valueColor: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = valueColor
        )
        Text(label, style = MaterialTheme.typography.labelSmall, color = IvoryTextMuted)
    }
}
