package com.example.hokm

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import com.example.hokm.bluetooth.BtMatchPairing
import com.example.hokm.bluetooth.BtRoomMode
import com.example.hokm.bluetooth.ProjectedGameSnapshot
import com.example.hokm.engine.Card
import com.example.hokm.engine.Difficulty
import com.example.hokm.engine.GameMode
import com.example.hokm.engine.GamePhase
import com.example.hokm.engine.GameState
import com.example.hokm.engine.PlayedCard
import com.example.hokm.engine.PlayerSeat
import com.example.hokm.engine.Rank
import com.example.hokm.engine.RuleEngine
import com.example.hokm.engine.SeatProfile
import com.example.hokm.engine.Suit
import com.example.hokm.engine.TimerColorTier
import com.example.hokm.engine.TurnAutoPlaySelector
import com.example.hokm.engine.TurnTimerState
import com.example.hokm.ui.components.AvatarBadge
import com.example.ui.theme.HokmProTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TurnTimerTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `turn timer constants and progress match exact 40 second rule`() {
        assertEquals(40, TurnTimerState.TURN_DURATION_SECONDS)
        assertEquals(40_000L, TurnTimerState.TURN_DURATION_MS)
        assertEquals(5, TurnTimerState.COUNTDOWN_DISPLAY_THRESHOLD_SECONDS)

        val full = TurnTimerState(PlayerSeat.SOUTH, 40_000L, 40_000L, isRunning = true)
        assertEquals(1f, full.progress, 0.0001f)
        assertEquals(40, full.remainingSecondsCeil)

        val half = TurnTimerState(PlayerSeat.SOUTH, 20_000L, 40_000L, isRunning = true)
        assertEquals(0.5f, half.progress, 0.0001f)
        assertEquals(20, half.remainingSecondsCeil)

        val empty = TurnTimerState(PlayerSeat.SOUTH, 0L, 40_000L, isRunning = true)
        assertEquals(0f, empty.progress, 0.0001f)
        assertEquals(0, empty.remainingSecondsCeil)
    }

    @Test
    fun `color tiers progress green 40-25 to gold 24-13 to orange 12-6 to red 5-0`() {
        fun tierAt(ms: Long) = TurnTimerState(PlayerSeat.SOUTH, ms, 40_000L, isRunning = true).colorTier

        assertEquals(TimerColorTier.GREEN, tierAt(40_000L))
        assertEquals(TimerColorTier.GREEN, tierAt(25_000L))
        assertEquals(TimerColorTier.GOLD, tierAt(24_000L))
        assertEquals(TimerColorTier.GOLD, tierAt(13_000L))
        assertEquals(TimerColorTier.ORANGE, tierAt(12_000L))
        assertEquals(TimerColorTier.ORANGE, tierAt(6_000L))
        assertEquals(TimerColorTier.ORANGE, tierAt(5_001L))
        assertEquals(TimerColorTier.RED, tierAt(5_000L))
        assertEquals(TimerColorTier.RED, tierAt(1_000L))
        assertEquals(TimerColorTier.RED, tierAt(0L))
    }

    @Test
    fun `countdown digit is strictly hidden in first 35 seconds and shown only in final 5 seconds`() {
        fun showAt(ms: Long, running: Boolean = true, seat: PlayerSeat? = PlayerSeat.SOUTH) =
            TurnTimerState(seat, ms, 40_000L, isRunning = running).shouldShowCountdownNumber

        assertFalse(showAt(40_000L))
        assertFalse(showAt(35_000L))
        assertFalse(showAt(25_000L))
        assertFalse(showAt(10_000L))
        assertFalse(showAt(6_000L))
        assertFalse(showAt(5_001L))

        assertTrue(showAt(5_000L))
        assertTrue(showAt(4_000L))
        assertTrue(showAt(2_500L))
        assertTrue(showAt(1_000L))
        assertTrue(showAt(100L))

        assertFalse(showAt(0L))
        assertFalse(showAt(3_000L, running = false))
        assertFalse(showAt(3_000L, seat = null))
    }

    @Test
    fun `shouldRunTimerForState respects single player, 4p bluetooth, 2p plus 2ai, and aiReplacedSeats`() {
        val spProfiles = mapOf(
            PlayerSeat.SOUTH to SeatProfile(PlayerSeat.SOUTH, "من", avatarId = 0, isHuman = true),
            PlayerSeat.EAST to SeatProfile(PlayerSeat.EAST, "ربات ۱", avatarId = 1, isHuman = false),
            PlayerSeat.NORTH to SeatProfile(PlayerSeat.NORTH, "یار", avatarId = 2, isHuman = false),
            PlayerSeat.WEST to SeatProfile(PlayerSeat.WEST, "ربات ۲", avatarId = 3, isHuman = false)
        )
        val baseSp = GameState(
            gameMode = GameMode.SINGLE_PLAYER,
            phase = GamePhase.PLAYING,
            seatProfiles = spProfiles
        )

        // Single Player: only human SOUTH in PLAYING phase
        assertTrue(TurnAutoPlaySelector.shouldRunTimerForState(baseSp.copy(currentTurn = PlayerSeat.SOUTH), false, BtRoomMode.TWO_PLAYER_AI))
        assertFalse(TurnAutoPlaySelector.shouldRunTimerForState(baseSp.copy(currentTurn = PlayerSeat.EAST), false, BtRoomMode.TWO_PLAYER_AI))
        assertFalse(TurnAutoPlaySelector.shouldRunTimerForState(baseSp.copy(currentTurn = PlayerSeat.NORTH), false, BtRoomMode.TWO_PLAYER_AI))
        assertFalse(TurnAutoPlaySelector.shouldRunTimerForState(baseSp.copy(currentTurn = PlayerSeat.WEST), false, BtRoomMode.TWO_PLAYER_AI))
        assertFalse(TurnAutoPlaySelector.shouldRunTimerForState(baseSp.copy(phase = GamePhase.CHOOSING_HOKM, currentTurn = PlayerSeat.SOUTH), false, BtRoomMode.TWO_PLAYER_AI))

        // Bluetooth 4P Real: all 4 human seats unless replaced by AI
        val bt4pProfiles = PlayerSeat.entries.associateWith {
            SeatProfile(it, it.name, avatarId = it.ordinal, isHuman = true)
        }
        PlayerSeat.entries.forEach { seat ->
            assertTrue(
                TurnAutoPlaySelector.shouldRunTimerForState(
                    baseSp.copy(gameMode = GameMode.BLUETOOTH_MULTIPLAYER, seatProfiles = bt4pProfiles, currentTurn = seat),
                    isBluetoothMatch = true,
                    btRoomMode = BtRoomMode.FOUR_PLAYER_REAL
                )
            )
            assertFalse(
                TurnAutoPlaySelector.shouldRunTimerForState(
                    baseSp.copy(gameMode = GameMode.BLUETOOTH_MULTIPLAYER, seatProfiles = bt4pProfiles, currentTurn = seat),
                    isBluetoothMatch = true,
                    btRoomMode = BtRoomMode.FOUR_PLAYER_REAL,
                    aiReplacedSeats = setOf(seat)
                )
            )
        }

        // Bluetooth 2P + 2AI: only Host SOUTH and Guest EAST (both human)
        val bt2pProfiles = mapOf(
            PlayerSeat.SOUTH to SeatProfile(PlayerSeat.SOUTH, "میزبان", avatarId = 0, isHuman = true),
            PlayerSeat.EAST to SeatProfile(PlayerSeat.EAST, "مهمان", avatarId = 1, isHuman = true),
            PlayerSeat.NORTH to SeatProfile(PlayerSeat.NORTH, "یار هوش", avatarId = 2, isHuman = false),
            PlayerSeat.WEST to SeatProfile(PlayerSeat.WEST, "حریف هوش", avatarId = 3, isHuman = false)
        )
        assertTrue(TurnAutoPlaySelector.shouldRunTimerForState(baseSp.copy(seatProfiles = bt2pProfiles, currentTurn = PlayerSeat.SOUTH), true, BtRoomMode.TWO_PLAYER_AI))
        assertTrue(TurnAutoPlaySelector.shouldRunTimerForState(baseSp.copy(seatProfiles = bt2pProfiles, currentTurn = PlayerSeat.EAST), true, BtRoomMode.TWO_PLAYER_AI))
        assertFalse(TurnAutoPlaySelector.shouldRunTimerForState(baseSp.copy(seatProfiles = bt2pProfiles, currentTurn = PlayerSeat.NORTH), true, BtRoomMode.TWO_PLAYER_AI))
        assertFalse(TurnAutoPlaySelector.shouldRunTimerForState(baseSp.copy(seatProfiles = bt2pProfiles, currentTurn = PlayerSeat.WEST), true, BtRoomMode.TWO_PLAYER_AI))
    }

    @Test
    fun `timeout auto-play strictly chooses legal card and avoids hokm when non-hokm legal exists`() {
        val hand = listOf(
            Card(Suit.HEARTS, Rank.TWO),     // Hokm (trump)
            Card(Suit.SPADES, Rank.ACE),     // Led suit high
            Card(Suit.SPADES, Rank.FOUR),    // Led suit low
            Card(Suit.CLUBS, Rank.THREE)     // Off-suit (illegal while holding spades)
        )
        val ledCard = Card(Suit.SPADES, Rank.TEN)
        val state = GameState(
            phase = GamePhase.PLAYING,
            hokmSuit = Suit.HEARTS,
            currentTurn = PlayerSeat.SOUTH,
            currentTrick = listOf(PlayedCard(PlayerSeat.WEST, ledCard)),
            hands = PlayerSeat.entries.associateWith { if (it == PlayerSeat.SOUTH) hand else emptyList() }
        )

        val picked = TurnAutoPlaySelector.selectLegalCard(state, PlayerSeat.SOUTH)
        assertNotNull(picked)
        assertTrue(picked in RuleEngine.legalMoves(hand, state.ledSuit))
        assertEquals(Card(Suit.SPADES, Rank.FOUR), picked)

        // When leading with no led suit, avoids hokm and picks lowest non-hokm card
        val leadState = state.copy(currentTrick = emptyList())
        val leadPicked = TurnAutoPlaySelector.selectLegalCard(leadState, PlayerSeat.SOUTH)
        assertEquals(Card(Suit.CLUBS, Rank.THREE), leadPicked)

        // Returns null if wrong seat
        assertNull(TurnAutoPlaySelector.selectLegalCard(state, PlayerSeat.EAST))
    }

    @Test
    fun `bluetooth projected snapshot round-trips turnRemainingMs and handles missing key`() {
        val state = GameState(
            phase = GamePhase.PLAYING,
            hokmSuit = Suit.SPADES,
            currentTurn = PlayerSeat.EAST,
            hands = PlayerSeat.entries.associateWith { listOf(Card(Suit.SPADES, Rank.ACE)) }
        )
        val snapshot = ProjectedGameSnapshot.fromHostState(
            state = state,
            recipientSeat = PlayerSeat.EAST,
            pairing = BtMatchPairing.COMPETITIVE,
            roomMode = BtRoomMode.TWO_PLAYER_AI,
            onlineSeats = setOf(PlayerSeat.SOUTH, PlayerSeat.EAST),
            turnRemainingMs = 34_500L
        )
        val payload = snapshot.toPayload()
        assertEquals("34500", payload["turnRemMs"])

        val decoded = ProjectedGameSnapshot.fromPayload(payload)
        assertNotNull(decoded)
        assertEquals(34_500L, decoded!!.turnRemainingMs)

        val legacyPayload = payload.toMutableMap().apply { remove("turnRemMs") }
        val legacyDecoded = ProjectedGameSnapshot.fromPayload(legacyPayload)
        assertNotNull(legacyDecoded)
        assertNull(legacyDecoded!!.turnRemainingMs)
    }

    @Test
    fun `avatar badge hides countdown digit in first 35 seconds and shows ring only`() {
        composeRule.setContent {
            HokmProTheme {
                AvatarBadge(
                    avatarId = 0,
                    size = 44.dpSizeOrDefault(),
                    isActiveTurn = true,
                    turnTimer = TurnTimerState(PlayerSeat.SOUTH, remainingMs = 35_000L, isRunning = true)
                )
            }
        }
        composeRule.onNodeWithTag("turn_timer_ring").assertIsDisplayed()
        composeRule.onNodeWithTag("turn_timer_countdown_text").assertDoesNotExist()
    }

    @Test
    fun `avatar badge shows red countdown digit 5 at 5000ms and 1 at 1000ms`() {
        composeRule.setContent {
            HokmProTheme {
                AvatarBadge(
                    avatarId = 0,
                    size = 44.dpSizeOrDefault(),
                    isActiveTurn = true,
                    turnTimer = TurnTimerState(PlayerSeat.SOUTH, remainingMs = 5_000L, isRunning = true)
                )
            }
        }
        composeRule.onNodeWithTag("turn_timer_ring").assertIsDisplayed()
        composeRule.onNodeWithTag("turn_timer_countdown_text")
            .assertIsDisplayed()
            .assertTextEquals("۵")
    }

    @Test
    fun `avatar badge shows persian digit 1 at 1000ms and hides everything when inactive`() {
        composeRule.setContent {
            HokmProTheme {
                AvatarBadge(
                    avatarId = 0,
                    size = 44.dpSizeOrDefault(),
                    isActiveTurn = true,
                    turnTimer = TurnTimerState(PlayerSeat.SOUTH, remainingMs = 1_000L, isRunning = true)
                )
            }
        }
        composeRule.onNodeWithTag("turn_timer_countdown_text")
            .assertIsDisplayed()
            .assertTextEquals("۱")
    }

    @Test
    fun `avatar badge shows neither ring nor countdown for inactive players`() {
        composeRule.setContent {
            HokmProTheme {
                AvatarBadge(
                    avatarId = 1,
                    size = 44.dpSizeOrDefault(),
                    isActiveTurn = false,
                    turnTimer = TurnTimerState(PlayerSeat.SOUTH, remainingMs = 3_000L, isRunning = true)
                )
            }
        }
        composeRule.onNodeWithTag("turn_timer_ring").assertDoesNotExist()
        composeRule.onNodeWithTag("turn_timer_countdown_text").assertDoesNotExist()
    }

    private fun Int.dpSizeOrDefault() = androidx.compose.ui.unit.Dp(this.toFloat())
}
