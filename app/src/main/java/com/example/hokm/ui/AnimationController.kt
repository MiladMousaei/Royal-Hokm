package com.example.hokm.ui

import com.example.hokm.engine.PlayerSeat

/**
 * Centralizes animation timing constants scaled by user preference
 * to ensure crisp, responsive, frame-drop-free card motion on all devices.
 */
class AnimationController(
    val speedMultiplier: Float = 1.0f,
    val intensityMultiplier: Float = 1.0f
) {
    private fun scaled(baseMs: Long): Long {
        val factor = speedMultiplier.coerceIn(0.6f, 1.6f)
        return (baseMs / factor).toLong().coerceAtLeast(90L)
    }

    val safeIntensity: Float get() = intensityMultiplier.coerceIn(0.4f, 1.5f)

    val dealInitialMs: Long get() = scaled(1480L)
    val dealRemainingMs: Long get() = scaled(1560L)
    val hakemCeremonyMs: Long get() = scaled(1650L)
    val aiThinkBaseMs: Long get() = scaled(460L)
    val aiThinkVarianceMs: Long get() = scaled(260L)
    val hokmChooseAiMs: Long get() = scaled(880L)
    val trickHoldMs: Long get() = scaled(1050L)
    val trickSweepMs: Long get() = scaled(360L)
    val cardFlightMs: Int get() = scaled(320L).toInt()
    val bannerDurationMs: Long get() = scaled(1200L)
    val trumpCutEffectMs: Long get() = scaled(1050L)
    val trumpCutShakeMs: Int get() = 310
    val trumpCutShakeAmplitudeDp: Float get() = 5.5f * safeIntensity

    /**
     * Natural slight rotation jitter per seat so played cards rest organically on the felt.
     */
    fun restingRotation(seat: PlayerSeat, cardHash: Int): Float {
        val jitter = ((cardHash and 7) - 3) * 1.1f
        return when (seat) {
            PlayerSeat.SOUTH -> -1.5f + jitter
            PlayerSeat.NORTH -> 1.8f + jitter
            PlayerSeat.EAST -> -5.5f + jitter
            PlayerSeat.WEST -> 5.0f + jitter
        }
    }
}
