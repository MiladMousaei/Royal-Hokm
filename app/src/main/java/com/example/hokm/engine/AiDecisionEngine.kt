package com.example.hokm.engine

import kotlin.math.abs
import kotlin.random.Random

/**
 * Strategic human-like Hokm AI Decision Engine with 4 distinct skill tiers.
 *
 * Strictly zero-cheat: uses ONLY the deciding seat's own hand and public game history
 * via [MemoryTracker]. Never peeks at opponents' or partner's hidden cards.
 */
class AiDecisionEngine(
    private val random: Random = Random.Default
) {

    fun chooseHokmSuit(handFive: List<Card>, difficulty: Difficulty): Suit {
        val scoredSuits = Suit.entries.map { suit ->
            val cards = handFive.filter { it.suit == suit }
            val score = evaluateHokmSuitScore(cards, handFive, difficulty)
            suit to score
        }.sortedByDescending { it.second }

        return when (difficulty) {
            Difficulty.EASY -> {
                // Human-like occasional suboptimal trump pick on Easy
                if (scoredSuits.size >= 2 && random.nextDouble() < 0.25) {
                    scoredSuits[1].first
                } else {
                    scoredSuits.first().first
                }
            }
            Difficulty.MEDIUM -> {
                val top = scoredSuits[0]
                val second = scoredSuits[1]
                if (abs(top.second - second.second) < 1.2 && random.nextDouble() < 0.20) {
                    second.first
                } else {
                    top.first
                }
            }
            Difficulty.PRO, Difficulty.MASTER -> scoredSuits.first().first
        }
    }

    private fun evaluateHokmSuitScore(
        suitCards: List<Card>,
        handFive: List<Card>,
        difficulty: Difficulty
    ): Double {
        if (suitCards.isEmpty()) return -10.0

        val length = suitCards.size
        var score = length * 3.8

        for (card in suitCards) {
            score += when (card.rank) {
                Rank.ACE -> 5.0
                Rank.KING -> 3.6
                Rank.QUEEN -> 2.4
                Rank.JACK -> 1.5
                Rank.TEN -> 0.9
                else -> card.rank.value * 0.08
            }
        }

        // Honor synergy bonus (e.g., A+K or K+Q in the same suit)
        val ranks = suitCards.map { it.rank }.toSet()
        if (Rank.ACE in ranks && Rank.KING in ranks) score += 2.2
        if (Rank.KING in ranks && Rank.QUEEN in ranks) score += 1.4
        if (Rank.ACE in ranks && Rank.QUEEN in ranks) score += 1.2

        // Pro/Master also considers side-suit Aces (strong outside winners) & void potential
        if (difficulty == Difficulty.PRO || difficulty == Difficulty.MASTER) {
            val sideSuits = Suit.entries.filter { it != suitCards.first().suit }
            for (side in sideSuits) {
                val sideCards = handFive.filter { it.suit == side }
                if (sideCards.any { it.rank == Rank.ACE }) score += 0.6
                if (sideCards.isEmpty()) score += 1.1 // Ruff potential!
                else if (sideCards.size == 1 && sideCards[0].rank.value <= 9) score += 0.5
            }
        }

        return score + random.nextDouble(0.0, 0.25)
    }

    fun chooseCard(
        seat: PlayerSeat,
        hand: List<Card>,
        currentTrick: List<PlayedCard>,
        completedTricks: List<TrickRecord>,
        hokmSuit: Suit?,
        difficulty: Difficulty,
        teamTricks: Int,
        opponentTricks: Int,
        hakemSeat: PlayerSeat,
        playMode: HokmPlayMode = HokmPlayMode.NORMAL_HOKM
    ): Card {
        val ledSuit = currentTrick.firstOrNull()?.card?.suit
        val legal = RuleEngine.legalMoves(hand, ledSuit)
        if (legal.size == 1) return legal.first()

        val effectiveTrump = if (playMode.isNoTrump) null else hokmSuit
        val memory = MemoryTracker(
            viewerSeat = seat,
            viewerHand = hand,
            completedTricks = completedTricks,
            currentTrick = currentTrick,
            hokmSuit = effectiveTrump,
            playMode = playMode
        )

        if (effectiveTrump == null || playMode.isNoTrump) {
            return chooseNoTrumpCard(seat, legal, currentTrick, memory, difficulty, playMode)
        }

        return when (difficulty) {
            Difficulty.EASY -> chooseEasy(seat, legal, currentTrick, effectiveTrump)
            Difficulty.MEDIUM -> chooseMedium(seat, legal, currentTrick, effectiveTrump, memory)
            Difficulty.PRO -> chooseStrategic(
                seat = seat,
                hand = hand,
                legal = legal,
                currentTrick = currentTrick,
                hokmSuit = effectiveTrump,
                memory = memory,
                teamTricks = teamTricks,
                opponentTricks = opponentTricks,
                isMaster = false,
                hakemSeat = hakemSeat
            )
            Difficulty.MASTER -> chooseStrategic(
                seat = seat,
                hand = hand,
                legal = legal,
                currentTrick = currentTrick,
                hokmSuit = effectiveTrump,
                memory = memory,
                teamTricks = teamTricks,
                opponentTricks = opponentTricks,
                isMaster = true,
                hakemSeat = hakemSeat
            )
        }
    }

    private fun chooseNoTrumpCard(
        seat: PlayerSeat,
        legal: List<Card>,
        currentTrick: List<PlayedCard>,
        memory: MemoryTracker,
        difficulty: Difficulty,
        playMode: HokmPlayMode
    ): Card {
        if (difficulty == Difficulty.EASY && random.nextDouble() < 0.25) {
            return legal[random.nextInt(legal.size)]
        }
        fun strength(card: Card) = RuleEngine.cardStrength(card.rank, playMode)

        if (currentTrick.isEmpty()) {
            // Lead a boss card in suit when possible, otherwise lowest card
            val boss = legal.filter { memory.isBossInSuit(it) }.maxByOrNull { strength(it) }
            if (boss != null) return boss
            return legal.minBy { strength(it) }
        }

        val currentWinner = RuleEngine.determineTrickWinner(currentTrick, null, playMode)
        val partnerWinning = currentWinner.seat == seat.partnerSeat()
        if (partnerWinning && (currentTrick.size == 3 || memory.isBossInSuit(currentWinner.card))) {
            return legal.minBy { strength(it) }
        }

        val ledSuit = currentTrick.first().card.suit
        val winning = legal.filter {
            it.suit == ledSuit && RuleEngine.isCardCurrentlyWinning(it, currentTrick, null, playMode)
        }
        if (winning.isNotEmpty() && !partnerWinning) {
            // Win as cheaply as possible using the mode's true strength order
            return winning.minBy { strength(it) }
        }
        return legal.minBy { strength(it) }
    }

    private fun chooseEasy(
        seat: PlayerSeat,
        legal: List<Card>,
        currentTrick: List<PlayedCard>,
        hokmSuit: Suit
    ): Card {
        // 30% casual human mistake rate
        if (random.nextDouble() < 0.30) {
            return legal[random.nextInt(legal.size)]
        }

        if (currentTrick.isEmpty()) {
            val nonTrumps = legal.filter { it.suit != hokmSuit }
            val pool = nonTrumps.ifEmpty { legal }
            return if (random.nextBoolean()) pool.maxBy { it.rank.value } else pool.minBy { it.rank.value }
        }

        val currentWinner = RuleEngine.determineTrickWinner(currentTrick, hokmSuit)
        if (currentWinner.seat == seat.partnerSeat() && random.nextDouble() < 0.65) {
            return legal.minBy { card ->
                (if (card.suit == hokmSuit) 15 else 0) + card.rank.value
            }
        }

        val winning = legal.filter { RuleEngine.isCardCurrentlyWinning(it, currentTrick, hokmSuit) }
        return if (winning.isNotEmpty()) {
            winning.minBy { card -> (if (card.suit == hokmSuit) 15 else 0) + card.rank.value }
        } else {
            legal.minBy { card -> (if (card.suit == hokmSuit) 15 else 0) + card.rank.value }
        }
    }

    private fun chooseMedium(
        seat: PlayerSeat,
        legal: List<Card>,
        currentTrick: List<PlayedCard>,
        hokmSuit: Suit,
        memory: MemoryTracker
    ): Card {
        if (currentTrick.isEmpty()) {
            // Lead boss non-trump card if available, otherwise shortest safe side suit low card
            val sideBoss = legal
                .filter { it.suit != hokmSuit && memory.isBossInSuit(it) }
                .maxByOrNull { it.rank.value }
            if (sideBoss != null && random.nextDouble() < 0.8) return sideBoss

            val nonTrumps = legal.filter { it.suit != hokmSuit }
            if (nonTrumps.isNotEmpty()) {
                return nonTrumps.minBy { it.rank.value }
            }
            return legal.minBy { it.rank.value }
        }

        val currentWinner = RuleEngine.determineTrickWinner(currentTrick, hokmSuit)
        val partnerWinning = currentWinner.seat == seat.partnerSeat()
        val isLastSeat = currentTrick.size == 3

        if (partnerWinning) {
            // Respect partner when they're winning strongly or we're last seat
            if (isLastSeat || currentWinner.card.suit == hokmSuit || currentWinner.card.rank.value >= 12) {
                return chooseLowestDiscard(legal, hokmSuit, memory)
            }
        }

        val ledSuit = currentTrick.first().card.suit
        val winning = legal.filter { RuleEngine.isCardCurrentlyWinning(it, currentTrick, hokmSuit) }

        if (winning.isNotEmpty()) {
            val nonTrumpWinners = winning.filter { it.suit == ledSuit }
            if (nonTrumpWinners.isNotEmpty()) {
                return nonTrumpWinners.minBy { it.rank.value }
            }
            // Only cut with lowest trump if trick isn't already held by partner
            if (!partnerWinning) {
                return winning.minBy { it.rank.value }
            }
        }

        return chooseLowestDiscard(legal, hokmSuit, memory)
    }

    private fun chooseStrategic(
        seat: PlayerSeat,
        hand: List<Card>,
        legal: List<Card>,
        currentTrick: List<PlayedCard>,
        hokmSuit: Suit,
        memory: MemoryTracker,
        teamTricks: Int,
        opponentTricks: Int,
        isMaster: Boolean,
        hakemSeat: PlayerSeat
    ): Card {
        val suitCounts = hand.groupingBy { it.suit }.eachCount()
        val urgentToWin = teamTricks >= 5 || opponentTricks >= 5
        val kotPush = teamTricks >= 4 && opponentTricks == 0
        val avoidKot = teamTricks == 0 && opponentTricks >= 4

        val scored = legal.map { card ->
            val score = if (currentTrick.isEmpty()) {
                scoreLeadCard(
                    card = card,
                    hand = hand,
                    suitCounts = suitCounts,
                    hokmSuit = hokmSuit,
                    memory = memory,
                    urgentToWin = urgentToWin,
                    kotPush = kotPush,
                    avoidKot = avoidKot,
                    isMaster = isMaster,
                    isHakem = seat == hakemSeat
                )
            } else {
                scoreFollowCard(
                    seat = seat,
                    card = card,
                    hand = hand,
                    suitCounts = suitCounts,
                    currentTrick = currentTrick,
                    hokmSuit = hokmSuit,
                    memory = memory,
                    urgentToWin = urgentToWin,
                    kotPush = kotPush,
                    avoidKot = avoidKot,
                    isMaster = isMaster
                )
            }
            card to score
        }.sortedByDescending { it.second }

        // Tiny human variability on Pro (none on Master when clearly superior)
        if (!isMaster && scored.size >= 2 && (scored[0].second - scored[1].second) < 0.7 && random.nextDouble() < 0.16) {
            return scored[1].first
        }
        return scored.first().first
    }

    private fun scoreLeadCard(
        card: Card,
        hand: List<Card>,
        suitCounts: Map<Suit, Int>,
        hokmSuit: Suit,
        memory: MemoryTracker,
        urgentToWin: Boolean,
        kotPush: Boolean,
        avoidKot: Boolean,
        isMaster: Boolean,
        isHakem: Boolean
    ): Double {
        val myTrumps = hand.filter { it.suit == hokmSuit }
        val isTrump = card.suit == hokmSuit
        val isBoss = memory.isBossInSuit(card)
        val oppVoid = memory.isOpponentVoid(card.suit)
        val partnerVoid = memory.isPartnerVoid(card.suit)
        val countInSuit = suitCounts[card.suit] ?: 1
        val unseen = memory.unseenCount(card.suit)
        val ledBefore = memory.timesSuitWasLed(card.suit)

        var score = 0.0

        if (isTrump) {
            val shouldPullTrumps =
                (myTrumps.size >= 5 && memory.remainingTrumpsOut() > 0) ||
                    (isBoss && myTrumps.size >= 4 && !memory.opponentsOutOfTrumps()) ||
                    (isHakem && myTrumps.size >= 4 && ledBefore == 0 && isBoss) ||
                    ((kotPush || urgentToWin) && isBoss && memory.remainingTrumpsOut() > 0)

            score += if (shouldPullTrumps) {
                if (isBoss) 34.0 else 18.0 + (15 - card.rank.value) * 0.4
            } else {
                // Save trumps unless forced or holding all remaining
                if (memory.opponentsOutOfTrumps()) 26.0 - (if (isBoss) 0.0 else 5.0)
                else -8.0 - card.rank.value * 0.5
            }

            if (isMaster && myTrumps.size >= 2 && !isBoss && shouldPullTrumps) {
                // Preserve high non-boss trump honors when pulling with low cards
                val hasAceOrKing = myTrumps.any { it.rank.value >= 13 }
                if (hasAceOrKing && card.rank.value <= 10) score += 6.0
            }
            return score
        }

        // Side-suit leading strategy
        if (isBoss) {
            score += 36.0
            // Big warning if opponent is known void and still has trumps!
            if (oppVoid && !memory.opponentsOutOfTrumps()) {
                score -= 24.0
            }
            // Also be cautious on later leads of a suit when opponents have trumps
            if (isMaster && ledBefore >= 2 && !memory.opponentsOutOfTrumps() && unseen <= 3) {
                score -= 10.0
            }
            // Bonus if partner is void — partner might be able to throw garbage? No, wait for partner void only for low leads
            if (kotPush || avoidKot || urgentToWin) {
                score += 6.0
            }
            return score
        }

        // Partner void signal: lead low in that suit so partner can ruff!
        if (partnerVoid && !memory.opponentsOutOfTrumps() && !oppVoid) {
            score += 22.0 + (14 - card.rank.value) * 0.5
        }

        // Leading from a short suit to create a void (especially when we hold trumps!)
        if (myTrumps.isNotEmpty() && countInSuit <= 2 && !oppVoid) {
            score += 10.0 + (14 - card.rank.value) * 0.6
        }

        // Avoid leading unguarded King or Queen into unseen Ace
        val higherOut = memory.higherUnseenCount(card)
        if (higherOut > 0 && card.rank in setOf(Rank.KING, Rank.QUEEN, Rank.JACK)) {
            if (countInSuit <= 2) {
                score -= 11.0
            } else {
                // Wait for suit to develop; don't gift the Ace
                score -= 5.0
            }
        }

        // Master bonus: avoid leading into opponent's known void (ruff-and-sluff / wasted trick)
        if (isMaster && oppVoid && !memory.opponentsOutOfTrumps()) {
            score -= 14.0
        }

        // Prefer low card of a safe suit with high unseen count
        if (card.rank.value <= 8) {
            score += 8.0 + unseen * 0.6
        }

        // Strong sequence lead (e.g., K-Q-J) to force out Ace cleanly
        if (isMaster && higherOut == 1) {
            val sequenceLength = countConsecutiveBelow(card, hand)
            if (sequenceLength >= 2) {
                score += 12.0
            }
        }

        return score
    }

    private fun scoreFollowCard(
        seat: PlayerSeat,
        card: Card,
        hand: List<Card>,
        suitCounts: Map<Suit, Int>,
        currentTrick: List<PlayedCard>,
        hokmSuit: Suit,
        memory: MemoryTracker,
        urgentToWin: Boolean,
        kotPush: Boolean,
        avoidKot: Boolean,
        isMaster: Boolean
    ): Double {
        val ledSuit = currentTrick.first().card.suit
        val currentWinner = RuleEngine.determineTrickWinner(currentTrick, hokmSuit)
        val partnerWinning = currentWinner.seat == seat.partnerSeat()
        val position = currentTrick.size // 1=2nd seat, 2=3rd seat, 3=4th/last seat
        val isLastSeat = position == 3
        val canWin = RuleEngine.isCardCurrentlyWinning(card, currentTrick, hokmSuit)
        val isTrump = card.suit == hokmSuit
        val isFollowingSuit = card.suit == ledSuit
        val isBoss = memory.isBossInSuit(card)
        val hasTrumpInTrick = currentTrick.any { it.card.suit == hokmSuit }

        var score = 0.0

        // --- PARTNER IS CURRENTLY WINNING ---
        if (partnerWinning) {
            val partnerBeatProb = if (isLastSeat) {
                0.0
            } else {
                memory.probabilityOpponentBeats(currentWinner.card)
            }

            if (isLastSeat || partnerBeatProb < 0.25 || currentWinner.card.suit == hokmSuit && currentWinner.card.rank.value >= 11) {
                // Safe! Dump lowest useless card and protect honors/trumps
                score += 20.0 + discardDesirability(card, hand, suitCounts, hokmSuit, memory, isMaster)
                // Slight penalty for overtaking partner unnecessarily
                if (canWin) score -= 18.0
                return score
            } else {
                // Partner's card looks vulnerable (e.g., partner led a 6 in 2nd seat)
                if (canWin && !isTrump && isFollowingSuit) {
                    if (isBoss || card.rank.value >= 13) {
                        score += 24.0 - card.rank.value * 0.2
                    } else {
                        score += 12.0 + (15 - card.rank.value) * 0.3
                    }
                    // If partner's card is reasonably strong (e.g., Q or K), don't overtake unless needed
                    if (currentWinner.card.rank.value >= 12 && !urgentToWin) {
                        score -= 10.0
                    }
                    return score
                }
                // Otherwise let partner ride and discard smartly
                return 16.0 + discardDesirability(card, hand, suitCounts, hokmSuit, memory, isMaster)
            }
        }

        // --- OPPONENT IS CURRENTLY WINNING ---
        if (canWin) {
            if (isFollowingSuit) {
                // Winning cleanly in the led suit!
                val winSafety = if (isLastSeat) 1.0 else 1.0 - memory.probabilityOpponentBeats(card)
                score += 26.0 + winSafety * 12.0

                // "Win as cheaply as possible" principle (crucial human pro skill!)
                score += (15 - card.rank.value) * 0.8

                // In 3rd seat, if holding boss card vs mid card that likely loses, play the boss
                if (position == 2 && !isBoss && winSafety < 0.35 && !urgentToWin) {
                    score -= 14.0
                }
                if (isBoss) score += 4.0
                if (urgentToWin || kotPush || avoidKot) score += 8.0
                return score
            }

            if (isTrump && !hasTrumpInTrick) {
                // Ruffing / cutting opponent's trick!
                val trickValue = trickImportance(currentTrick, urgentToWin, kotPush, avoidKot)
                score += 22.0 + trickValue

                // Use lowest winning trump to preserve trump power
                score += (15 - card.rank.value) * 1.15

                // Risk check: if an opponent after us is ALSO void in ledSuit, beware over-trump!
                if (isMaster && !isLastSeat) {
                    val remainingOppAfterUs = seatsAfterCurrent(seat, currentTrick)
                        .filter { it.isOpponentOf(seat) }
                        .any { memory.isVoid(it, ledSuit) && !memory.isVoid(it, hokmSuit) }
                    if (remainingOppAfterUs && card.rank.value <= 9) {
                        score -= 4.0 // Consider cutting slightly higher if affordable
                    }
                }
                return score
            }

            if (isTrump && hasTrumpInTrick) {
                // Over-trumping opponent's trump!
                score += 20.0 + (15 - card.rank.value) * 1.2
                if (urgentToWin || avoidKot || kotPush) score += 10.0
                // Don't blow Ace of trumps on an unimportant early trick if holding few trumps
                if (card.rank == Rank.ACE && !urgentToWin && (suitCounts[hokmSuit] ?: 0) <= 2) {
                    score -= 6.0
                }
                return score
            }
        }

        // --- CANNOT WIN (OR CHOOSING TO DUCK) ---
        return discardDesirability(card, hand, suitCounts, hokmSuit, memory, isMaster)
    }

    /**
     * Higher value = better card to throw away (shed losers, create voids, protect boss cards & trumps).
     */
    private fun discardDesirability(
        card: Card,
        hand: List<Card>,
        suitCounts: Map<Suit, Int>,
        hokmSuit: Suit,
        memory: MemoryTracker,
        isMaster: Boolean
    ): Double {
        if (card.suit == hokmSuit) {
            return -22.0 - card.rank.value * 0.9
        }
        var score = (14 - card.rank.value) * 1.25

        // Never casually discard an Ace or boss card!
        if (card.rank == Rank.ACE) score -= 24.0
        else if (memory.isBossInSuit(card)) score -= 18.0
        else if (card.rank == Rank.KING && (suitCounts[card.suit] ?: 0) >= 2) score -= 11.0
        else if (card.rank == Rank.QUEEN && (suitCounts[card.suit] ?: 0) >= 3) score -= 6.0

        // Pro/Master bonus for voiding a short side suit when we hold trumps!
        val countInSuit = suitCounts[card.suit] ?: 1
        val myTrumpCount = hand.count { it.suit == hokmSuit }
        if (myTrumpCount > 0 && countInSuit == 1 && card.rank.value <= 11) {
            score += if (isMaster) 9.5 else 6.0
        } else if (myTrumpCount > 0 && countInSuit == 2 && card.rank.value <= 9) {
            score += 3.5
        }

        return score
    }

    private fun chooseLowestDiscard(
        legal: List<Card>,
        hokmSuit: Suit,
        memory: MemoryTracker
    ): Card {
        return legal.minBy { card ->
            val trumpPenalty = if (card.suit == hokmSuit) 100 else 0
            val bossPenalty = if (memory.isBossInSuit(card)) 40 else 0
            trumpPenalty + bossPenalty + card.rank.value
        }
    }

    private fun trickImportance(
        currentTrick: List<PlayedCard>,
        urgentToWin: Boolean,
        kotPush: Boolean,
        avoidKot: Boolean
    ): Double {
        var importance = 0.0
        if (urgentToWin) importance += 8.0
        if (kotPush || avoidKot) importance += 7.0
        // High cards played by opponents make the trick worth grabbing
        if (currentTrick.any { it.card.rank == Rank.ACE }) importance += 6.0
        if (currentTrick.any { it.card.rank == Rank.KING }) importance += 3.0
        return importance
    }

    private fun countConsecutiveBelow(card: Card, hand: List<Card>): Int {
        val ranks = hand.filter { it.suit == card.suit }.map { it.rank.value }.toSet()
        var count = 1
        var v = card.rank.value - 1
        while (v in ranks) {
            count++
            v--
        }
        return count
    }

    private fun seatsAfterCurrent(currentSeat: PlayerSeat, currentTrick: List<PlayedCard>): List<PlayerSeat> {
        val played = currentTrick.map { it.seat }.toSet() + currentSeat
        val remaining = mutableListOf<PlayerSeat>()
        var next = currentSeat.nextSeat()
        while (next !in played && remaining.size < 3) {
            remaining.add(next)
            next = next.nextSeat()
        }
        return remaining
    }
}
