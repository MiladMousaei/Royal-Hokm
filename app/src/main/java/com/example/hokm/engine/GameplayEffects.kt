package com.example.hokm.engine

import java.util.UUID

/**
 * Exactly 12 bespoke 3D luxury in-game reaction stickers designed for HOKM ROYALE.
 * Never rendered using plain OS emoji fallbacks.
 */
enum class ReactionType(
    val id: String,
    val englishLabel: String,
    val persianLabel: String,
    val styleKey: String
) {
    LAUGHING("laughing", "Laughing", "خنده", "img_reaction_laughing"),
    COOL("cool", "Cool", "خفن", "img_reaction_cool"),
    ANGRY("angry", "Angry", "عصبانی", "img_reaction_angry"),
    SHOCKED("shocked", "Shocked", "شگفت‌زده", "img_reaction_shocked"),
    THINKING("thinking", "Thinking", "فکر کردن", "img_reaction_thinking"),
    LOVE("love", "Love", "عشق", "img_reaction_love"),
    APPLAUSE("applause", "Applause", "تشویق", "img_reaction_applause"),
    FIRE("fire", "Fire", "آتیشی", "img_reaction_fire"),
    MIDDLE_FINGER("middle_finger", "Middle Finger", "انگشت وسط", "emoji_middle_finger"),
    CROWN("crown", "Crown", "پادشاه", "img_reaction_crown"),
    CRYING("crying", "Crying", "گریه", "img_reaction_crying"),
    LAUGHING_HARD("laughing_hard", "Laughing Hard", "روده‌بر", "img_reaction_laughing_hard");

    companion object {
        fun fromId(id: String?): ReactionType? {
            if (id.isNullOrBlank()) return null
            return entries.firstOrNull { it.id.equals(id, ignoreCase = true) || it.name.equals(id, ignoreCase = true) }
        }
    }
}

/**
 * Active floating reaction currently displayed near a player's avatar.
 */
data class ActiveReaction(
    val eventId: String,
    val seat: PlayerSeat,
    val playerId: String,
    val reaction: ReactionType,
    val timestampMs: Long
)

/**
 * Enforces anti-spam cooldown (2 seconds per player/seat) and deduplicates replayed eventIds.
 */
class ReactionCooldownTracker(
    val cooldownMs: Long = DEFAULT_COOLDOWN_MS,
    private val maxSeenEvents: Int = 256
) {
    private val lastReactionTimeByKey = mutableMapOf<String, Long>()
    private val seenEventIds = LinkedHashSet<String>()

    @Synchronized
    fun canTrigger(
        senderKey: String,
        eventId: String,
        reactionId: String,
        nowMs: Long
    ): Boolean {
        if (senderKey.isBlank() || eventId.isBlank()) return false
        if (ReactionType.fromId(reactionId) == null) return false
        if (eventId in seenEventIds) return false
        val lastMs = lastReactionTimeByKey[senderKey]
        if (lastMs != null && nowMs - lastMs < cooldownMs) {
            return false
        }
        return true
    }

    @Synchronized
    fun recordIfAllowed(
        senderKey: String,
        eventId: String,
        reactionId: String,
        nowMs: Long
    ): ReactionType? {
        if (!canTrigger(senderKey, eventId, reactionId, nowMs)) return null
        val type = ReactionType.fromId(reactionId) ?: return null
        lastReactionTimeByKey[senderKey] = nowMs
        seenEventIds.add(eventId)
        while (seenEventIds.size > maxSeenEvents) {
            val oldest = seenEventIds.iterator().next()
            seenEventIds.remove(oldest)
        }
        return type
    }

    @Synchronized
    fun remainingCooldownMs(senderKey: String, nowMs: Long): Long {
        val lastMs = lastReactionTimeByKey[senderKey] ?: return 0L
        return (cooldownMs - (nowMs - lastMs)).coerceAtLeast(0L)
    }

    @Synchronized
    fun reset() {
        lastReactionTimeByKey.clear()
        seenEventIds.clear()
    }

    companion object {
        const val DEFAULT_COOLDOWN_MS = 2000L
    }
}

/**
 * Represents a verified trump-cut («بُریدم!») gameplay event.
 * Deduplicated across Single Player and Bluetooth sync via [eventId].
 */
data class TrumpCutEvent(
    val eventId: String,
    val seat: PlayerSeat,
    val card: Card,
    val previousWinnerSeat: PlayerSeat,
    val previousWinnerCard: Card,
    val timestampMs: Long = System.currentTimeMillis()
)

/**
 * Stateless detector for authentic trump-cut («بُریدم!») moments.
 * Delegates the authoritative rule evaluation to [RuleEngine.isTrumpCutPlay].
 *
 * Triggers ONLY when:
 * 1. A trick already has at least one played card.
 * 2. The trick started with a NON-trump suit (`leadSuit != trumpSuit`).
 * 3. The newly played card belongs to `trumpSuit`.
 * 4. The newly played card genuinely overtakes the previous trick winner.
 */
object TrumpCutDetector {
    fun buildEventId(handNumber: Int, trickNumber: Int, seat: PlayerSeat, card: Card): String {
        return "cut_${handNumber}_${trickNumber}_${seat.name}_${card.id}"
    }

    fun buildHandResultEventId(result: HandResult): String {
        val suitTag = result.hokmSuit?.name ?: result.playMode.name
        return "hand_${result.handNumber}_${result.winnerTeam.name}_$suitTag"
    }

    fun detectTrumpCut(
        trickBeforePlay: List<PlayedCard>,
        playedCard: Card,
        seat: PlayerSeat,
        hokmSuit: Suit?,
        playMode: HokmPlayMode = HokmPlayMode.NORMAL_HOKM,
        eventId: String = UUID.randomUUID().toString(),
        timestampMs: Long = System.currentTimeMillis()
    ): TrumpCutEvent? {
        if (playMode.isNoTrump || hokmSuit == null) return null
        if (!RuleEngine.isTrumpCutPlay(trickBeforePlay, playedCard, seat, hokmSuit, playMode)) {
            return null
        }
        val previousWinner = RuleEngine.determineTrickWinner(trickBeforePlay, hokmSuit, playMode)
        return TrumpCutEvent(
            eventId = eventId,
            seat = seat,
            card = playedCard,
            previousWinnerSeat = previousWinner.seat,
            previousWinnerCard = previousWinner.card,
            timestampMs = timestampMs
        )
    }
}
