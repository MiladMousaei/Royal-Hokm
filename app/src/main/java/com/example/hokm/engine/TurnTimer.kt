package com.example.hokm.engine

import com.example.hokm.bluetooth.BtRoomMode

/**
 * Color progression tiers for the 40-second royal turn timer ring.
 */
enum class TimerColorTier {
    GREEN,   // 40s .. 25s
    GOLD,    // 24s .. 13s
    ORANGE,  // 12s .. 6s
    RED      // 5s .. 0s (urgent countdown zone)
}

/**
 * Immutable snapshot of the active player's turn timer.
 *
 * Strict UX rules enforced here:
 * - Total duration is exactly 40 seconds ([TURN_DURATION_MS]).
 * - In the first 35 seconds (40..6s remaining), ONLY the ring drains — NO number is shown.
 * - In the final 5 seconds (5..1s remaining), the ring turns RED and the countdown digit is shown.
 */
data class TurnTimerState(
    val activeSeat: PlayerSeat? = null,
    val remainingMs: Long = TURN_DURATION_MS,
    val totalMs: Long = TURN_DURATION_MS,
    val isRunning: Boolean = false
) {
    val progress: Float
        get() = if (totalMs <= 0L) 0f else (remainingMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)

    /**
     * Ceiling seconds remaining: 40_000ms -> 40, 5_000ms -> 5, 4_001ms -> 5, 1_000ms -> 1, 0ms -> 0.
     */
    val remainingSecondsCeil: Int
        get() = if (remainingMs <= 0L) 0 else (((remainingMs + 999L) / 1000L).toInt()).coerceIn(0, TURN_DURATION_SECONDS)

    val isUrgent: Boolean
        get() = isRunning && activeSeat != null && remainingSecondsCeil in 1..COUNTDOWN_DISPLAY_THRESHOLD_SECONDS

    /** True ONLY during the final 5 seconds (5 down to 1). Always false in the first 35 seconds. */
    val shouldShowCountdownNumber: Boolean
        get() = isUrgent

    val colorTier: TimerColorTier
        get() = when {
            remainingSecondsCeil <= COUNTDOWN_DISPLAY_THRESHOLD_SECONDS -> TimerColorTier.RED
            remainingSecondsCeil <= 12 -> TimerColorTier.ORANGE
            remainingSecondsCeil <= 24 -> TimerColorTier.GOLD
            else -> TimerColorTier.GREEN
        }

    companion object {
        const val TURN_DURATION_SECONDS = 40
        const val TURN_DURATION_MS = TURN_DURATION_SECONDS * 1_000L
        const val COUNTDOWN_DISPLAY_THRESHOLD_SECONDS = 5
        const val TICK_INTERVAL_MS = 100L
    }
}

/**
 * Pure, deterministic helpers connecting the turn timer directly to [RuleEngine] and game modes.
 */
object TurnAutoPlaySelector {

    /**
     * Returns whether the 40-second human turn timer should run for the current [state].
     * - Single Player: runs ONLY for the human seat (AI continues playing at its normal speed).
     * - Bluetooth 4P Real: runs for all human seats (seats replaced by AI skip the timer).
     * - Bluetooth 2P + 2AI: runs ONLY for the human seats.
     */
    fun shouldRunTimerForState(
        state: GameState,
        isBluetoothMatch: Boolean,
        btRoomMode: BtRoomMode,
        aiReplacedSeats: Set<PlayerSeat> = emptySet()
    ): Boolean {
        if (state.phase != GamePhase.PLAYING) return false
        if (state.currentTurn in aiReplacedSeats) return false
        return if (isBluetoothMatch) {
            when (btRoomMode) {
                BtRoomMode.FOUR_PLAYER_REAL -> state.seatProfiles[state.currentTurn]?.isHuman ?: true
                BtRoomMode.TWO_PLAYER_AI ->
                    state.currentTurn == PlayerSeat.SOUTH ||
                        (state.currentTurn in btRoomMode.remoteSeats && (state.seatProfiles[state.currentTurn]?.isHuman ?: true))
            }
        } else {
            state.isHumanTurn()
        }
    }

    /**
     * Picks a guaranteed legal card for [seat] when its 40-second turn timer expires.
     * Strictly uses [RuleEngine.legalMoves] so suit-following rules are never violated.
     * Prefers the lowest-rank legal card so timeout auto-play is safe and predictable.
     */
    fun selectLegalCard(state: GameState, seat: PlayerSeat): Card? {
        if (state.phase != GamePhase.PLAYING || state.currentTurn != seat) return null
        val hand = state.hands[seat].orEmpty()
        if (hand.isEmpty()) return null
        val legal = RuleEngine.legalMoves(hand, state.ledSuit)
        if (legal.isEmpty()) return null
        val hokm = if (state.playMode.isNoTrump) null else state.hokmSuit
        return legal.minWithOrNull(
            compareBy<Card> { if (hokm != null && it.suit == hokm) 1 else 0 }
                .thenBy { RuleEngine.cardStrength(it.rank, state.playMode) }
        )
    }
}
