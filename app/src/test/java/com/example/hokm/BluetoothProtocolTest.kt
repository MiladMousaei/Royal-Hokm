package com.example.hokm

import com.example.hokm.bluetooth.BtEnvelope
import com.example.hokm.bluetooth.BtMatchPairing
import com.example.hokm.bluetooth.BtMessageType
import com.example.hokm.bluetooth.BtRoomMode
import com.example.hokm.bluetooth.BtRoomPlayer
import com.example.hokm.bluetooth.BtRoomState
import com.example.hokm.bluetooth.HostMoveValidator
import com.example.hokm.bluetooth.MessageDeduplicator
import com.example.hokm.bluetooth.PlayerReactionPayload
import com.example.hokm.bluetooth.ProjectedGameSnapshot
import com.example.hokm.engine.Card
import com.example.hokm.engine.DeckManager
import com.example.hokm.engine.Difficulty
import com.example.hokm.engine.GameEngine
import com.example.hokm.engine.GameMode
import com.example.hokm.engine.PlayerManager
import com.example.hokm.engine.PlayerSeat
import com.example.hokm.engine.Rank
import com.example.hokm.engine.RuleEngine
import com.example.hokm.engine.Suit
import com.example.hokm.engine.Team
import com.example.hokm.engine.TrumpCutEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class BluetoothProtocolTest {

    @Test
    fun `envelope encodes and decodes Persian text and special delimiters safely`() {
        val original = BtEnvelope(
            msgId = "msg-uuid-123",
            seq = 42L,
            type = BtMessageType.JOIN_GAME,
            senderRole = "GUEST",
            payload = mapOf(
                "name" to "میلاد | تست & هم=تیمی",
                "avatarId" to "3"
            )
        )
        val wire = original.encode()
        val decoded = BtEnvelope.decode(wire)
        assertNotNull(decoded)
        assertEquals(original.msgId, decoded!!.msgId)
        assertEquals(original.seq, decoded.seq)
        assertEquals(original.type, decoded.type)
        assertEquals(original.senderRole, decoded.senderRole)
        assertEquals("میلاد | تست & هم=تیمی", decoded.payload["name"])
        assertEquals("3", decoded.payload["avatarId"])
    }

    @Test
    fun `deduplicator drops duplicate msgIds and replayed out-of-order sequences`() {
        val dedup = MessageDeduplicator()
        val first = BtEnvelope("id-1", 1L, BtMessageType.CARD_PLAYED, "GUEST", mapOf("card" to "SA"))
        val dupId = BtEnvelope("id-1", 2L, BtMessageType.CARD_PLAYED, "GUEST", mapOf("card" to "HK"))
        val oldSeq = BtEnvelope("id-2", 1L, BtMessageType.CARD_PLAYED, "GUEST", mapOf("card" to "HK"))
        val validNext = BtEnvelope("id-3", 2L, BtMessageType.CARD_PLAYED, "GUEST", mapOf("card" to "HK"))

        assertTrue(dedup.shouldAccept(first))
        assertFalse("Duplicate msgId must be rejected", dedup.shouldAccept(dupId))
        assertFalse("Replayed sequence number must be rejected", dedup.shouldAccept(oldSeq))
        assertTrue("Strictly advancing sequence must be accepted", dedup.shouldAccept(validNext))
    }

    @Test
    fun `projected snapshot NEVER leaks hidden cards of Host or AI players`() {
        val engine = GameEngine(DeckManager(Random(77)))
        val profiles = PlayerManager.buildSeatProfiles("میزبان", 0, GameMode.BLUETOOTH_MULTIPLAYER)
        var state = engine.createNewMatch(
            gameMode = GameMode.BLUETOOTH_MULTIPLAYER,
            difficulty = Difficulty.PRO,
            targetMatchPoints = 7,
            seatProfiles = profiles,
            initialHakem = PlayerSeat.SOUTH
        )
        state = engine.finishInitialDeal(state)
        state = engine.selectHokm(state, Suit.SPADES)
        state = engine.finishRemainingDeal(state)

        val guestSeat = PlayerSeat.EAST
        val projected = ProjectedGameSnapshot.fromHostState(state, guestSeat, BtMatchPairing.COMPETITIVE)
        val wirePayload = projected.toPayload()
        val decoded = ProjectedGameSnapshot.fromPayload(wirePayload)

        assertNotNull(decoded)
        assertEquals(state.hands[guestSeat], decoded!!.myHand)
        assertEquals(13, decoded.handCounts[PlayerSeat.SOUTH])
        assertEquals(13, decoded.handCounts[PlayerSeat.NORTH])
        assertEquals(13, decoded.handCounts[PlayerSeat.WEST])

        // Verify ZERO cards from Host or either AI appear anywhere inside serialized myHand/payload
        val forbiddenCardIds = (
            state.hands[PlayerSeat.SOUTH].orEmpty() +
                state.hands[PlayerSeat.NORTH].orEmpty() +
                state.hands[PlayerSeat.WEST].orEmpty()
            ).map { it.id }.toSet()

        val serializedHand = wirePayload["myHand"].orEmpty().split(',').filter { it.isNotEmpty() }
        assertTrue(
            "No hidden Host or AI card may ever appear in Guest payload",
            serializedHand.none { it in forbiddenCardIds }
        )
        assertEquals(13, serializedHand.size)
    }

    @Test
    fun `host validator blocks illegal forged cards and out-of-turn plays`() {
        val engine = GameEngine(DeckManager(Random(123)))
        val profiles = PlayerManager.buildSeatProfiles("میزبان", 0, GameMode.BLUETOOTH_MULTIPLAYER)
        var state = engine.createNewMatch(
            gameMode = GameMode.BLUETOOTH_MULTIPLAYER,
            difficulty = Difficulty.MASTER,
            targetMatchPoints = 7,
            seatProfiles = profiles,
            initialHakem = PlayerSeat.SOUTH
        )
        state = engine.finishInitialDeal(state)
        // Host SOUTH is Hakem -> Guest EAST cannot choose Hokm
        assertFalse(HostMoveValidator.validateGuestHokmChoice(state, PlayerSeat.EAST))

        state = engine.selectHokm(state, Suit.HEARTS)
        state = engine.finishRemainingDeal(state)

        // Turn is SOUTH -> Guest EAST cannot play out of turn
        val guestCard = state.hands[PlayerSeat.EAST]!!.first()
        assertFalse(HostMoveValidator.validateGuestCardPlay(state, PlayerSeat.EAST, guestCard))

        // Host leads a card -> now it's EAST's turn
        val hostCard = state.hands[PlayerSeat.SOUTH]!!.first()
        state = engine.playCard(state, PlayerSeat.SOUTH, hostCard)!!

        // Forged card not in Guest's hand (Host's own card!) must be rejected
        assertFalse(HostMoveValidator.validateGuestCardPlay(state, PlayerSeat.EAST, hostCard))

        // Legal card from Guest's hand must be accepted
        val legalGuestCard = RuleEngine.legalMoves(state.hands[PlayerSeat.EAST]!!, state.ledSuit).first()
        assertTrue(HostMoveValidator.validateGuestCardPlay(state, PlayerSeat.EAST, legalGuestCard))

        // If Guest holds led suit, attempting to play a different suit must be rejected
        val ledSuit = state.ledSuit!!
        val offSuitCard = state.hands[PlayerSeat.EAST]!!.firstOrNull { it.suit != ledSuit }
        val hasLedSuit = state.hands[PlayerSeat.EAST]!!.any { it.suit == ledSuit }
        if (hasLedSuit && offSuitCard != null) {
            assertFalse(HostMoveValidator.validateGuestCardPlay(state, PlayerSeat.EAST, offSuitCard))
        }
    }

    @Test
    fun `all 11 required bluetooth message types serialize cleanly`() {
        val requiredTypes = listOf(
            BtMessageType.CREATE_GAME,
            BtMessageType.JOIN_GAME,
            BtMessageType.GAME_READY,
            BtMessageType.START_GAME,
            BtMessageType.CARD_PLAYED,
            BtMessageType.TURN_CHANGED,
            BtMessageType.ROUND_FINISHED,
            BtMessageType.SCORE_UPDATED,
            BtMessageType.GAME_FINISHED,
            BtMessageType.RECONNECT,
            BtMessageType.GAME_STATE_SYNC,
            BtMessageType.ROOM_STATE
        )
        requiredTypes.forEachIndexed { idx, type ->
            val env = BtEnvelope(seq = (idx + 1).toLong(), type = type, senderRole = "HOST")
            val decoded = BtEnvelope.decode(env.encode())
            assertNotNull(decoded)
            assertEquals(type, decoded!!.type)
        }
    }

    @Test
    fun `four player room mode enforces capacity 4 and exact P1 P3 vs P2 P4 seating`() {
        assertEquals(2, BtRoomMode.TWO_PLAYER_AI.capacity)
        assertEquals(4, BtRoomMode.FOUR_PLAYER_REAL.capacity)
        assertEquals(listOf(PlayerSeat.WEST, PlayerSeat.NORTH, PlayerSeat.EAST), BtRoomMode.FOUR_PLAYER_REAL.remoteSeats)

        val partialRoom = BtRoomState(
            roomMode = BtRoomMode.FOUR_PLAYER_REAL,
            roomName = "میز شاهانه",
            hostName = "میلاد",
            difficulty = Difficulty.MEDIUM,
            players = listOf(
                BtRoomPlayer(PlayerSeat.SOUTH, "میلاد", 0, connected = true, isHost = true),
                BtRoomPlayer(PlayerSeat.WEST, "سهراب", 1, connected = true),
                BtRoomPlayer(PlayerSeat.NORTH, "تهمینه", 3, connected = true),
                BtRoomPlayer(PlayerSeat.EAST, "در انتظار", 4, connected = false)
            )
        )
        assertEquals(3, partialRoom.connectedHumanCount)
        assertTrue("2-4P multiplayer game may start with 3 humans (1 AI fill)", partialRoom.canStartMatch)
        assertEquals(1, partialRoom.aiFillCount)

        val hostOnlyRoom = partialRoom.copy(
            players = partialRoom.players.mapIndexed { idx, p -> p.copy(connected = idx == 0) }
        )
        assertEquals(1, hostOnlyRoom.connectedHumanCount)
        assertFalse("Multiplayer game must NOT start with only 1 connected human", hostOnlyRoom.canStartMatch)

        val fullRoom = partialRoom.copy(
            players = partialRoom.players.map { it.copy(connected = true) }
        )
        assertTrue("4P game may start once all 4 players are connected", fullRoom.canStartMatch)
        assertEquals(0, fullRoom.aiFillCount)

        val roundTrip = BtRoomState.fromPayload(fullRoom.toPayload())
        assertNotNull(roundTrip)
        assertEquals(BtRoomMode.FOUR_PLAYER_REAL, roundTrip!!.roomMode)
        assertEquals("میز شاهانه", roundTrip.roomName)
        assertEquals(4, roundTrip.connectedHumanCount)
    }

    @Test
    fun `four player mode isolates hidden cards for every single remote seat`() {
        val engine = GameEngine(DeckManager(Random(505)))
        val profiles = PlayerManager.buildSeatProfiles("میزبان", 0, GameMode.BLUETOOTH_MULTIPLAYER, fourPlayerReal = true)
        var state = engine.createNewMatch(
            gameMode = GameMode.BLUETOOTH_MULTIPLAYER,
            difficulty = Difficulty.PRO,
            targetMatchPoints = 7,
            seatProfiles = profiles,
            initialHakem = PlayerSeat.SOUTH
        )
        state = engine.finishInitialDeal(state)
        state = engine.selectHokm(state, Suit.DIAMONDS)
        state = engine.finishRemainingDeal(state)

        for (recipientSeat in BtRoomMode.FOUR_PLAYER_REAL.remoteSeats) {
            val projected = ProjectedGameSnapshot.fromHostState(
                state = state,
                recipientSeat = recipientSeat,
                pairing = BtMatchPairing.COMPETITIVE,
                roomMode = BtRoomMode.FOUR_PLAYER_REAL,
                onlineSeats = PlayerSeat.entries.toSet()
            )
            val payload = projected.toPayload()
            val forbidden = PlayerSeat.entries
                .filter { it != recipientSeat }
                .flatMap { state.hands[it].orEmpty() }
                .map { it.id }
                .toSet()
            val sentHand = payload["myHand"].orEmpty().split(',').filter { it.isNotEmpty() }
            assertEquals(13, sentHand.size)
            assertTrue("Seat $recipientSeat must NEVER see any other seat's cards", sentHand.none { it in forbidden })
        }

        // Sender seat spoofing must be blocked
        assertTrue(HostMoveValidator.validateSenderSeat(PlayerSeat.WEST, PlayerSeat.WEST))
        assertFalse(HostMoveValidator.validateSenderSeat(PlayerSeat.WEST, PlayerSeat.NORTH))
        assertFalse(HostMoveValidator.validateSenderSeat(null, PlayerSeat.EAST))
    }

    @Test
    fun `player reaction message round-trips cleanly and rejects invalid or duplicate payloads`() {
        val payload = PlayerReactionPayload(
            playerId = "میلاد",
            seat = PlayerSeat.EAST,
            reactionId = "crown",
            timestamp = 1712345678L,
            eventId = "rx_EAST_1"
        )
        val env = BtEnvelope(
            msgId = "rx-msg-1",
            seq = 12L,
            type = BtMessageType.PLAYER_REACTION,
            senderRole = "GUEST",
            payload = payload.toPayload()
        )
        val decodedEnv = BtEnvelope.decode(env.encode())
        assertNotNull(decodedEnv)
        assertEquals(BtMessageType.PLAYER_REACTION, decodedEnv!!.type)
        val decodedPayload = PlayerReactionPayload.fromPayload(decodedEnv.payload)
        assertNotNull(decodedPayload)
        assertEquals(payload, decodedPayload)

        // Invalid reaction id or blank eventId must be dropped
        assertNull(PlayerReactionPayload.fromPayload(payload.toPayload() + ("reactionId" to "invalid_sticker")))
        assertNull(PlayerReactionPayload.fromPayload(payload.toPayload() + ("eventId" to "")))
        assertNull(PlayerReactionPayload.fromPayload(payload.toPayload() + ("playerId" to "  ")))

        // Deduplicator rejects duplicate reaction msgId without breaking turn sequencing
        val dedup = MessageDeduplicator()
        assertTrue(dedup.shouldAccept(BtEnvelope("play-1", 10L, BtMessageType.CARD_PLAYED, "GUEST")))
        assertTrue(dedup.shouldAccept(BtEnvelope("rx-1", 5L, BtMessageType.PLAYER_REACTION, "GUEST")))
        assertFalse(dedup.shouldAccept(BtEnvelope("rx-1", 11L, BtMessageType.PLAYER_REACTION, "GUEST")))
        assertTrue(dedup.shouldAccept(BtEnvelope("play-2", 11L, BtMessageType.CARD_PLAYED, "GUEST")))
    }

    @Test
    fun `projected snapshot preserves trump cut eventId and hakem kot hand result`() {
        val engine = GameEngine(DeckManager(Random(909)))
        val profiles = PlayerManager.buildSeatProfiles("میزبان", 0, GameMode.BLUETOOTH_MULTIPLAYER)
        var state = engine.createNewMatch(
            gameMode = GameMode.BLUETOOTH_MULTIPLAYER,
            difficulty = Difficulty.MEDIUM,
            targetMatchPoints = 7,
            seatProfiles = profiles,
            initialHakem = PlayerSeat.SOUTH
        )
        state = engine.finishInitialDeal(state)
        state = engine.selectHokm(state, Suit.SPADES)
        val hakemKot = RuleEngine.calculateHandResult(1, 0, 7, Suit.SPADES, PlayerSeat.SOUTH)
        state = state.copy(lastHandResult = hakemKot)

        val cutEvent = TrumpCutEvent(
            eventId = "cut_1_3_EAST_SA",
            seat = PlayerSeat.EAST,
            card = Card(Suit.SPADES, Rank.ACE),
            previousWinnerSeat = PlayerSeat.SOUTH,
            previousWinnerCard = Card(Suit.HEARTS, Rank.KING),
            timestampMs = 1712345999L
        )
        val projected = ProjectedGameSnapshot.fromHostState(
            state = state,
            recipientSeat = PlayerSeat.EAST,
            pairing = BtMatchPairing.COMPETITIVE,
            lastTrumpCutEvent = cutEvent
        )
        val roundTrip = ProjectedGameSnapshot.fromPayload(projected.toPayload())
        assertNotNull(roundTrip)
        assertEquals(cutEvent, roundTrip?.lastTrumpCutEvent)
        val result = requireNotNull(roundTrip?.lastHandResult)
        assertTrue(result.isKot)
        assertTrue(result.isHakemKot)
        assertEquals(3, result.pointsAwarded)
        assertEquals(Team.TEAM_B, result.winnerTeam)
    }
}
