package com.example.hokm.engine

/**
 * Public-information memory tracker used by AI players.
 * NEVER accesses hidden cards belonging to other players — strictly builds
 * knowledge from completed tricks, the current trick, and the querying player's own hand.
 */
class MemoryTracker(
    val viewerSeat: PlayerSeat,
    val viewerHand: List<Card>,
    val completedTricks: List<TrickRecord>,
    val currentTrick: List<PlayedCard>,
    val hokmSuit: Suit?,
    val playMode: HokmPlayMode = HokmPlayMode.NORMAL_HOKM
) {
    private val playedCards: Set<Card>
    private val knownCards: Set<Card>
    private val voidSuitsBySeat: Map<PlayerSeat, Set<Suit>>
    private val suitLeadCounts: Map<Suit, Int>

    init {
        val played = mutableSetOf<Card>()
        val voids = mutableMapOf<PlayerSeat, MutableSet<Suit>>()
        val leads = mutableMapOf<Suit, Int>()
        PlayerSeat.entries.forEach { voids[it] = mutableSetOf() }

        for (trick in completedTricks) {
            if (trick.plays.isEmpty()) continue
            val ledSuit = trick.plays.first().card.suit
            leads[ledSuit] = (leads[ledSuit] ?: 0) + 1
            for (play in trick.plays) {
                played.add(play.card)
                if (play.card.suit != ledSuit) {
                    voids[play.seat]?.add(ledSuit)
                }
            }
        }

        if (currentTrick.isNotEmpty()) {
            val ledSuit = currentTrick.first().card.suit
            for (play in currentTrick) {
                played.add(play.card)
                if (play.card.suit != ledSuit) {
                    voids[play.seat]?.add(ledSuit)
                }
            }
        }

        playedCards = played
        knownCards = played + viewerHand
        voidSuitsBySeat = voids.mapValues { it.value.toSet() }
        suitLeadCounts = leads.toMap()
    }

    /**
     * All cards of a suit that have neither been played nor sit in the viewer's own hand.
     */
    fun unseenCardsOfSuit(suit: Suit): List<Card> {
        return Rank.entries
            .map { Card(suit, it) }
            .filter { it !in knownCards }
            .sortedByDescending { RuleEngine.cardStrength(it.rank, playMode) }
    }

    fun unseenCount(suit: Suit): Int = unseenCardsOfSuit(suit).size

    fun remainingTrumpsOut(): Int = if (playMode.isNoTrump || hokmSuit == null) 0 else unseenCount(hokmSuit)

    fun isVoid(seat: PlayerSeat, suit: Suit): Boolean {
        if (seat == viewerSeat) return viewerHand.none { it.suit == suit }
        return voidSuitsBySeat[seat]?.contains(suit) == true
    }

    fun isOpponentVoid(suit: Suit): Boolean {
        return PlayerSeat.entries
            .filter { it.isOpponentOf(viewerSeat) }
            .any { isVoid(it, suit) }
    }

    fun areBothOpponentsVoid(suit: Suit): Boolean {
        return PlayerSeat.entries
            .filter { it.isOpponentOf(viewerSeat) }
            .all { isVoid(it, suit) }
    }

    fun isPartnerVoid(suit: Suit): Boolean = isVoid(viewerSeat.partnerSeat(), suit)

    fun timesSuitWasLed(suit: Suit): Int = suitLeadCounts[suit] ?: 0

    /**
     * Returns true if no unseen card of this suit is stronger than [card].
     */
    fun isBossInSuit(card: Card): Boolean {
        val myStr = RuleEngine.cardStrength(card.rank, playMode)
        return unseenCardsOfSuit(card.suit).none { RuleEngine.cardStrength(it.rank, playMode) > myStr }
    }

    /**
     * Number of unseen cards of the same suit strictly higher than [card].
     */
    fun higherUnseenCount(card: Card): Int {
        val myStr = RuleEngine.cardStrength(card.rank, playMode)
        return unseenCardsOfSuit(card.suit).count { RuleEngine.cardStrength(it.rank, playMode) > myStr }
    }

    /**
     * Returns true if all opponents are definitely out of trumps or none remain unseen.
     */
    fun opponentsOutOfTrumps(): Boolean {
        if (playMode.isNoTrump || hokmSuit == null) return true
        if (remainingTrumpsOut() == 0) return true
        return areBothOpponentsVoid(hokmSuit)
    }

    /**
     * Number of cards remaining in each player's hand (publicly known from trick count).
     */
    fun cardsPlayedSoFar(): Int = completedTricks.size

    fun hasCardBeenPlayed(card: Card): Boolean = card in playedCards

    /**
     * Estimates how likely an opponent is to hold a higher card in [suit]
     * given only public void knowledge and unseen cards.
     */
    fun probabilityOpponentBeats(card: Card): Double {
        val higher = higherUnseenCount(card)
        if (higher == 0) return 0.0
        val opponents = PlayerSeat.entries.filter { it.isOpponentOf(viewerSeat) }
        val eligibleOpponents = opponents.count { !isVoid(it, card.suit) }
        if (eligibleOpponents == 0) return 0.0
        val partnerEligible = if (!isPartnerVoid(card.suit)) 1 else 0
        val totalEligible = eligibleOpponents + partnerEligible
        val share = eligibleOpponents.toDouble() / totalEligible.toDouble()
        // Probability that at least one higher card lies with an eligible opponent
        val probSingleMiss = 1.0 - share
        var missAll = 1.0
        repeat(higher) { missAll *= probSingleMiss }
        return (1.0 - missAll).coerceIn(0.0, 1.0)
    }
}
