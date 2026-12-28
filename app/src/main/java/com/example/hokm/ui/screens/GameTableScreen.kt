package com.example.hokm.ui.screens

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.SentimentSatisfiedAlt
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.hokm.engine.Card
import com.example.hokm.engine.GameMode
import com.example.hokm.engine.GamePhase
import com.example.hokm.engine.GameState
import com.example.hokm.engine.HokmPlayMode
import com.example.hokm.engine.PlayedCard
import com.example.hokm.engine.PlayerSeat
import com.example.hokm.engine.ReactionType
import com.example.hokm.engine.RuleEngine
import com.example.hokm.engine.Suit
import com.example.hokm.engine.Team
import com.example.hokm.engine.TurnTimerState
import com.example.hokm.engine.toPersianDigits
import com.example.hokm.ui.AnimationController
import com.example.hokm.ui.HokmUiState
import com.example.hokm.ui.components.AvatarBadge
import com.example.hokm.ui.components.FloatingReactionBubble
import com.example.hokm.ui.components.HandCompleteOverlay
import com.example.hokm.ui.components.HokmSelectionOverlay
import com.example.hokm.ui.components.HokmTableBackground
import com.example.hokm.ui.components.MatchCompleteOverlay
import com.example.hokm.ui.components.PlayingCardBack
import com.example.hokm.ui.components.PlayingCardView
import com.example.hokm.ui.components.ReactionDismissScrim
import com.example.hokm.ui.components.ReactionPickerPanel
import com.example.hokm.ui.components.SuitVectorIcon
import com.example.hokm.ui.components.TrumpCutOverlay
import com.example.hokm.ui.components.displayColor
import com.example.hokm.ui.components.rememberTableShakeOffset
import com.example.ui.theme.DeepEmerald
import com.example.ui.theme.EmeraldGlass
import com.example.ui.theme.EmeraldSurface
import com.example.ui.theme.GoldDeep
import com.example.ui.theme.GoldHighlight
import com.example.ui.theme.IvoryText
import com.example.ui.theme.IvoryTextMuted
import com.example.ui.theme.ObsidianGreen
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.SuccessEmerald
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun GameTableScreen(
    uiState: HokmUiState,
    soundEnabled: Boolean,
    singleTapPlay: Boolean,
    playerCustomAvatarPath: String?,
    animController: AnimationController,
    onCardTap: (Card) -> Unit,
    onCardSwipeUp: (Card) -> Unit,
    onSelectHokm: (Suit) -> Unit,
    onSelectPlayMode: (HokmPlayMode, Suit?) -> Unit = { mode, suit ->
        if (!mode.isNoTrump && suit != null) onSelectHokm(suit)
    },
    onToggleMute: () -> Unit,
    onOpenPauseMenu: () -> Unit,
    onOpenLastTrick: () -> Unit,
    onStartNextHand: () -> Unit,
    onPlayAgain: () -> Unit,
    onBackToMenu: () -> Unit,
    onRetryReconnect: () -> Unit = {},
    trumpCutEffectEnabled: Boolean = true,
    hapticFeedbackEnabled: Boolean = true,
    animationIntensity: Float = 1.0f,
    reducedMotion: Boolean = false,
    onToggleReactionPicker: (Boolean) -> Unit = {},
    onSelectReaction: (ReactionType) -> Unit = {},
    onDismissLeaveRoom: () -> Unit = {},
    onConfirmLeaveRoom: () -> Unit = onBackToMenu
) {
    val state = uiState.gameState ?: return
    val haptic = LocalHapticFeedback.current

    // Short tactile vibration when a genuine trump cut occurs (and user enabled haptics)
    LaunchedEffect(uiState.activeTrumpCutEvent?.eventId, hapticFeedbackEnabled) {
        if (uiState.activeTrumpCutEvent != null && hapticFeedbackEnabled) {
            runCatching { haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
        }
    }

    // Controlled table-ONLY damped shake (~310ms, low amplitude, never moves the Activity)
    val shakeOffset = rememberTableShakeOffset(
        cutEvent = uiState.activeTrumpCutEvent,
        enabled = trumpCutEffectEnabled && !reducedMotion,
        intensityMultiplier = animationIntensity,
        durationMs = animController.trumpCutShakeMs,
        maxAmplitudeDp = animController.trumpCutShakeAmplitudeDp
    )

    // Active displayed human perspective (Bluetooth Guest sees self at bottom; Host & Single Player see SOUTH)
    val viewerSeat = if (uiState.isBluetoothMatch) uiState.btMySeat else PlayerSeat.SOUTH
    val bottomHand = state.hands[viewerSeat].orEmpty()
    val partnerSeat = viewerSeat.partnerSeat()
    val rightSeat = viewerSeat.nextSeat()
    val leftSeat = partnerSeat.nextSeat()
    fun seatCardCount(seat: PlayerSeat): Int {
        return uiState.btHandCountsOverride?.get(seat) ?: state.hands[seat]?.size ?: 0
    }

    fun customPathFor(seat: PlayerSeat): String? = if (seat == viewerSeat) playerCustomAvatarPath else null
    fun remoteBitmapFor(seat: PlayerSeat): Bitmap? = if (seat != viewerSeat) uiState.btRemoteAvatarBitmaps[seat] else null

    val isMyTurn = if (uiState.isBluetoothMatch) {
        state.currentTurn == viewerSeat
    } else {
        state.isHumanTurn()
    }
    val isHumanPlaying = state.phase == GamePhase.PLAYING && isMyTurn && !uiState.isActionLocked && !uiState.btPausedByDisconnect
    val legalMoves = if (isHumanPlaying) RuleEngine.legalMoves(bottomHand, state.ledSuit) else bottomHand

    HokmTableBackground(showInnerOval = true) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .displayCutoutPadding()
                .offset(x = shakeOffset.first.dp, y = shakeOffset.second.dp)
        ) {
            val tableW = maxWidth
            val tableH = maxHeight
            val isNarrow = tableW < 380.dp

            // --- TOP HUD BAR ---
            GameTopHud(
                state = state,
                viewerTeam = viewerSeat.team,
                soundEnabled = soundEnabled,
                hasLastTrick = state.lastCompletedTrick != null,
                isReactionPickerOpen = uiState.showReactionPicker,
                onToggleMute = onToggleMute,
                onOpenLastTrick = onOpenLastTrick,
                onOpenPauseMenu = onOpenPauseMenu,
                onToggleReactionPicker = { onToggleReactionPicker(!uiState.showReactionPicker) },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )

            // --- NORTH / PARTNER SEAT ---
            NorthSeatArea(
                state = state,
                seat = partnerSeat,
                cardCount = seatCardCount(partnerSeat),
                isOnline = partnerSeat in uiState.btOnlineSeats,
                isHakemHighlighted = uiState.activeHakemCeremony?.hakemSeat == partnerSeat,
                overrideBitmap = remoteBitmapFor(partnerSeat),
                turnTimer = if (uiState.turnTimer.activeSeat == partnerSeat) uiState.turnTimer else null,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = if (isNarrow) 70.dp else 78.dp)
                    .testTag("seat_area_${partnerSeat.name.lowercase()}")
            )

            // --- RIGHT SEAT (Player to viewer's right / next Hakem & turn in Iranian Hokm) ---
            // Use physical AbsoluteAlignment so global RTL layout never swaps East (right) and West (left).
            SideSeatArea(
                state = state,
                seat = rightSeat,
                cardCount = seatCardCount(rightSeat),
                isRightSide = true,
                isOnline = rightSeat in uiState.btOnlineSeats,
                isHakemHighlighted = uiState.activeHakemCeremony?.hakemSeat == rightSeat,
                overrideBitmap = remoteBitmapFor(rightSeat),
                turnTimer = if (uiState.turnTimer.activeSeat == rightSeat) uiState.turnTimer else null,
                modifier = Modifier
                    .align(AbsoluteAlignment.CenterRight)
                    .absolutePadding(right = 6.dp, bottom = 74.dp)
                    .testTag("seat_area_${rightSeat.name.lowercase()}")
            )

            // --- LEFT SEAT (Player to viewer's left) ---
            SideSeatArea(
                state = state,
                seat = leftSeat,
                cardCount = seatCardCount(leftSeat),
                isRightSide = false,
                isOnline = leftSeat in uiState.btOnlineSeats,
                isHakemHighlighted = uiState.activeHakemCeremony?.hakemSeat == leftSeat,
                overrideBitmap = remoteBitmapFor(leftSeat),
                turnTimer = if (uiState.turnTimer.activeSeat == leftSeat) uiState.turnTimer else null,
                modifier = Modifier
                    .align(AbsoluteAlignment.CenterLeft)
                    .absolutePadding(left = 6.dp, bottom = 74.dp)
                    .testTag("seat_area_${leftSeat.name.lowercase()}")
            )

            // --- CENTER TRICK ARENA ---
            CenterTrickArena(
                state = state,
                viewerSeat = viewerSeat,
                trickWinnerFlashSeat = uiState.trickWinnerFlashSeat,
                isSweepingTrick = uiState.isSweepingTrick,
                trumpCutCardId = if (trumpCutEffectEnabled) uiState.activeTrumpCutEvent?.card?.id else null,
                animController = animController,
                cardWidth = (tableW * 0.195f).coerceIn(60.dp, 86.dp),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(bottom = 72.dp)
            )

            // --- TRUMP CUT («بُریدم!») GOLDEN EFFECT OVERLAY ---
            if (trumpCutEffectEnabled) {
                uiState.activeTrumpCutEvent?.let { cutEvent ->
                    key(cutEvent.eventId) {
                        TrumpCutOverlay(
                            event = cutEvent,
                            intensityMultiplier = animationIntensity,
                            reducedMotion = reducedMotion,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size((tableW * 0.85f).coerceAtMost(320.dp))
                                .padding(bottom = 72.dp)
                                .zIndex(18f)
                        )
                    }
                }
            }

            // --- FLOATING 3D REACTION BUBBLES BESIDE EACH SEAT AVATAR ---
            uiState.activeReactions[partnerSeat]?.let { rx ->
                key(rx.eventId) {
                    FloatingReactionBubble(
                        reaction = rx,
                        stickerSize = 52.dp,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = if (isNarrow) 78.dp else 86.dp, start = 148.dp)
                            .zIndex(24f)
                    )
                }
            }
            uiState.activeReactions[rightSeat]?.let { rx ->
                key(rx.eventId) {
                    FloatingReactionBubble(
                        reaction = rx,
                        stickerSize = 52.dp,
                        modifier = Modifier
                            .align(AbsoluteAlignment.CenterRight)
                            .absolutePadding(right = 68.dp, bottom = 104.dp)
                            .zIndex(24f)
                    )
                }
            }
            uiState.activeReactions[leftSeat]?.let { rx ->
                key(rx.eventId) {
                    FloatingReactionBubble(
                        reaction = rx,
                        stickerSize = 52.dp,
                        modifier = Modifier
                            .align(AbsoluteAlignment.CenterLeft)
                            .absolutePadding(left = 68.dp, bottom = 104.dp)
                            .zIndex(24f)
                    )
                }
            }
            uiState.activeReactions[viewerSeat]?.let { rx ->
                key(rx.eventId) {
                    FloatingReactionBubble(
                        reaction = rx,
                        stickerSize = 56.dp,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = (tableH * 0.255f).coerceIn(176.dp, 224.dp), start = 112.dp)
                            .zIndex(24f)
                    )
                }
            }

            // --- DEALING DECK ANIMATION ---
            if (state.phase == GamePhase.DEALING_INITIAL || state.phase == GamePhase.DEALING_REMAINING) {
                DealingDeckOverlay(
                    isRemaining = state.phase == GamePhase.DEALING_REMAINING,
                    reducedMotion = reducedMotion,
                    durationMs = if (state.phase == GamePhase.DEALING_REMAINING) {
                        animController.dealRemainingMs
                    } else {
                        animController.dealInitialMs
                    },
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(bottom = 72.dp)
                        .zIndex(15f)
                )
            }

            // --- 30-SECOND RECONNECT / AI TAKEOVER NOTICE BANNER ---
            AnimatedVisibility(
                visible = uiState.btReconnectNotice != null && !uiState.btPausedByDisconnect,
                enter = fadeIn(tween(220)),
                exit = fadeOut(tween(220)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = if (isNarrow) 136.dp else 148.dp, start = 16.dp, end = 16.dp)
                    .zIndex(26f)
            ) {
                val notice = uiState.btReconnectNotice.orEmpty()
                val maxRemainingSec = uiState.btDisconnectedSeats.values.maxOrNull() ?: 0
                val displayText = if (uiState.btDisconnectedSeats.isNotEmpty() && maxRemainingSec > 0) {
                    "$notice (${maxRemainingSec.toPersianDigits()} ثانیه)"
                } else {
                    notice
                }
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = ObsidianGreen.copy(alpha = 0.94f),
                    border = BorderStroke(1.2.dp, GoldHighlight.copy(alpha = 0.85f)),
                    shadowElevation = 10.dp,
                    modifier = Modifier.testTag("bt_reconnect_notice_banner")
                ) {
                    Text(
                        text = displayText,
                        style = MaterialTheme.typography.labelMedium,
                        color = GoldHighlight,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }

            // --- HOKM SELECTION OVERLAY (HUMAN HAKEM) ---
            AnimatedVisibility(
                visible = state.phase == GamePhase.CHOOSING_HOKM && isMyTurn && !uiState.btPausedByDisconnect,
                enter = fadeIn(tween(220)) + scaleIn(initialScale = 0.9f),
                exit = fadeOut(tween(180)) + scaleOut(targetScale = 0.92f),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(bottom = 66.dp)
            ) {
                HokmSelectionOverlay(
                    handFive = bottomHand,
                    hakemName = state.seatName(state.hakemSeat),
                    onSelectSuit = onSelectHokm,
                    enabledSpecialModes = state.enabledSpecialModes,
                    onSelectPlayMode = onSelectPlayMode
                )
            }

            // --- STATUS PILL ABOVE PLAYER HAND ---
            if (state.statusMessage.isNotEmpty() && state.phase != GamePhase.CHOOSING_HOKM) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = EmeraldGlass,
                    border = BorderStroke(0.8.dp, RoyalGold.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = (tableH * 0.255f).coerceIn(176.dp, 224.dp))
                ) {
                    Text(
                        text = uiState.transientToast ?: state.statusMessage,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (uiState.transientToast != null) Color(0xFFFFD166) else IvoryText,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // --- SOUTH / HUMAN SEAT BADGE + INTERACTIVE HAND FAN ---
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Active human info chip
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(bottom = 4.dp)
                ) {
                    val viewerIsActiveTurn = state.currentTurn == viewerSeat && state.phase == GamePhase.PLAYING
                    AvatarBadge(
                        avatarId = state.seatProfiles[viewerSeat]?.avatarId ?: 0,
                        size = 34.dp,
                        isActiveTurn = viewerIsActiveTurn,
                        isHakem = state.hakemSeat == viewerSeat,
                        isHakemHighlighted = uiState.activeHakemCeremony?.hakemSeat == viewerSeat,
                        customAvatarPath = customPathFor(viewerSeat),
                        turnTimer = if (viewerIsActiveTurn && uiState.turnTimer.activeSeat == viewerSeat) uiState.turnTimer else null
                    )
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = EmeraldGlass,
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (state.currentTurn == viewerSeat) RoyalGold else RoyalGold.copy(alpha = 0.25f)
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = state.seatName(viewerSeat),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (state.currentTurn == viewerSeat) GoldHighlight else IvoryText
                            )
                            if (state.hakemSeat == viewerSeat) {
                                Text(
                                    text = "• حاکم",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RoyalGold
                                )
                            }
                            if (isHumanPlaying && !singleTapPlay && uiState.selectedCard != null) {
                                Text(
                                    text = "• دوباره لمس کنید",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SuccessEmerald
                                )
                            }
                        }
                    }
                }

                // Fanned Interactive Playing Card Hand
                HumanHandFan(
                    cards = bottomHand,
                    hokmSuit = if (state.playMode.isNoTrump) null else state.hokmSuit,
                    legalMoves = legalMoves,
                    isInteractive = isHumanPlaying,
                    selectedCard = uiState.selectedCard,
                    availableWidth = tableW - 12.dp,
                    onCardTap = onCardTap,
                    onCardSwipeUp = onCardSwipeUp
                )
            }

            // --- HOKM SELECTED CELEBRATION BANNER ---
            AnimatedVisibility(
                visible = uiState.hokmBannerSuit != null,
                enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.7f, animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)),
                exit = fadeOut(tween(260)) + scaleOut(targetScale = 1.15f),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(bottom = 80.dp)
                    .zIndex(20f)
            ) {
                uiState.hokmBannerSuit?.let { suit ->
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = ObsidianGreen.copy(alpha = 0.94f),
                        border = BorderStroke(2.dp, GoldHighlight),
                        shadowElevation = 24.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SuitVectorIcon(
                                suit = suit,
                                color = suit.displayColor(onDarkBackground = true),
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = "حکم: ${suit.persianName}",
                                style = MaterialTheme.typography.displayMedium,
                                color = GoldHighlight
                            )
                        }
                    }
                }
            }

            // --- HAKEM SELECTION CEREMONY BANNER ---
            AnimatedVisibility(
                visible = uiState.activeHakemCeremony != null && uiState.hokmBannerSuit == null,
                enter = fadeIn(tween(240)) + scaleIn(
                    initialScale = 0.82f,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)
                ),
                exit = fadeOut(tween(260)) + scaleOut(targetScale = 1.08f),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(bottom = 148.dp)
                    .zIndex(21f)
            ) {
                uiState.activeHakemCeremony?.let { ceremony ->
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = ObsidianGreen.copy(alpha = 0.94f),
                        border = BorderStroke(1.8.dp, GoldHighlight),
                        shadowElevation = 20.dp,
                        modifier = Modifier.testTag("hakem_ceremony_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WorkspacePremium,
                                contentDescription = "تاج حاکم",
                                tint = GoldHighlight,
                                modifier = Modifier.size(30.dp)
                            )
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "حاکم انتخاب شد",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = GoldHighlight
                                )
                                Text(
                                    text = ceremony.hakemName,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = IvoryText
                                )
                            }
                        }
                    }
                }
            }

            // --- 12-STICKER 3D REACTION PICKER PANEL ---
            if (uiState.showReactionPicker) {
                ReactionDismissScrim(onDismiss = { onToggleReactionPicker(false) })
            }
            ReactionPickerPanel(
                visible = uiState.showReactionPicker,
                cooldownRemainingMs = uiState.reactionCooldownRemainingMs,
                onSelect = onSelectReaction,
                onDismiss = { onToggleReactionPicker(false) },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 66.dp, end = 12.dp)
                    .zIndex(30f)
            )

            // --- HAND COMPLETE OVERLAY ---
            if (state.phase == GamePhase.HAND_COMPLETE && state.lastHandResult != null) {
                HandCompleteOverlay(
                    result = state.lastHandResult,
                    scoreTeamA = state.scoreTeamA,
                    scoreTeamB = state.scoreTeamB,
                    targetPoints = state.targetMatchPoints,
                    nextHakemName = state.seatName(state.hakemSeat),
                    reducedMotion = reducedMotion,
                    viewerTeam = viewerSeat.team,
                    onContinue = onStartNextHand
                )
            }

            // --- MATCH COMPLETE OVERLAY ---
            if (state.phase == GamePhase.MATCH_COMPLETE && uiState.matchSummary != null) {
                MatchCompleteOverlay(
                    summary = uiState.matchSummary,
                    viewerTeam = viewerSeat.team,
                    onPlayAgain = onPlayAgain,
                    onBackToMenu = onBackToMenu
                )
            }

            // --- BLUETOOTH DISCONNECT / RECONNECT PAUSE OVERLAY ---
            if (uiState.btPausedByDisconnect) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xD804100C))
                        .zIndex(40f),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = EmeraldSurface,
                        border = BorderStroke(1.6.dp, RoyalGold),
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text("ارتباط بلوتوث قطع شد", style = MaterialTheme.typography.headlineMedium, color = GoldHighlight)
                            Text(
                                text = uiState.btDisconnectMessage
                                    ?: "وضعیت فعلی بازی ذخیره و متوقف شده است. برای ادامه از همین مرحله دوباره متصل شوید.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = IvoryTextMuted
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                androidx.compose.material3.Button(
                                    onClick = onRetryReconnect,
                                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                        containerColor = RoyalGold,
                                        contentColor = ObsidianGreen
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.height(48.dp).testTag("game_bt_reconnect_button")
                                ) {
                                    Text("اتصال مجدد", style = MaterialTheme.typography.labelLarge)
                                }
                                androidx.compose.material3.OutlinedButton(
                                    onClick = onBackToMenu,
                                    border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.5f)),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.height(48.dp).testTag("game_bt_exit_button")
                                ) {
                                    Text("خروج به منو", color = IvoryText, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }
            }

            if (uiState.showLeaveRoomConfirm) {
                LeaveRoomConfirmDialog(
                    onDismiss = onDismissLeaveRoom,
                    onConfirm = onConfirmLeaveRoom
                )
            }
        }
    }
}

@Composable
private fun GameTopHud(
    state: GameState,
    viewerTeam: Team = Team.TEAM_A,
    soundEnabled: Boolean,
    hasLastTrick: Boolean,
    isReactionPickerOpen: Boolean,
    onToggleMute: () -> Unit,
    onOpenLastTrick: () -> Unit,
    onOpenPauseMenu: () -> Unit,
    onToggleReactionPicker: () -> Unit,
    modifier: Modifier = Modifier
) {
    val myTeam = viewerTeam
    val opponentTeam = viewerTeam.opponent()
    val myTricks = state.teamTricks(myTeam)
    val myScore = state.teamScore(myTeam)
    val oppTricks = state.teamTricks(opponentTeam)
    val oppScore = state.teamScore(opponentTeam)

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = EmeraldGlass,
        border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.38f)),
        shadowElevation = 6.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Pause / Menu icon button (48dp touch target)
            IconButton(
                onClick = onOpenPauseMenu,
                modifier = Modifier.testTag("game_pause_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Menu,
                    contentDescription = "منوی بازی",
                    tint = GoldHighlight,
                    modifier = Modifier.size(22.dp)
                )
            }

            // Team Score & Live Tricks Pill (strictly relative to viewerTeam)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.weight(1f)
            ) {
                TeamScoreBlock(
                    label = "ما",
                    tricks = myTricks,
                    matchScore = myScore,
                    accent = SuccessEmerald,
                    testTag = "hud_my_team_score",
                    modifier = Modifier.weight(1f)
                )

                // Center Hokm Suit or Special Mode Crest
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = when {
                        state.playMode.isNoTrump -> DeepEmerald
                        state.hokmSuit != null -> Color(0xFFFCF9F0)
                        else -> DeepEmerald
                    },
                    border = BorderStroke(1.3.dp, RoyalGold),
                    modifier = Modifier
                        .width(if (state.playMode.isNoTrump) 58.dp else 50.dp)
                        .testTag("hud_hokm_crest")
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 4.dp, horizontal = 3.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        when {
                            state.playMode.isNoTrump -> {
                                Text(
                                    text = state.playMode.shortBadge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GoldHighlight,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1
                                )
                                Text(
                                    text = "بی‌حکم",
                                    fontSize = 9.sp,
                                    color = IvoryTextMuted,
                                    maxLines = 1
                                )
                            }
                            state.hokmSuit != null -> {
                                SuitVectorIcon(
                                    suit = state.hokmSuit,
                                    color = state.hokmSuit.displayColor(onDarkBackground = false),
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = state.hokmSuit.persianName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = state.hokmSuit.displayColor(onDarkBackground = false),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            else -> {
                                Icon(
                                    imageVector = Icons.Rounded.WorkspacePremium,
                                    contentDescription = "در انتظار حکم",
                                    tint = RoyalGold,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "حکم",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GoldHighlight
                                )
                            }
                        }
                    }
                }

                TeamScoreBlock(
                    label = "حریف",
                    tricks = oppTricks,
                    matchScore = oppScore,
                    accent = Color(0xFFFF7B7B),
                    testTag = "hud_opponent_team_score",
                    modifier = Modifier.weight(1f)
                )
            }

            // Quick action icons (Emoji Reactions + Last Trick + Sound)
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onToggleReactionPicker,
                    modifier = Modifier.testTag("game_emoji_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SentimentSatisfiedAlt,
                        contentDescription = "واکنش ایموجی",
                        tint = if (isReactionPickerOpen) GoldHighlight else IvoryText,
                        modifier = Modifier.size(21.dp)
                    )
                }
                IconButton(
                    onClick = onOpenLastTrick,
                    enabled = hasLastTrick,
                    modifier = Modifier.testTag("game_last_trick_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = "مشاهده دست قبلی",
                        tint = if (hasLastTrick) IvoryText else IvoryTextMuted.copy(alpha = 0.35f),
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onToggleMute,
                    modifier = Modifier.testTag("game_mute_button")
                ) {
                    Icon(
                        imageVector = if (soundEnabled) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                        contentDescription = "تغییر وضعیت صدا",
                        tint = if (soundEnabled) GoldHighlight else IvoryTextMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TeamScoreBlock(
    label: String,
    tricks: Int,
    matchScore: Int,
    accent: Color,
    testTag: String = "",
    modifier: Modifier = Modifier
) {
    Column(
        modifier = if (testTag.isNotEmpty()) modifier.testTag(testTag) else modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "$label: ${matchScore.toPersianDigits()}",
            style = MaterialTheme.typography.labelSmall,
            color = IvoryTextMuted,
            maxLines = 1
        )
        Text(
            text = "${tricks.toPersianDigits()}/۷",
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = accent,
            maxLines = 1
        )
    }
}

@Composable
private fun NorthSeatArea(
    state: GameState,
    seat: PlayerSeat,
    cardCount: Int,
    isOnline: Boolean = false,
    isHakemHighlighted: Boolean = false,
    overrideBitmap: Bitmap? = null,
    turnTimer: TurnTimerState? = null,
    modifier: Modifier = Modifier
) {
    val isTurn = state.currentTurn == seat && state.phase == GamePhase.PLAYING
    val isHakem = state.hakemSeat == seat
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AvatarBadge(
                avatarId = state.seatProfiles[seat]?.avatarId ?: 1,
                size = 38.dp,
                isActiveTurn = isTurn,
                isHakem = isHakem,
                isHakemHighlighted = isHakemHighlighted,
                overrideBitmap = overrideBitmap,
                turnTimer = if (isTurn) turnTimer else null
            )
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = EmeraldGlass,
                border = BorderStroke(
                    width = if (isTurn) 1.4.dp else 0.8.dp,
                    color = if (isTurn) GoldHighlight else RoyalGold.copy(alpha = 0.25f)
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (isOnline) {
                        Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(SuccessEmerald))
                    }
                    Text(
                        text = "${state.seatName(seat)} (${cardCount.toPersianDigits()})",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isTurn) GoldHighlight else IvoryText
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        // Compact fanned card backs for partner
        val visibleBacks = cardCount.coerceAtMost(9)
        if (visibleBacks > 0) {
            Box(
                modifier = Modifier.width((visibleBacks * 11 + 26).dp),
                contentAlignment = Alignment.Center
            ) {
                for (i in 0 until visibleBacks) {
                    val mid = (visibleBacks - 1) / 2f
                    val delta = i - mid
                    PlayingCardBack(
                        modifier = Modifier
                            .width(28.dp)
                            .offset(x = (delta * 10f).dp, y = (abs(delta) * 0.9f).dp)
                            .rotate(delta * 2.5f),
                        elevation = 2.dp
                    )
                }
            }
        }
    }
}

@Composable
private fun SideSeatArea(
    state: GameState,
    seat: PlayerSeat,
    cardCount: Int,
    isRightSide: Boolean,
    isOnline: Boolean = false,
    isHakemHighlighted: Boolean = false,
    overrideBitmap: Bitmap? = null,
    turnTimer: TurnTimerState? = null,
    modifier: Modifier = Modifier
) {
    val isTurn = state.currentTurn == seat && state.phase == GamePhase.PLAYING
    val isHakem = state.hakemSeat == seat
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AvatarBadge(
            avatarId = state.seatProfiles[seat]?.avatarId ?: 2,
            size = 38.dp,
            isActiveTurn = isTurn,
            isHakem = isHakem,
            isHakemHighlighted = isHakemHighlighted,
            overrideBitmap = overrideBitmap,
            turnTimer = if (isTurn) turnTimer else null
        )
        Spacer(modifier = Modifier.height(4.dp))
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = EmeraldGlass,
            border = BorderStroke(
                width = if (isTurn) 1.3.dp else 0.7.dp,
                color = if (isTurn) GoldHighlight else RoyalGold.copy(alpha = 0.25f)
            )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (isOnline) {
                    Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(SuccessEmerald))
                }
                Text(
                    text = state.seatName(seat),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isTurn) GoldHighlight else IvoryText,
                    maxLines = 1
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        // Stacked vertical mini card back showing remaining card count badge
        val stackCount = cardCount.coerceIn(0, 6)
        if (stackCount > 0) {
            Box(contentAlignment = Alignment.Center) {
                for (i in 0 until stackCount) {
                    PlayingCardBack(
                        modifier = Modifier
                            .width(26.dp)
                            .offset(y = (i * 2.5f).dp)
                            .rotate(if (isRightSide) -8f else 8f),
                        elevation = 2.dp
                    )
                }
                Box(
                    modifier = Modifier
                        .offset(y = (stackCount * 1.2f).dp)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(ObsidianGreen.copy(alpha = 0.9f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = cardCount.toPersianDigits(),
                        style = MaterialTheme.typography.labelSmall,
                        color = GoldHighlight,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun CenterTrickArena(
    state: GameState,
    viewerSeat: PlayerSeat,
    trickWinnerFlashSeat: PlayerSeat?,
    isSweepingTrick: Boolean,
    trumpCutCardId: String?,
    animController: AnimationController,
    cardWidth: Dp,
    modifier: Modifier = Modifier
) {
    val arenaSize = cardWidth * 3.1f
    val partner = viewerSeat.partnerSeat()
    val rightSeat = viewerSeat.nextSeat()
    val leftSeat = partner.nextSeat()

    val sweepTargetOffset: Pair<Dp, Dp> = when (trickWinnerFlashSeat) {
        viewerSeat -> 0.dp to 190.dp
        partner -> 0.dp to (-190).dp
        rightSeat -> 170.dp to 0.dp
        leftSeat -> (-170).dp to 0.dp
        else -> 0.dp to 0.dp
    }

    val sweepX by animateDpAsState(
        targetValue = if (isSweepingTrick) sweepTargetOffset.first else 0.dp,
        animationSpec = tween(animController.trickSweepMs.toInt()),
        label = "sweep_x"
    )
    val sweepY by animateDpAsState(
        targetValue = if (isSweepingTrick) sweepTargetOffset.second else 0.dp,
        animationSpec = tween(animController.trickSweepMs.toInt()),
        label = "sweep_y"
    )
    val sweepAlpha by animateFloatAsState(
        targetValue = if (isSweepingTrick) 0f else 1f,
        animationSpec = tween(animController.trickSweepMs.toInt()),
        label = "sweep_alpha"
    )

    // Keep trick diamond layout strictly LTR so West is left and East is right
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
            modifier = modifier
                .size(arenaSize)
                .offset(x = sweepX, y = sweepY)
                .alpha(sweepAlpha),
            contentAlignment = Alignment.Center
        ) {
            state.currentTrick.forEachIndexed { index, played ->
                key(played.card.id, played.seat) {
                    val targetOffset: Pair<Dp, Dp> = when (played.seat) {
                        viewerSeat -> 0.dp to (cardWidth * 0.56f)
                        partner -> 0.dp to (-cardWidth * 0.56f)
                        rightSeat -> (cardWidth * 0.70f) to 0.dp
                        else -> (-cardWidth * 0.70f) to 0.dp
                    }
                    val startOffset: Pair<Dp, Dp> = when (played.seat) {
                        viewerSeat -> 0.dp to 180.dp
                        partner -> 0.dp to (-180).dp
                        rightSeat -> 180.dp to 0.dp
                        else -> (-180).dp to 0.dp
                    }

                    val isCutCard = trumpCutCardId != null && played.card.id == trumpCutCardId
                    val progress = remember { Animatable(0f) }
                    LaunchedEffect(Unit) {
                        progress.animateTo(
                            targetValue = 1f,
                            animationSpec = spring(
                                dampingRatio = if (isCutCard) 0.58f else 0.76f,
                                stiffness = if (isCutCard) Spring.StiffnessMedium else Spring.StiffnessMediumLow
                            )
                        )
                    }

                    val currentX = startOffset.first + (targetOffset.first - startOffset.first) * progress.value
                    val currentY = startOffset.second + (targetOffset.second - startOffset.second) * progress.value
                    val isWinnerCard = trickWinnerFlashSeat == played.seat || isCutCard
                    val cardScale by animateFloatAsState(
                        targetValue = if (isCutCard) 1.15f else if (isWinnerCard) 1.12f else 1f,
                        animationSpec = spring(dampingRatio = 0.6f),
                        label = "winner_scale"
                    )
                    val rot = animController.restingRotation(played.seat, played.card.id.hashCode())

                    PlayingCardView(
                        card = played.card,
                        isHokm = !state.playMode.isNoTrump && played.card.suit == state.hokmSuit,
                        isWinningGlow = isWinnerCard,
                        elevation = if (isWinnerCard) 16.dp else 8.dp,
                        modifier = Modifier
                            .zIndex(if (isCutCard) 12f else if (isWinnerCard) 10f else index.toFloat())
                            .width(cardWidth)
                            .offset(x = currentX, y = currentY)
                            .scale(cardScale * (0.78f + 0.22f * progress.value))
                            .rotate(rot)
                    )
                }
            }
        }
    }
}

@Composable
private fun DealingDeckOverlay(
    isRemaining: Boolean,
    reducedMotion: Boolean = false,
    durationMs: Long = 1480L,
    modifier: Modifier = Modifier
) {
    val animProgress = remember(isRemaining, reducedMotion) { Animatable(0f) }
    LaunchedEffect(isRemaining, reducedMotion, durationMs) {
        if (!reducedMotion) {
            animProgress.snapTo(0f)
            animProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = durationMs.toInt().coerceIn(700, 2200),
                    easing = FastOutSlowInEasing
                )
            )
        }
    }

    val targets = remember {
        listOf(
            0f to 165f,    // South (viewer)
            150f to 0f,    // East (right)
            0f to -165f,   // North (partner)
            -150f to 0f    // West (left)
        )
    }

    Column(
        modifier = modifier.testTag("dealing_deck_overlay"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(width = 320.dp, height = 340.dp),
            contentAlignment = Alignment.Center
        ) {
            // Subtle shadow under center royal deck
            Box(
                modifier = Modifier
                    .size(width = 76.dp, height = 104.dp)
                    .offset(y = 6.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.Black.copy(alpha = 0.28f))
            )

            // Flying staggered card backs from center deck to each seat
            if (!reducedMotion) {
                val p = animProgress.value
                val totalFlights = if (isRemaining) 12 else 8
                val startStep = if (isRemaining) 0.056f else 0.085f
                for (idx in 0 until totalFlights) {
                    val start = idx * startStep
                    val span = 0.34f
                    val localT = ((p - start) / span).coerceIn(0f, 1f)
                    if (localT > 0.01f && localT < 0.99f) {
                        val eased = FastOutSlowInEasing.transform(localT)
                        val target = targets[idx % 4]
                        val settleScale = if (localT > 0.80f) {
                            1.0f - (localT - 0.80f) * 0.45f
                        } else {
                            0.90f + 0.14f * eased
                        }
                        val fadeAlpha = when {
                            localT < 0.10f -> localT / 0.10f
                            localT > 0.84f -> (1f - localT) / 0.16f
                            else -> 1f
                        }.coerceIn(0f, 1f)
                        val rot = (if (idx % 2 == 0) 1f else -1f) * (10f * (1f - eased))

                        PlayingCardBack(
                            modifier = Modifier
                                .width(54.dp)
                                .graphicsLayer {
                                    translationX = target.first * eased * density
                                    translationY = target.second * eased * density
                                    scaleX = settleScale
                                    scaleY = settleScale
                                    rotationZ = rot
                                    alpha = fadeAlpha
                                    shadowElevation = (12f - 4f * eased) * density
                                },
                            elevation = 8.dp
                        )
                    }
                }
            }

            // Center deck stack
            PlayingCardBack(
                modifier = Modifier
                    .width(68.dp)
                    .offset(x = (-3).dp, y = (-3).dp)
                    .rotate(-4f),
                elevation = 8.dp
            )
            PlayingCardBack(
                modifier = Modifier
                    .width(68.dp)
                    .rotate(3f),
                elevation = 12.dp
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = ObsidianGreen.copy(alpha = 0.88f),
            border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.65f))
        ) {
            Text(
                text = if (isRemaining) "پخش ۸ کارت باقی‌مانده..." else "پخش ۵ کارت اولیه...",
                style = MaterialTheme.typography.labelMedium,
                color = GoldHighlight,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
            )
        }
    }
}

/**
 * Interactive arched playing card hand fan with smart dynamic spacing so
 * all 13 cards stay sharp, distinguishable, and comfortably tappable on any phone width.
 */
@Composable
private fun HumanHandFan(
    cards: List<Card>,
    hokmSuit: Suit?,
    legalMoves: List<Card>,
    isInteractive: Boolean,
    selectedCard: Card?,
    availableWidth: Dp,
    onCardTap: (Card) -> Unit,
    onCardSwipeUp: (Card) -> Unit
) {
    if (cards.isEmpty()) {
        Spacer(modifier = Modifier.height(110.dp))
        return
    }

    val density = LocalDensity.current
    val count = cards.size
    val cardWidth = when {
        availableWidth < 350.dp -> 64.dp
        availableWidth < 430.dp -> 72.dp
        else -> 80.dp
    }
    val maxSpan = (availableWidth - cardWidth - 10.dp).coerceAtLeast(10.dp)
    val step = if (count <= 1) 0.dp else (maxSpan / (count - 1)).coerceAtMost(46.dp)
    val fanWidth = cardWidth + step * (count - 1)
    val fanHeight = (cardWidth.value / 0.705f + 44f).dp

    // Arrange hand LTR cleanly with grouped suits
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(fanHeight),
            contentAlignment = Alignment.BottomCenter
        ) {
            Box(modifier = Modifier.width(fanWidth).height(fanHeight)) {
                cards.forEachIndexed { index, card ->
                    key(card.id) {
                        val isLegal = !isInteractive || card in legalMoves
                        val isSelected = selectedCard == card
                        val mid = (count - 1) / 2f
                        val delta = index - mid
                        val archOffset = (abs(delta) * abs(delta) * 0.55f).dp
                        val liftY by animateDpAsState(
                            targetValue = when {
                                isSelected -> (-26).dp
                                isInteractive && isLegal -> (-4).dp
                                else -> 4.dp
                            },
                            animationSpec = spring(
                                dampingRatio = 0.72f,
                                stiffness = Spring.StiffnessMedium
                            ),
                            label = "card_lift_${card.id}"
                        )
                        val rot = if (isSelected) 0f else (delta * if (count > 8) 1.5f else 2.4f)
                        val scale by animateFloatAsState(
                            targetValue = if (isSelected) 1.12f else 1f,
                            animationSpec = spring(dampingRatio = 0.68f),
                            label = "card_scale_${card.id}"
                        )
                        val startX = step * index
                        val swipeThresholdPx = with(density) { 46.dp.toPx() }

                        PlayingCardView(
                            card = card,
                            isHokm = card.suit == hokmSuit,
                            isSelected = isSelected,
                            isDimmed = isInteractive && !isLegal,
                            elevation = if (isSelected) 14.dp else 5.dp,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .offset(x = startX, y = archOffset + liftY)
                                .zIndex(if (isSelected) 50f else index.toFloat())
                                .width(cardWidth)
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                    rotationZ = rot
                                }
                                .pointerInput(card, isInteractive, isLegal) {
                                    if (!isInteractive || !isLegal) return@pointerInput
                                    var totalDrag = 0f
                                    detectVerticalDragGestures(
                                        onDragStart = { totalDrag = 0f },
                                        onVerticalDrag = { _, dragAmount ->
                                            totalDrag += dragAmount
                                        },
                                        onDragEnd = {
                                            if (totalDrag < -swipeThresholdPx) {
                                                onCardSwipeUp(card)
                                            }
                                        }
                                    )
                                }
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    enabled = isInteractive,
                                    onClick = { onCardTap(card) }
                                )
                                .testTag("hand_card_${card.id}")
                        )
                    }
                }
            }
        }
    }
}
