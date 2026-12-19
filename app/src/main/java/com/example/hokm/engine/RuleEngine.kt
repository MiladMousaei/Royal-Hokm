package com.example.hokm.engine

/**
 * Enforces every standard rule of Iranian Hokm.
 * Stateless and deterministic for rock-solid verification and AI simulation.
 */
object RuleEngine {
    const val TRICKS_TO_WIN_HAND = 7

    fun legalMoves(hand: List<Card>, ledSuit: Suit?): List<Card> {
        if (ledSuit == null) return hand
        val matchingSuit = hand.filter { it.suit == ledSuit }
        return matchingSuit.ifEmpty { hand }
    }

    fun isLegalPlay(hand: List<Card>, card: Card, ledSuit: Suit?): Boolean {
        if (card !in hand) return false
        if (ledSuit == null) return true
        val hasLedSuit = hand.any { it.suit == ledSuit }
        return !hasLedSuit || card.suit == ledSuit
    }

    /**
     * Determines which played card wins a completed or partial trick.
     */
    fun determineTrickWinner(trick: List<PlayedCard>, hokmSuit: Suit): PlayedCard {
        require(trick.isNotEmpty()) { "Trick cannot be empty" }
        val ledSuit = trick.first().card.suit
        val trumps = trick.filter { it.card.suit == hokmSuit }
        return if (trumps.isNotEmpty()) {
            trumps.maxBy { it.card.rank.value }
        } else {
            trick.filter { it.card.suit == ledSuit }.maxBy { it.card.rank.value }
        }
    }

    fun isCardCurrentlyWinning(
        candidate: Card,
        currentTrick: List<PlayedCard>,
        hokmSuit: Suit
    ): Boolean {
        if (currentTrick.isEmpty()) return true
        val winner = determineTrickWinner(currentTrick, hokmSuit)
        val winnerCard = winner.card
        val ledSuit = currentTrick.first().card.suit

        return when {
            candidate.suit == hokmSuit && winnerCard.suit == hokmSuit ->
                candidate.rank.value > winnerCard.rank.value
            candidate.suit == hokmSuit && winnerCard.suit != hokmSuit -> true
            winnerCard.suit == hokmSuit -> false
            candidate.suit == ledSuit -> candidate.rank.value > winnerCard.rank.value
            else -> false
        }
    }

    /**
     * Authoritative rule check for an authentic trump cut («بُریدم!»).
     *
     * True ONLY when ALL hold:
     * 1. At least one card was already played in the trick ([trickBeforePlay] is non-empty).
     * 2. The trick was led with a NON-trump suit (`leadSuit != trumpSuit`).
     * 3. [playedCard] is of [trumpSuit].
     * 4. [playedCard] changes the winning card/seat by beating the previous trick winner.
     */
    fun isTrumpCutPlay(
        trickBeforePlay: List<PlayedCard>,
        playedCard: Card,
        seat: PlayerSeat,
        trumpSuit: Suit
    ): Boolean {
        if (trickBeforePlay.isEmpty()) return false
        val leadSuit = trickBeforePlay.first().card.suit
        if (leadSuit == trumpSuit) return false
        if (playedCard.suit != trumpSuit) return false

        val previousWinner = determineTrickWinner(trickBeforePlay, trumpSuit)
        val newWinner = determineTrickWinner(trickBeforePlay + PlayedCard(seat, playedCard), trumpSuit)
        return newWinner.seat == seat &&
            newWinner.card == playedCard &&
            !(previousWinner.seat == seat && previousWinner.card == playedCard)
    }

    fun calculateHandResult(
        handNumber: Int,
        tricksTeamA: Int,
        tricksTeamB: Int,
        hokmSuit: Suit,
        currentHakem: PlayerSeat
    ): HandResult {
        require(tricksTeamA >= TRICKS_TO_WIN_HAND || tricksTeamB >= TRICKS_TO_WIN_HAND) {
            "Hand is not finished yet ($tricksTeamA - $tricksTeamB)"
        }
        val winnerTeam = if (tricksTeamA >= TRICKS_TO_WIN_HAND) Team.TEAM_A else Team.TEAM_B
        val loserTricks = if (winnerTeam == Team.TEAM_A) tricksTeamB else tricksTeamA
        val loserTeam = winnerTeam.opponent()

        val isKot = loserTricks == 0
        val isHakemKot = isKot && loserTeam == currentHakem.team

        val pointsAwarded = when {
            isHakemKot -> 3
            isKot -> 2
            else -> 1
        }

        val nextHakem = if (winnerTeam == currentHakem.team) {
            currentHakem
        } else {
            currentHakem.nextSeat()
        }

        return HandResult(
            handNumber = handNumber,
            winnerTeam = winnerTeam,
            tricksTeamA = tricksTeamA,
            tricksTeamB = tricksTeamB,
            pointsAwarded = pointsAwarded,
            isKot = isKot,
            isHakemKot = isHakemKot,
            hokmSuit = hokmSuit,
            previousHakem = currentHakem,
            nextHakem = nextHakem
        )
    }

    /**
     * Sorts a player's hand for crisp visual scanning:
     * Hokm suit placed first (rightmost in RTL visual flow), alternating colors otherwise,
     * and descending rank (Ace -> 2).
     */
    fun sortHand(hand: List<Card>, hokmSuit: Suit?): List<Card> {
        val baseOrder = listOf(Suit.SPADES, Suit.HEARTS, Suit.CLUBS, Suit.DIAMONDS)
        val suitPriority = if (hokmSuit != null) {
            listOf(hokmSuit) + baseOrder.filter { it != hokmSuit }
        } else {
            baseOrder
        }
        return hand.sortedWith(
            compareBy<Card> { suitPriority.indexOf(it.suit) }
                .thenByDescending { it.rank.value }
        )
    }
}
