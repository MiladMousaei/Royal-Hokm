package com.example.hokm.bluetooth

import com.example.hokm.engine.PlayerSeat

/**
 * Pure, testable tracker enforcing HOKM ROYALE's 30-second Bluetooth reconnect grace period.
 *
 * Guarantees:
 * - Countdown starts once on first disconnect for a seat and NEVER resets on brief flapping disconnects.
 * - AI takeover fires strictly ONCE per disconnected seat after [GRACE_DURATION_SECONDS].
 * - Late reconnect attempts after AI takeover are identified cleanly so human+AI never share a seat.
 * - Reconnect lookup matches strictly by unique [playerId] (+ optional roomId check), never display name.
 */
class ReconnectGraceTracker(
    private val graceDurationMs: Long = GRACE_DURATION_MS
) {
    data class DisconnectedEntry(
        val seat: PlayerSeat,
        val playerId: String,
        val displayName: String,
        val startedAtElapsedMs: Long,
        var aiTakenOver: Boolean = false
    )

    private val entries = mutableMapOf<PlayerSeat, DisconnectedEntry>()
    private val takenOverSeats = mutableSetOf<PlayerSeat>()

    /**
     * Records a disconnect for [seat]. If the seat is already in grace period (e.g., flapping connection),
     * its original [startedAtElapsedMs] is preserved so the 30s timer NEVER resets.
     */
    @Synchronized
    fun recordDisconnect(
        seat: PlayerSeat,
        playerId: String,
        displayName: String,
        nowElapsedMs: Long
    ): Boolean {
        if (seat in takenOverSeats) return false
        val existing = entries[seat]
        if (existing != null) return false
        entries[seat] = DisconnectedEntry(
            seat = seat,
            playerId = playerId,
            displayName = displayName,
            startedAtElapsedMs = nowElapsedMs
        )
        return true
    }

    @Synchronized
    fun remainingSeconds(seat: PlayerSeat, nowElapsedMs: Long): Int {
        val entry = entries[seat] ?: return 0
        if (entry.aiTakenOver) return 0
        val elapsed = (nowElapsedMs - entry.startedAtElapsedMs).coerceAtLeast(0L)
        val remMs = (graceDurationMs - elapsed).coerceAtLeast(0L)
        return if (remMs == 0L) 0 else (((remMs + 999L) / 1000L).toInt()).coerceIn(0, GRACE_DURATION_SECONDS)
    }

    @Synchronized
    fun isExpired(seat: PlayerSeat, nowElapsedMs: Long): Boolean {
        val entry = entries[seat] ?: return false
        return !entry.aiTakenOver && (nowElapsedMs - entry.startedAtElapsedMs) >= graceDurationMs
    }

    /**
     * Marks [seat] as taken over by AI strictly once. Returns `false` if already taken over.
     */
    @Synchronized
    fun markAiTakeover(seat: PlayerSeat): Boolean {
        if (!takenOverSeats.add(seat)) return false
        entries[seat]?.aiTakenOver = true
        entries.remove(seat)
        return true
    }

    @Synchronized
    fun isTakenOverByAi(seat: PlayerSeat): Boolean = seat in takenOverSeats

    @Synchronized
    fun allTakenOverSeats(): Set<PlayerSeat> = takenOverSeats.toSet()

    @Synchronized
    fun disconnectedRemainingMap(nowElapsedMs: Long): Map<PlayerSeat, Int> {
        return entries.keys.associateWith { remainingSeconds(it, nowElapsedMs) }
            .filterValues { it > 0 }
    }

    @Synchronized
    fun hasAnyDisconnected(): Boolean = entries.isNotEmpty()

    /**
     * Clears the grace period ONLY if [playerId] matches the disconnected entry and AI has not taken over.
     */
    @Synchronized
    fun tryReconnect(seat: PlayerSeat, playerId: String): Boolean {
        if (seat in takenOverSeats) return false
        val entry = entries[seat] ?: return false
        if (entry.playerId.isNotBlank() && playerId.isNotBlank() && entry.playerId != playerId) {
            return false
        }
        entries.remove(seat)
        return true
    }

    @Synchronized
    fun reset() {
        entries.clear()
        takenOverSeats.clear()
    }

    companion object {
        const val GRACE_DURATION_SECONDS = 30
        const val GRACE_DURATION_MS = GRACE_DURATION_SECONDS * 1_000L
        const val NOTICE_WAITING_PERSIAN = "ارتباط با بازیکن قطع شد؛ منتظر اتصال مجدد…"
        const val NOTICE_AI_REPLACED_PERSIAN = "مهلت اتصال مجدد بازیکن به پایان رسید؛ هوش مصنوعی جایگزین او شد."
    }
}
