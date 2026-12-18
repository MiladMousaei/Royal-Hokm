package com.example.hokm.engine

import kotlin.random.Random

/**
 * Handles creation, Fisher-Yates shuffling, and authentic Hokm 5+4+4 dealing
 * of a standard 52-card deck with zero duplicates.
 */
class DeckManager(
    private val random: Random = Random.Default
) {
    fun createStandardDeck(): List<Card> {
        val deck = ArrayList<Card>(52)
        for (suit in Suit.entries) {
            for (rank in Rank.entries) {
                deck.add(Card(suit, rank))
            }
        }
        return deck
    }

    fun shuffle(deck: List<Card>): List<Card> {
        val mutable = deck.toMutableList()
        for (i in mutable.lastIndex downTo 1) {
            val j = random.nextInt(i + 1)
            val tmp = mutable[i]
            mutable[i] = mutable[j]
            mutable[j] = tmp
        }
        return mutable
    }

    /**
     * Deals a complete 52-card deck following authentic Iranian Hokm order starting from Hakem:
     * Batch 1: 5 cards each
     * Batch 2: 4 cards each
     * Batch 3: 4 cards each
     *
     * Returns both the initial 5-card hands (for Hokm choice) and the remaining 8-card batches
     * so Hakem chooses Hokm strictly from their first 5 cards.
     */
    fun dealForHand(hakem: PlayerSeat): DealResult {
        val shuffled = shuffle(createStandardDeck())
        val dealOrder = buildDealOrder(hakem)

        val initialFive = mutableMapOf<PlayerSeat, MutableList<Card>>()
        val remainingEight = mutableMapOf<PlayerSeat, MutableList<Card>>()
        PlayerSeat.entries.forEach {
            initialFive[it] = mutableListOf()
            remainingEight[it] = mutableListOf()
        }

        var cursor = 0
        // First 5 cards to each player starting with Hakem
        for (seat in dealOrder) {
            repeat(5) {
                initialFive[seat]!!.add(shuffled[cursor++])
            }
        }
        // Second batch: 4 cards each
        for (seat in dealOrder) {
            repeat(4) {
                remainingEight[seat]!!.add(shuffled[cursor++])
            }
        }
        // Third batch: 4 cards each
        for (seat in dealOrder) {
            repeat(4) {
                remainingEight[seat]!!.add(shuffled[cursor++])
            }
        }

        check(cursor == 52) { "Expected all 52 cards dealt, got $cursor" }

        return DealResult(
            initialFive = initialFive.mapValues { it.value.toList() },
            remainingEight = remainingEight.mapValues { it.value.toList() }
        )
    }

    /**
     * Picks the starting Hakem fairly across all four seats.
     */
    fun selectInitialHakem(): PlayerSeat {
        return PlayerSeat.entries[random.nextInt(PlayerSeat.entries.size)]
    }

    private fun buildDealOrder(hakem: PlayerSeat): List<PlayerSeat> {
        val order = ArrayList<PlayerSeat>(4)
        var current = hakem
        repeat(4) {
            order.add(current)
            current = current.nextSeat()
        }
        return order
    }

    /**
     * Verifies deck integrity: exactly 52 unique valid cards.
     */
    fun verifyIntegrity(hands: Map<PlayerSeat, List<Card>>): Boolean {
        val allCards = hands.values.flatten()
        if (allCards.size != 52) return false
        if (allCards.toSet().size != 52) return false
        return hands.values.all { it.size == 13 }
    }
}

data class DealResult(
    val initialFive: Map<PlayerSeat, List<Card>>,
    val remainingEight: Map<PlayerSeat, List<Card>>
)
