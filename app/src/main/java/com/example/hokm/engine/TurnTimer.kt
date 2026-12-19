package com.example.hokm.engine

import com.example.hokm.bluetooth.BtRoomMode

/**
 * Color progression tiers for the 50-second royal turn timer ring.
 */
enum class TimerColorTier {
    GREEN,   // 50s .. 31s
    GOLD,    // 30s .. 16s
    ORANGE,  // 15s .. 6s
    RED      // 5s .. 0s (urgent countdown zone)
}

/**
 * Immutable snapshot of the active player's turn timer.
 *
 * Strict UX rules enforced here:
 * - Total duration is exactly 50 seconds ([TURN_DURATION_MS]).
 * - In the first 45 seconds (50..6s remaining), ONLY the ring drains — NO number is shown.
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
     * Ceiling seconds remaining: 50_000ms -> 50, 5_000ms -> 5, 4_001ms -> 5, 1_000ms -> 1, 0ms -> 0.
     */
    val remainingSecondsCeil: Int
        get() = if (remainingMs <= 0L) 0 else (((remainingMs + 999L) / 1000L).toInt()).coerceIn(0, TURN_DURATION_SECONDS)

    val isUrgent: Boolean
        get() = isRunning && activeSeat != null && remainingSecondsCeil in 1..COUNTDOWN_DISPLAY_THRESHOLD_SECONDS

    /** True ONLY during the final 5 seconds (5 down to 1). Always false in the first 45 seconds. */
    val shouldShowCountdownNumber: Boolean
        get() = isUrgent

    val colorTier: TimerColorTier
        get() = when {
            remainingSecondsCeil <= COUNTDOWN_DISPLAY_THRESHOLD_SECONDS -> TimerColorTier.RED
            remainingSecondsCeil <= 15 -> TimerColorTier.ORANGE
            remainingSecondsCeil <= 30 -> TimerColorTier.GOLD
            else -> TimerColorTier.GREEN
        }

    companion object {
        const val TURN_DURATION_SECONDS = 50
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
     * Returns whether the 50-second human turn timer should run for the current [state].
     * - Single Player: runs ONLY for the human seat (AI continues playing at its normal speed).
     * - Bluetooth 4P Real: runs for ALL 4 human seats.
     * - Bluetooth 2P + 2AI: runs ONLY for the 2 human seats (Host SOUTH + Guest EAST).
     */
    fun shouldRunTimerForState(
        state: GameState,
        isBluetoothMatch: Boolean,
        btRoomMode: BtRoomMode
    ): Boolean {
        if (state.phase != GamePhase.PLAYING) return false
        return if (isBluetoothMatch) {
            when (btRoomMode) {
                BtRoomMode.FOUR_PLAYER_REAL -> true
                BtRoomMode.TWO_PLAYER_AI ->
                    state.currentTurn == PlayerSeat.SOUTH || state.currentTurn in btRoomMode.remoteSeats
            }
        } else {
            state.isHumanTurn()
        }
    }

    /**
     * Picks a guaranteed legal card for [seat] when its 50-second turn timer expires.
     * Strictly uses [RuleEngine.legalMoves] so suit-following rules are never violated.
     * Prefers the lowest-rank legal card so timeout auto-play is safe and predictable.
     */
    fun selectLegalCard(state: GameState, seat: PlayerSeat): Card? {
        if (state.phase != GamePhase.PLAYING || state.currentTurn != seat) return null
        val hand = state.hands[seat].orEmpty()
        if (hand.isEmpty()) return null
        val legal = RuleEngine.legalMoves(hand, state.ledSuit)
        if (legal.isEmpty()) return null
        val hokm = state.hokmSuit
        return legal.minWithOrNull(
            compareBy<Card> { if (hokm != null && it.suit == hokm) 1 else 0 }
                .thenBy { it.rank.value }
        )
    }
}
