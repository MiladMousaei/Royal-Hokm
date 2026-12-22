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
     * Authoritative rank strength value (higher wins) for the given [playMode]:
     * - NORMAL_HOKM / SERS: A(14) > K(13) > Q(12) > J(11) > 10(10) > ... > 2(2)
     * - NERS: 2(14) > 3(13) > ... > 10(6) > J(5) > Q(4) > K(3) > A(2)
     * - ACE_NERS: A(14) > 2(13) > 3(12) > ... > 10(5) > J(4) > Q(3) > K(2)
     */
    fun cardStrength(rank: Rank, playMode: HokmPlayMode = HokmPlayMode.NORMAL_HOKM): Int {
        return when (playMode) {
            HokmPlayMode.NORMAL_HOKM, HokmPlayMode.SERS -> rank.value
            HokmPlayMode.NERS -> when (rank) {
                Rank.TWO -> 14
                Rank.THREE -> 13
                Rank.FOUR -> 12
                Rank.FIVE -> 11
                Rank.SIX -> 10
                Rank.SEVEN -> 9
                Rank.EIGHT -> 8
                Rank.NINE -> 7
                Rank.TEN -> 6
                Rank.JACK -> 5
                Rank.QUEEN -> 4
                Rank.KING -> 3
                Rank.ACE -> 2
            }
            HokmPlayMode.ACE_NERS -> when (rank) {
                Rank.ACE -> 14
                Rank.TWO -> 13
                Rank.THREE -> 12
                Rank.FOUR -> 11
                Rank.FIVE -> 10
                Rank.SIX -> 9
                Rank.SEVEN -> 8
                Rank.EIGHT -> 7
                Rank.NINE -> 6
                Rank.TEN -> 5
                Rank.JACK -> 4
                Rank.QUEEN -> 3
                Rank.KING -> 2
            }
        }
    }

    /**
     * Determines which played card wins a completed or partial trick.
     * In no-trump special modes (NERS, ACE_NERS, SERS), [hokmSuit] is ignored completely.
     */
    fun determineTrickWinner(
        trick: List<PlayedCard>,
        hokmSuit: Suit?,
        playMode: HokmPlayMode = HokmPlayMode.NORMAL_HOKM
    ): PlayedCard {
        require(trick.isNotEmpty()) { "Trick cannot be empty" }
        val ledSuit = trick.first().card.suit
        val effectiveTrump = if (playMode.isNoTrump) null else hokmSuit
        val trumps = if (effectiveTrump != null) trick.filter { it.card.suit == effectiveTrump } else emptyList()
        return if (trumps.isNotEmpty()) {
            trumps.maxBy { cardStrength(it.card.rank, playMode) }
        } else {
            trick.filter { it.card.suit == ledSuit }.maxBy { cardStrength(it.card.rank, playMode) }
        }
    }

    fun isCardCurrentlyWinning(
        candidate: Card,
        currentTrick: List<PlayedCard>,
        hokmSuit: Suit?,
        playMode: HokmPlayMode = HokmPlayMode.NORMAL_HOKM
    ): Boolean {
        if (currentTrick.isEmpty()) return true
        val effectiveTrump = if (playMode.isNoTrump) null else hokmSuit
        val winner = determineTrickWinner(currentTrick, effectiveTrump, playMode)
        val winnerCard = winner.card
        val ledSuit = currentTrick.first().card.suit
        val candidateStrength = cardStrength(candidate.rank, playMode)
        val winnerStrength = cardStrength(winnerCard.rank, playMode)

        return when {
            effectiveTrump != null && candidate.suit == effectiveTrump && winnerCard.suit == effectiveTrump ->
                candidateStrength > winnerStrength
            effectiveTrump != null && candidate.suit == effectiveTrump && winnerCard.suit != effectiveTrump -> true
            effectiveTrump != null && winnerCard.suit == effectiveTrump -> false
            candidate.suit == ledSuit -> candidateStrength > winnerStrength
            else -> false
        }
    }

    /**
     * Authoritative rule check for an authentic trump cut («بُریدم!»).
     * Always false in no-trump special modes (NERS, ACE_NERS, SERS).
     */
    fun isTrumpCutPlay(
        trickBeforePlay: List<PlayedCard>,
        playedCard: Card,
        seat: PlayerSeat,
        trumpSuit: Suit?,
        playMode: HokmPlayMode = HokmPlayMode.NORMAL_HOKM
    ): Boolean {
        if (playMode.isNoTrump || trumpSuit == null) return false
        if (trickBeforePlay.isEmpty()) return false
        val leadSuit = trickBeforePlay.first().card.suit
        if (leadSuit == trumpSuit) return false
        if (playedCard.suit != trumpSuit) return false

        val previousWinner = determineTrickWinner(trickBeforePlay, trumpSuit, playMode)
        val newWinner = determineTrickWinner(trickBeforePlay + PlayedCard(seat, playedCard), trumpSuit, playMode)
        return newWinner.seat == seat &&
            newWinner.card == playedCard &&
            !(previousWinner.seat == seat && previousWinner.card == playedCard)
    }

    /**
     * Calculates the completed hand result and next Hakem.
     *
     * Scoring policy:
     * - NORMAL_HOKM: 1 pt standard win, 2 pts Kot (7-0), 3 pts Hakem-Kot (Hakem loses 0-7).
     * - Special no-trump modes (NERS, ACE_NERS, SERS): standard 1 pt win with NO auto-Kot/Hakem-Kot
     *   bonus, because no special-mode Kot rule existed in this codebase previously.
     */
    fun calculateHandResult(
        handNumber: Int,
        tricksTeamA: Int,
        tricksTeamB: Int,
        hokmSuit: Suit?,
        currentHakem: PlayerSeat,
        playMode: HokmPlayMode = HokmPlayMode.NORMAL_HOKM
    ): HandResult {
        require(tricksTeamA >= TRICKS_TO_WIN_HAND || tricksTeamB >= TRICKS_TO_WIN_HAND) {
            "Hand is not finished yet ($tricksTeamA - $tricksTeamB)"
        }
        val winnerTeam = if (tricksTeamA >= TRICKS_TO_WIN_HAND) Team.TEAM_A else Team.TEAM_B
        val loserTricks = if (winnerTeam == Team.TEAM_A) tricksTeamB else tricksTeamA
        val loserTeam = winnerTeam.opponent()

        val isKot = !playMode.isNoTrump && loserTricks == 0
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
            hokmSuit = if (playMode.isNoTrump) null else hokmSuit,
            previousHakem = currentHakem,
            nextHakem = nextHakem,
            playMode = playMode
        )
    }

    /**
     * Sorts a player's hand for crisp visual scanning:
     * Hokm suit placed first (rightmost in RTL visual flow), alternating colors otherwise,
     * and descending rank strength according to [playMode].
     */
    fun sortHand(
        hand: List<Card>,
        hokmSuit: Suit?,
        playMode: HokmPlayMode = HokmPlayMode.NORMAL_HOKM
    ): List<Card> {
        val baseOrder = listOf(Suit.SPADES, Suit.HEARTS, Suit.CLUBS, Suit.DIAMONDS)
        val effectiveTrump = if (playMode.isNoTrump) null else hokmSuit
        val suitPriority = if (effectiveTrump != null) {
            listOf(effectiveTrump) + baseOrder.filter { it != effectiveTrump }
        } else {
            baseOrder
        }
        return hand.sortedWith(
            compareBy<Card> { suitPriority.indexOf(it.suit) }
                .thenByDescending { cardStrength(it.rank, playMode) }
        )
    }
}
