package com.example.hokm

import com.example.hokm.engine.Card
import com.example.hokm.engine.PlayedCard
import com.example.hokm.engine.PlayerManager
import com.example.hokm.engine.PlayerSeat
import com.example.hokm.engine.Rank
import com.example.hokm.engine.ReactionCooldownTracker
import com.example.hokm.engine.ReactionType
import com.example.hokm.engine.RuleEngine
import com.example.hokm.engine.Suit
import com.example.hokm.engine.Team
import com.example.hokm.engine.TrumpCutDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameplayEffectsTest {

    @Test
    fun `exactly 12 bespoke reactions exist with unique ids and labels`() {
        val all = ReactionType.entries
        assertEquals(12, all.size)
        assertEquals(12, all.map { it.id }.toSet().size)
        assertEquals(12, all.map { it.englishLabel }.toSet().size)
        assertEquals(12, all.map { it.persianLabel }.toSet().size)
        assertEquals(12, all.map { it.styleKey }.toSet().size)

        val expectedNames = listOf(
            "Laughing", "Cool", "Angry", "Shocked", "Thinking", "Love",
            "Applause", "Fire", "Middle Finger", "Crown", "Crying", "Laughing Hard"
        )
        assertEquals(expectedNames, all.map { it.englishLabel })
    }

    @Test
    fun `reaction cooldown tracker enforces 2s anti-spam and blocks duplicates and invalid ids`() {
        val tracker = ReactionCooldownTracker(cooldownMs = 2000L)

        // Valid first reaction succeeds
        assertEquals(
            ReactionType.LAUGHING,
            tracker.recordIfAllowed("p1", "ev-1", "laughing", nowMs = 1000L)
        )
        // Within 2s -> blocked
        assertNull(tracker.recordIfAllowed("p1", "ev-2", "fire", nowMs = 2500L))
        assertEquals(500L, tracker.remainingCooldownMs("p1", nowMs = 2500L))

        // Different sender is unaffected by p1's cooldown
        assertEquals(
            ReactionType.CROWN,
            tracker.recordIfAllowed("p2", "ev-3", "crown", nowMs = 2500L)
        )

        // After 2s cooldown expires -> succeeds
        assertEquals(
            ReactionType.APPLAUSE,
            tracker.recordIfAllowed("p1", "ev-4", "applause", nowMs = 3000L)
        )

        // Duplicate eventId -> ALWAYS blocked even after cooldown
        assertNull(tracker.recordIfAllowed("p1", "ev-1", "applause", nowMs = 9000L))

        // Invalid reactionId -> blocked
        assertNull(tracker.recordIfAllowed("p1", "ev-5", "nonexistent_emoji", nowMs = 9000L))
        assertFalse(tracker.canTrigger("p1", "", "fire", nowMs = 9000L))
    }

    @Test
    fun `trump cut scenario 1 - trump beats non-trump lead and triggers`() {
        val trick = listOf(PlayedCard(PlayerSeat.SOUTH, Card(Suit.HEARTS, Rank.ACE)))
        val cut = TrumpCutDetector.detectTrumpCut(
            trickBeforePlay = trick,
            playedCard = Card(Suit.SPADES, Rank.TWO),
            seat = PlayerSeat.EAST,
            hokmSuit = Suit.SPADES,
            eventId = "cut-1"
        )
        assertNotNull("Low trump beating Ace of non-trump must trigger cut", cut)
        assertEquals("cut-1", cut!!.eventId)
        assertEquals(PlayerSeat.EAST, cut.seat)
        assertEquals(PlayerSeat.SOUTH, cut.previousWinnerSeat)
    }

    @Test
    fun `trump cut scenario 2 - weaker trump losing to stronger trump does NOT trigger`() {
        val trick = listOf(
            PlayedCard(PlayerSeat.SOUTH, Card(Suit.HEARTS, Rank.KING)),
            PlayedCard(PlayerSeat.EAST, Card(Suit.SPADES, Rank.JACK))
        )
        val cut = TrumpCutDetector.detectTrumpCut(
            trickBeforePlay = trick,
            playedCard = Card(Suit.SPADES, Rank.FIVE),
            seat = PlayerSeat.NORTH,
            hokmSuit = Suit.SPADES,
            eventId = "cut-2"
        )
        assertNull("Weaker trump that does NOT overtake winner must NOT trigger cut", cut)
    }

    @Test
    fun `trump cut scenario 3 - non-trump winning card and leading trump do NOT trigger`() {
        // Non-trump overtakes non-trump -> NOT a trump cut
        val nonTrumpTrick = listOf(PlayedCard(PlayerSeat.SOUTH, Card(Suit.CLUBS, Rank.TEN)))
        assertNull(
            TrumpCutDetector.detectTrumpCut(
                trickBeforePlay = nonTrumpTrick,
                playedCard = Card(Suit.CLUBS, Rank.ACE),
                seat = PlayerSeat.EAST,
                hokmSuit = Suit.DIAMONDS
            )
        )

        // Leading first card with trump -> NOT a trump cut
        assertNull(
            TrumpCutDetector.detectTrumpCut(
                trickBeforePlay = emptyList(),
                playedCard = Card(Suit.DIAMONDS, Rank.ACE),
                seat = PlayerSeat.SOUTH,
                hokmSuit = Suit.DIAMONDS
            )
        )
    }

    @Test
    fun `trump cut scenario 4 - higher trump overcutting lower trump triggers`() {
        val trick = listOf(
            PlayedCard(PlayerSeat.SOUTH, Card(Suit.HEARTS, Rank.QUEEN)),
            PlayedCard(PlayerSeat.EAST, Card(Suit.SPADES, Rank.FOUR)),
            PlayedCard(PlayerSeat.NORTH, Card(Suit.SPADES, Rank.TEN))
        )
        val cut = TrumpCutDetector.detectTrumpCut(
            trickBeforePlay = trick,
            playedCard = Card(Suit.SPADES, Rank.KING),
            seat = PlayerSeat.WEST,
            hokmSuit = Suit.SPADES,
            eventId = "cut-4"
        )
        assertNotNull("Overcutting with a higher trump changes the winner and must trigger", cut)
        assertEquals(PlayerSeat.WEST, cut!!.seat)
        assertEquals(PlayerSeat.NORTH, cut.previousWinnerSeat)
    }

    @Test
    fun `trump cut scenario 5 - cutting while teammate is winning changes winner seat and triggers`() {
        val trick = listOf(
            PlayedCard(PlayerSeat.SOUTH, Card(Suit.HEARTS, Rank.ACE)), // Team A winning
            PlayedCard(PlayerSeat.EAST, Card(Suit.HEARTS, Rank.THREE))
        )
        val cut = TrumpCutDetector.detectTrumpCut(
            trickBeforePlay = trick,
            playedCard = Card(Suit.SPADES, Rank.TWO), // Team A partner legally plays trump (void in Hearts)
            seat = PlayerSeat.NORTH,
            hokmSuit = Suit.SPADES,
            eventId = "cut-5"
        )
        assertNotNull("Trump overtaking teammate's non-trump card changes trick winner seat", cut)
        assertEquals(PlayerSeat.NORTH, cut!!.seat)
        assertEquals(PlayerSeat.SOUTH, cut.previousWinnerSeat)
    }

    @Test
    fun `trump cut STRICT RULE - leading a trick with trump and following trumps must NOT trigger`() {
        // Case A: Leading trump (5 of Hearts when Hearts is trump), second player plays Ace of Hearts (trump)
        val trumpLedTwoCards = listOf(
            PlayedCard(PlayerSeat.SOUTH, Card(Suit.HEARTS, Rank.FIVE))
        )
        assertFalse(
            "Leading trump and overtaking with higher trump MUST NOT be a trump cut",
            RuleEngine.isTrumpCutPlay(
                trickBeforePlay = trumpLedTwoCards,
                playedCard = Card(Suit.HEARTS, Rank.ACE),
                seat = PlayerSeat.EAST,
                trumpSuit = Suit.HEARTS
            )
        )
        assertNull(
            TrumpCutDetector.detectTrumpCut(
                trickBeforePlay = trumpLedTwoCards,
                playedCard = Card(Suit.HEARTS, Rank.ACE),
                seat = PlayerSeat.EAST,
                hokmSuit = Suit.HEARTS
            )
        )

        // Case B: Trump-led trick with MULTIPLE trumps played sequentially
        val trumpLedMultiple = listOf(
            PlayedCard(PlayerSeat.SOUTH, Card(Suit.SPADES, Rank.THREE)),
            PlayedCard(PlayerSeat.EAST, Card(Suit.SPADES, Rank.SEVEN)),
            PlayedCard(PlayerSeat.NORTH, Card(Suit.SPADES, Rank.QUEEN))
        )
        assertFalse(
            "Playing Ace of trump in a trump-led trick MUST NOT trigger trump cut",
            RuleEngine.isTrumpCutPlay(
                trickBeforePlay = trumpLedMultiple,
                playedCard = Card(Suit.SPADES, Rank.ACE),
                seat = PlayerSeat.WEST,
                trumpSuit = Suit.SPADES
            )
        )
        assertNull(
            TrumpCutDetector.detectTrumpCut(
                trickBeforePlay = trumpLedMultiple,
                playedCard = Card(Suit.SPADES, Rank.ACE),
                seat = PlayerSeat.WEST,
                hokmSuit = Suit.SPADES
            )
        )

        // Sanity check: Non-trump lead followed by trump cut returns TRUE in RuleEngine directly
        val nonTrumpLed = listOf(
            PlayedCard(PlayerSeat.SOUTH, Card(Suit.CLUBS, Rank.KING))
        )
        assertTrue(
            RuleEngine.isTrumpCutPlay(
                trickBeforePlay = nonTrumpLed,
                playedCard = Card(Suit.SPADES, Rank.TWO),
                seat = PlayerSeat.EAST,
                trumpSuit = Suit.SPADES
            )
        )
    }

    @Test
    fun `player manager provides exactly 6 unique studio avatars including 6th female classic avatar`() {
        val avatars = PlayerManager.avatarOptions
        assertEquals(6, avatars.size)
        assertEquals(6, avatars.map { it.id }.toSet().size)
        assertEquals(6, avatars.map { it.persianName }.toSet().size)
        assertEquals(6, avatars.map { it.styleKey }.toSet().size)
        assertEquals(listOf(0, 1, 2, 3, 4, 5), avatars.map { it.id })
        assertEquals("avatar_classic_f", avatars[5].styleKey)
        assertEquals("نگین", avatars[5].persianName)
    }

    @Test
    fun `kot and hakem kot authentic Iranian Hokm scoring rules`() {
        // 7-0 where Hakem's team WINS (opponent got 0) -> KOT = 2 points
        val kot = RuleEngine.calculateHandResult(
            handNumber = 1,
            tricksTeamA = 7,
            tricksTeamB = 0,
            hokmSuit = Suit.SPADES,
            currentHakem = PlayerSeat.SOUTH // Team A is Hakem
        )
        assertTrue(kot.isKot)
        assertFalse(kot.isHakemKot)
        assertEquals(2, kot.pointsAwarded)
        assertEquals(Team.TEAM_A, kot.winnerTeam)

        // 7-0 where Hakem's team LOSES (Hakem got 0) -> HAKEM KOT = 3 points
        val hakemKot = RuleEngine.calculateHandResult(
            handNumber = 2,
            tricksTeamA = 0,
            tricksTeamB = 7,
            hokmSuit = Suit.HEARTS,
            currentHakem = PlayerSeat.SOUTH // Team A is Hakem and lost 0-7
        )
        assertTrue(hakemKot.isKot)
        assertTrue(hakemKot.isHakemKot)
        assertEquals(3, hakemKot.pointsAwarded)
        assertEquals(Team.TEAM_B, hakemKot.winnerTeam)

        // Normal hand endings: 7-1, 7-2, 7-6 -> 1 point each
        for (loserTricks in listOf(1, 2, 6)) {
            val normal = RuleEngine.calculateHandResult(
                handNumber = 3,
                tricksTeamA = 7,
                tricksTeamB = loserTricks,
                hokmSuit = Suit.CLUBS,
                currentHakem = PlayerSeat.EAST
            )
            assertFalse("7-$loserTricks must NOT be Kot", normal.isKot)
            assertFalse("7-$loserTricks must NOT be Hakem Kot", normal.isHakemKot)
            assertEquals(1, normal.pointsAwarded)
        }
    }
}
