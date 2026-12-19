package com.example.hokm

import com.example.hokm.engine.AiDecisionEngine
import com.example.hokm.engine.Card
import com.example.hokm.engine.DeckManager
import com.example.hokm.engine.Difficulty
import com.example.hokm.engine.GameEngine
import com.example.hokm.engine.GameMode
import com.example.hokm.engine.GamePhase
import com.example.hokm.engine.MemoryTracker
import com.example.hokm.engine.PlayedCard
import com.example.hokm.engine.PlayerManager
import com.example.hokm.engine.PlayerSeat
import com.example.hokm.engine.Rank
import com.example.hokm.engine.RuleEngine
import com.example.hokm.engine.Suit
import com.example.hokm.engine.Team
import com.example.hokm.engine.TrickRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class HokmEngineTest {

    @Test
    fun `deck deals exactly 52 unique cards and 13 per player`() {
        val deckManager = DeckManager(Random(1234))
        repeat(20) {
            val dealt = deckManager.dealForHand(PlayerSeat.SOUTH)
            assertTrue(PlayerSeat.entries.all { dealt.initialFive[it]!!.size == 5 })
            assertTrue(PlayerSeat.entries.all { dealt.remainingEight[it]!!.size == 8 })

            val fullHands = PlayerSeat.entries.associateWith {
                dealt.initialFive[it]!! + dealt.remainingEight[it]!!
            }
            assertTrue("Deck integrity must hold", deckManager.verifyIntegrity(fullHands))
        }
    }

    @Test
    fun `rule engine forbids revoking when player holds led suit`() {
        val hand = listOf(
            Card(Suit.HEARTS, Rank.TWO),
            Card(Suit.SPADES, Rank.ACE),
            Card(Suit.CLUBS, Rank.KING)
        )
        assertTrue(RuleEngine.isLegalPlay(hand, Card(Suit.HEARTS, Rank.TWO), Suit.HEARTS))
        assertFalse(RuleEngine.isLegalPlay(hand, Card(Suit.SPADES, Rank.ACE), Suit.HEARTS))
        assertFalse(RuleEngine.isLegalPlay(hand, Card(Suit.CLUBS, Rank.KING), Suit.HEARTS))

        // If player is void in Diamonds, any card including trump is legal
        assertTrue(RuleEngine.isLegalPlay(hand, Card(Suit.SPADES, Rank.ACE), Suit.DIAMONDS))
        assertTrue(RuleEngine.isLegalPlay(hand, Card(Suit.CLUBS, Rank.KING), Suit.DIAMONDS))
    }

    @Test
    fun `trick winner resolves led suit and trump hierarchy accurately`() {
        val trickNoTrump = listOf(
            PlayedCard(PlayerSeat.SOUTH, Card(Suit.HEARTS, Rank.TEN)),
            PlayedCard(PlayerSeat.EAST, Card(Suit.HEARTS, Rank.ACE)),
            PlayedCard(PlayerSeat.NORTH, Card(Suit.CLUBS, Rank.KING)),
            PlayedCard(PlayerSeat.WEST, Card(Suit.HEARTS, Rank.QUEEN))
        )
        assertEquals(PlayerSeat.EAST, RuleEngine.determineTrickWinner(trickNoTrump, Suit.SPADES).seat)

        val trickWithTrumpCut = listOf(
            PlayedCard(PlayerSeat.SOUTH, Card(Suit.HEARTS, Rank.ACE)),
            PlayedCard(PlayerSeat.EAST, Card(Suit.SPADES, Rank.TWO)),
            PlayedCard(PlayerSeat.NORTH, Card(Suit.HEARTS, Rank.KING)),
            PlayedCard(PlayerSeat.WEST, Card(Suit.SPADES, Rank.FOUR))
        )
        assertEquals(PlayerSeat.WEST, RuleEngine.determineTrickWinner(trickWithTrumpCut, Suit.SPADES).seat)
    }

    @Test
    fun `kot and hakem kot scoring and hakem rotation work accurately`() {
        // Normal win: Hakem stays
        val normal = RuleEngine.calculateHandResult(1, 7, 4, Suit.HEARTS, PlayerSeat.SOUTH)
        assertEquals(1, normal.pointsAwarded)
        assertFalse(normal.isKot)
        assertEquals(PlayerSeat.SOUTH, normal.nextHakem)

        // Normal loss: Hakem passes counter-clockwise (SOUTH -> EAST)
        val loss = RuleEngine.calculateHandResult(2, 3, 7, Suit.HEARTS, PlayerSeat.SOUTH)
        assertEquals(1, loss.pointsAwarded)
        assertEquals(PlayerSeat.EAST, loss.nextHakem)

        // Kot (opponent didn't hold Hakem): 2 points
        val kot = RuleEngine.calculateHandResult(3, 7, 0, Suit.SPADES, PlayerSeat.SOUTH)
        assertTrue(kot.isKot)
        assertFalse(kot.isHakemKot)
        assertEquals(2, kot.pointsAwarded)

        // Hakem Kot (Hakem's team got zero tricks): 3 points!
        val hakemKot = RuleEngine.calculateHandResult(4, 0, 7, Suit.CLUBS, PlayerSeat.NORTH)
        assertTrue(hakemKot.isKot)
        assertTrue(hakemKot.isHakemKot)
        assertEquals(3, hakemKot.pointsAwarded)
        assertEquals(Team.TEAM_B, hakemKot.winnerTeam)
        assertEquals(PlayerSeat.WEST, hakemKot.nextHakem)
    }

    @Test
    fun `master ai respects partner winning and tracks public voids`() {
        val ai = AiDecisionEngine(Random(99))
        val hand = listOf(
            Card(Suit.HEARTS, Rank.ACE),
            Card(Suit.HEARTS, Rank.THREE),
            Card(Suit.CLUBS, Rank.FIVE)
        )
        // Partner NORTH is already winning last seat with Queen of Hearts (after Ace played earlier? Simulate last seat!)
        val trick = listOf(
            PlayedCard(PlayerSeat.EAST, Card(Suit.HEARTS, Rank.SIX)),
            PlayedCard(PlayerSeat.NORTH, Card(Suit.HEARTS, Rank.KING)),
            PlayedCard(PlayerSeat.WEST, Card(Suit.HEARTS, Rank.SEVEN))
        )
        val chosen = ai.chooseCard(
            seat = PlayerSeat.SOUTH,
            hand = hand,
            currentTrick = trick,
            completedTricks = emptyList(),
            hokmSuit = Suit.SPADES,
            difficulty = Difficulty.MASTER,
            teamTricks = 2,
            opponentTricks = 2,
            hakemSeat = PlayerSeat.NORTH
        )
        // Should dump 3 of Hearts instead of wasting Ace overtaking partner in 4th seat!
        assertEquals(Card(Suit.HEARTS, Rank.THREE), chosen)

        // Verify MemoryTracker detects public void when EAST throws Club on a Diamond lead
        val completed = listOf(
            TrickRecord(
                trickNumber = 1,
                leader = PlayerSeat.SOUTH,
                plays = listOf(
                    PlayedCard(PlayerSeat.SOUTH, Card(Suit.DIAMONDS, Rank.KING)),
                    PlayedCard(PlayerSeat.EAST, Card(Suit.CLUBS, Rank.TWO)),
                    PlayedCard(PlayerSeat.NORTH, Card(Suit.DIAMONDS, Rank.FOUR)),
                    PlayedCard(PlayerSeat.WEST, Card(Suit.DIAMONDS, Rank.FIVE))
                ),
                winner = PlayerSeat.SOUTH
            )
        )
        val memory = MemoryTracker(PlayerSeat.SOUTH, hand, completed, emptyList(), Suit.SPADES)
        assertTrue(memory.isVoid(PlayerSeat.EAST, Suit.DIAMONDS))
        assertFalse(memory.isVoid(PlayerSeat.WEST, Suit.DIAMONDS))
    }

    @Test
    fun `full simulated matches complete cleanly across all difficulties`() {
        val profiles = PlayerManager.buildSeatProfiles("تست", 0, GameMode.SINGLE_PLAYER)
        Difficulty.entries.forEach { diff ->
            val engine = GameEngine(DeckManager(Random(diff.ordinal + 7)))
            val ai = AiDecisionEngine(Random(diff.ordinal + 19))
            var state = engine.createNewMatch(
                gameMode = GameMode.SINGLE_PLAYER,
                difficulty = diff,
                targetMatchPoints = 3,
                seatProfiles = profiles,
                initialHakem = PlayerSeat.SOUTH
            )
            var guardSteps = 0
            while (state.phase != GamePhase.MATCH_COMPLETE && guardSteps < 2000) {
                guardSteps++
                state = when (state.phase) {
                    GamePhase.DEALING_INITIAL -> engine.finishInitialDeal(state)
                    GamePhase.CHOOSING_HOKM -> {
                        val suit = ai.chooseHokmSuit(state.hands[state.hakemSeat]!!, diff)
                        engine.selectHokm(state, suit)
                    }
                    GamePhase.DEALING_REMAINING -> engine.finishRemainingDeal(state)
                    GamePhase.PLAYING -> {
                        val seat = state.currentTurn
                        val card = ai.chooseCard(
                            seat = seat,
                            hand = state.hands[seat]!!,
                            currentTrick = state.currentTrick,
                            completedTricks = state.completedTricks,
                            hokmSuit = state.hokmSuit!!,
                            difficulty = diff,
                            teamTricks = state.teamTricks(seat.team),
                            opponentTricks = state.teamTricks(seat.team.opponent()),
                            hakemSeat = state.hakemSeat
                        )
                        val updated = engine.playCard(state, seat, card)
                        assertNotNull("AI must always choose a legal move ($diff)", updated)
                        updated!!
                    }
                    GamePhase.TRICK_COMPLETE -> engine.collectCompletedTrick(state)
                    GamePhase.HAND_COMPLETE -> engine.startNextHand(state)
                    GamePhase.MATCH_COMPLETE -> state
                }
            }
            assertEquals("Match must reach MATCH_COMPLETE for $diff", GamePhase.MATCH_COMPLETE, state.phase)
            assertTrue(state.scoreTeamA >= 3 || state.scoreTeamB >= 3)
        }
    }

    @Test
    fun `snapshot serialization round-trip preserves exact game state`() {
        val engine = GameEngine(DeckManager(Random(42)))
        val profiles = PlayerManager.buildSeatProfiles("میلاد", 1, GameMode.SINGLE_PLAYER)
        var state = engine.createNewMatch(GameMode.SINGLE_PLAYER, Difficulty.PRO, 7, profiles, PlayerSeat.SOUTH)
        state = engine.finishInitialDeal(state)
        state = engine.selectHokm(state, Suit.HEARTS)
        state = engine.finishRemainingDeal(state)

        // Play two legal cards
        val firstCard = state.hands[PlayerSeat.SOUTH]!!.first()
        state = engine.playCard(state, PlayerSeat.SOUTH, firstCard)!!
        val secondCard = RuleEngine.legalMoves(state.hands[PlayerSeat.EAST]!!, state.ledSuit).first()
        state = engine.playCard(state, PlayerSeat.EAST, secondCard)!!

        // Illegal out-of-turn play must return null
        assertNull(engine.playCard(state, PlayerSeat.SOUTH, state.hands[PlayerSeat.SOUTH]!!.first()))

        val raw = engine.serializeSnapshot(state)
        val restored = engine.deserializeSnapshot(raw, profiles)
        assertNotNull(restored)
        assertEquals(state.phase, restored!!.phase)
        assertEquals(state.hokmSuit, restored.hokmSuit)
        assertEquals(state.currentTurn, restored.currentTurn)
        assertEquals(state.currentTrick, restored.currentTrick)
        assertEquals(state.hands, restored.hands)
        assertEquals(state.scoreTeamA, restored.scoreTeamA)
        assertEquals(state.scoreTeamB, restored.scoreTeamB)
    }

    @Test
    fun `game has strictly two modes single player and bluetooth multiplayer`() {
        assertEquals(2, GameMode.entries.size)
        assertEquals(
            setOf(GameMode.SINGLE_PLAYER, GameMode.BLUETOOTH_MULTIPLAYER),
            GameMode.entries.toSet()
        )
    }

    @Test
    fun `avatar catalog has strictly 6 unique studio 3d avatars`() {
        val all = PlayerManager.avatarOptions
        assertEquals(6, all.size)
        assertEquals(listOf(0, 1, 2, 3, 4, 5), all.map { it.id })
        assertEquals(6, all.map { it.styleKey }.toSet().size)
        assertEquals(6, all.map { it.persianName }.toSet().size)

        val fourPlayerSeats = PlayerManager.buildSeatProfiles("میزبان", 0, GameMode.BLUETOOTH_MULTIPLAYER, fourPlayerReal = true)
        assertTrue("All 4 seats must be real humans in 4P mode", fourPlayerSeats.values.all { it.isHuman })
        assertEquals(Team.TEAM_A, PlayerSeat.SOUTH.team)
        assertEquals(Team.TEAM_A, PlayerSeat.NORTH.team)
        assertEquals(Team.TEAM_B, PlayerSeat.WEST.team)
        assertEquals(Team.TEAM_B, PlayerSeat.EAST.team)
    }
}

