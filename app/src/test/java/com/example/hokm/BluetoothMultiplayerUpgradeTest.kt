package com.example.hokm

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import com.example.hokm.bluetooth.BtConnectionStatus
import com.example.hokm.bluetooth.BtEnvelope
import com.example.hokm.bluetooth.BtMatchPairing
import com.example.hokm.bluetooth.BtMessageType
import com.example.hokm.bluetooth.BtRoomMode
import com.example.hokm.bluetooth.BtRoomPlayer
import com.example.hokm.bluetooth.BtRoomState
import com.example.hokm.bluetooth.MessageDeduplicator
import com.example.hokm.bluetooth.ProjectedGameSnapshot
import com.example.hokm.bluetooth.ReconnectGraceTracker
import com.example.hokm.bluetooth.RoomInfoSnapshot
import com.example.hokm.engine.Card
import com.example.hokm.engine.Difficulty
import com.example.hokm.engine.GameMode
import com.example.hokm.engine.GamePhase
import com.example.hokm.engine.GameState
import com.example.hokm.engine.PlayerSeat
import com.example.hokm.engine.Rank
import com.example.hokm.engine.Suit
import com.example.hokm.ui.AnimationController
import com.example.hokm.ui.BtLobbyRole
import com.example.hokm.ui.HakemCeremonyEvent
import com.example.hokm.ui.HokmUiState
import com.example.hokm.ui.components.AvatarBadge
import com.example.hokm.ui.screens.BluetoothLobbyScreen
import com.example.hokm.ui.screens.GameTableScreen
import com.example.hokm.ui.screens.LeaveRoomConfirmDialog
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
class BluetoothMultiplayerUpgradeTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `room info snapshot round-trips and computes full canJoin and Persian status accurately`() {
        val openRoom = RoomInfoSnapshot(
            roomId = "room-101",
            roomName = "میز شاهانه میلاد",
            hostName = "میلاد",
            deviceAddress = "AA:BB:CC:DD:EE:01",
            deviceName = "Pixel 9",
            playerCount = 2,
            capacity = 4,
            targetMatchPoints = 5,
            roomMode = BtRoomMode.FOUR_PLAYER_REAL,
            isMatchStarted = false,
            isBonded = false
        )
        assertFalse(openRoom.isFull)
        assertTrue(openRoom.canJoin)
        assertEquals("در انتظار بازیکن", openRoom.statusPersian)

        val decoded = RoomInfoSnapshot.fromPayload(
            openRoom.toPayload(),
            deviceAddress = openRoom.deviceAddress,
            deviceName = openRoom.deviceName,
            isBonded = openRoom.isBonded
        )
        assertNotNull(decoded)
        assertEquals(openRoom, decoded)

        val fullRoom = openRoom.copy(playerCount = 4)
        assertTrue(fullRoom.isFull)
        assertFalse(fullRoom.canJoin)
        assertEquals("تکمیل", fullRoom.statusPersian)

        val startedRoom = openRoom.copy(isMatchStarted = true)
        assertFalse(startedRoom.canJoin)
        assertEquals("در حال بازی", startedRoom.statusPersian)

        // Invalid target hands fall back to default 7
        val invalidHandsPayload = openRoom.toPayload() + ("targetHands" to "11")
        val fallback = RoomInfoSnapshot.fromPayload(invalidHandsPayload, "AA:BB", "Test", true)
        assertEquals(BtRoomState.DEFAULT_HAND_COUNT, fallback?.targetMatchPoints)
    }

    @Test
    fun `valid hand counts are strictly 3, 5, 7 with default 7 and round-trip in BtRoomState`() {
        assertEquals(listOf(3, 5, 7), BtRoomState.VALID_HAND_COUNTS)
        assertEquals(7, BtRoomState.DEFAULT_HAND_COUNT)

        val room = BtRoomState(
            roomId = "rm-77",
            roomMode = BtRoomMode.TWO_PLAYER_AI,
            roomName = "اتاق دوستان",
            hostName = "میلاد",
            difficulty = Difficulty.PRO,
            targetMatchPoints = 3,
            isMatchStarted = true,
            players = listOf(
                BtRoomPlayer(
                    seat = PlayerSeat.SOUTH,
                    name = "میلاد",
                    avatarId = 0,
                    connected = true,
                    isHost = true,
                    playerId = "pid-host"
                ),
                BtRoomPlayer(
                    seat = PlayerSeat.EAST,
                    name = "سهراب",
                    avatarId = 2,
                    connected = false,
                    playerId = "pid-guest",
                    replacedByAi = true,
                    reconnectRemainingSec = 0
                )
            )
        )

        val decoded = BtRoomState.fromPayload(room.toPayload())
        assertNotNull(decoded)
        assertEquals("rm-77", decoded!!.roomId)
        assertEquals(3, decoded.targetMatchPoints)
        assertTrue(decoded.isMatchStarted)
        assertEquals("pid-host", decoded.players.first().playerId)
        assertTrue(decoded.players.last().replacedByAi)
        assertEquals("pid-guest", decoded.players.last().playerId)
    }

    @Test
    fun `new bluetooth control messages serialize and deduplicator allows probes and leave`() {
        val types = listOf(
            BtMessageType.ROOM_INFO_REQUEST,
            BtMessageType.ROOM_INFO_RESPONSE,
            BtMessageType.LEAVE_ROOM,
            BtMessageType.ROOM_CLOSED,
            BtMessageType.PLAYER_DISCONNECTED,
            BtMessageType.PLAYER_RECONNECTED,
            BtMessageType.AI_REPLACED
        )
        types.forEachIndexed { idx, type ->
            val env = BtEnvelope(seq = (idx + 1).toLong(), type = type, senderRole = "HOST")
            val decoded = BtEnvelope.decode(env.encode())
            assertNotNull(decoded)
            assertEquals(type, decoded!!.type)
        }

        val dedup = MessageDeduplicator()
        assertTrue(dedup.shouldAccept(BtEnvelope("p1", 10L, BtMessageType.CARD_PLAYED, "GUEST")))
        assertTrue(dedup.shouldAccept(BtEnvelope("probe-1", 1L, BtMessageType.ROOM_INFO_REQUEST, "GUEST")))
        assertTrue(dedup.shouldAccept(BtEnvelope("leave-1", 2L, BtMessageType.LEAVE_ROOM, "GUEST")))
    }

    @Test
    fun `reconnect grace tracker enforces 30s countdown, prevents flapping reset, and fires single-shot AI takeover`() {
        val tracker = ReconnectGraceTracker()
        assertEquals(30, ReconnectGraceTracker.GRACE_DURATION_SECONDS)

        assertTrue(tracker.recordDisconnect(PlayerSeat.EAST, "pid-123", "سهراب", nowElapsedMs = 1_000L))
        assertEquals(30, tracker.remainingSeconds(PlayerSeat.EAST, nowElapsedMs = 1_000L))
        assertEquals(20, tracker.remainingSeconds(PlayerSeat.EAST, nowElapsedMs = 11_000L))

        // Flapping disconnect MUST NOT reset startedAtElapsedMs
        assertFalse(tracker.recordDisconnect(PlayerSeat.EAST, "pid-123", "سهراب", nowElapsedMs = 15_000L))
        assertEquals(16, tracker.remainingSeconds(PlayerSeat.EAST, nowElapsedMs = 15_000L))

        // Wrong playerId cannot steal seat
        assertFalse(tracker.tryReconnect(PlayerSeat.EAST, "pid-imposter"))
        assertTrue(tracker.hasAnyDisconnected())

        // Expiry & single-shot AI takeover
        assertFalse(tracker.isExpired(PlayerSeat.EAST, nowElapsedMs = 30_999L))
        assertTrue(tracker.isExpired(PlayerSeat.EAST, nowElapsedMs = 31_000L))
        assertTrue(tracker.markAiTakeover(PlayerSeat.EAST))
        assertFalse("AI takeover must be strictly single-shot", tracker.markAiTakeover(PlayerSeat.EAST))
        assertTrue(tracker.isTakenOverByAi(PlayerSeat.EAST))

        // Late reconnect after AI takeover must be rejected
        assertFalse(tracker.tryReconnect(PlayerSeat.EAST, "pid-123"))
        assertEquals(0, tracker.remainingSeconds(PlayerSeat.EAST, nowElapsedMs = 40_000L))
    }

    @Test
    fun `reconnect grace tracker succeeds within 30s when unique playerId matches`() {
        val tracker = ReconnectGraceTracker()
        assertTrue(tracker.recordDisconnect(PlayerSeat.NORTH, "pid-partner", "تهمینه", nowElapsedMs = 0L))
        assertTrue(tracker.tryReconnect(PlayerSeat.NORTH, "pid-partner"))
        assertFalse(tracker.hasAnyDisconnected())
        assertFalse(tracker.isTakenOverByAi(PlayerSeat.NORTH))
    }

    @Test
    fun `projected snapshot preserves hakemEventId, serverTimestampMs, aiReplacedSeats, and reconnect notice`() {
        val state = GameState(
            gameMode = GameMode.BLUETOOTH_MULTIPLAYER,
            phase = GamePhase.PLAYING,
            hokmSuit = Suit.HEARTS,
            currentTurn = PlayerSeat.EAST,
            hands = PlayerSeat.entries.associateWith { listOf(Card(Suit.HEARTS, Rank.ACE)) }
        )
        val snap = ProjectedGameSnapshot.fromHostState(
            state = state,
            recipientSeat = PlayerSeat.EAST,
            pairing = BtMatchPairing.COMPETITIVE,
            roomMode = BtRoomMode.FOUR_PLAYER_REAL,
            onlineSeats = setOf(PlayerSeat.SOUTH, PlayerSeat.EAST),
            turnRemainingMs = 28_000L,
            serverTimestampMs = 1_750_000_000_000L,
            hakemEventId = "hakem_h2_SOUTH",
            aiReplacedSeats = setOf(PlayerSeat.WEST),
            disconnectedNotice = ReconnectGraceTracker.NOTICE_WAITING_PERSIAN,
            disconnectedCountdownSec = 19
        )
        val decoded = ProjectedGameSnapshot.fromPayload(snap.toPayload())
        assertNotNull(decoded)
        assertEquals(1_750_000_000_000L, decoded!!.serverTimestampMs)
        assertEquals("hakem_h2_SOUTH", decoded.hakemEventId)
        assertEquals(setOf(PlayerSeat.WEST), decoded.aiReplacedSeats)
        assertEquals(ReconnectGraceTracker.NOTICE_WAITING_PERSIAN, decoded.disconnectedNotice)
        assertEquals(19, decoded.disconnectedCountdownSec)
    }

    @Test
    fun `bluetooth create room shows strictly 3, 5, 7 hand count chips and disables when started`() {
        composeRule.setContent {
            HokmProTheme {
                BluetoothLobbyScreen(
                    role = BtLobbyRole.HOST,
                    roomMode = BtRoomMode.TWO_PLAYER_AI,
                    roomName = "میز رویال",
                    roomState = BtRoomState(
                        roomId = "rm-1",
                        roomMode = BtRoomMode.TWO_PLAYER_AI,
                        roomName = "میز رویال",
                        hostName = "میلاد",
                        difficulty = Difficulty.MEDIUM,
                        targetMatchPoints = 5,
                        players = listOf(
                            BtRoomPlayer(PlayerSeat.SOUTH, "میلاد", 0, connected = true, isHost = true)
                        )
                    ),
                    status = BtConnectionStatus.WAITING_START,
                    statusDetail = "در انتظار",
                    difficulty = Difficulty.MEDIUM,
                    isBluetoothSupported = true,
                    isBluetoothEnabled = true,
                    discoveredDevices = emptyList(),
                    targetHands = 5,
                    isMatchStarted = true,
                    remoteAvatarBitmaps = emptyMap(),
                    playerName = "میلاد",
                    playerAvatarId = 0,
                    playerCustomAvatarPath = null,
                    onSelectRoomMode = {},
                    onRoomNameChanged = {},
                    onSelectHost = {},
                    onSelectGuest = {},
                    onSelectDifficulty = {},
                    onConnectDevice = {},
                    onStartMatchAsHost = {},
                    onRetryConnect = {},
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("تعداد دست‌های بازی").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("bt_target_hands_3").performScrollTo().assertIsDisplayed().assertIsNotEnabled()
        composeRule.onNodeWithTag("bt_target_hands_5").performScrollTo().assertIsDisplayed().assertIsNotEnabled()
        composeRule.onNodeWithTag("bt_target_hands_7").performScrollTo().assertIsDisplayed().assertIsNotEnabled()
        composeRule.onNodeWithTag("bt_target_hands_9").assertDoesNotExist()
        composeRule.onNodeWithTag("bt_target_hands_11").assertDoesNotExist()
        composeRule.onNodeWithTag("bt_room_target_hands_display").performScrollTo().assertTextContains("۵ دست", substring = true)
    }

    @Test
    fun `leave room confirmation dialog shows exact Persian prompt and actions`() {
        composeRule.setContent {
            HokmProTheme {
                LeaveRoomConfirmDialog(onDismiss = {}, onConfirm = {})
            }
        }
        composeRule.onNodeWithText("خروج از اتاق؟").assertIsDisplayed()
        composeRule.onNodeWithText("آیا مطمئن هستید که می‌خواهید از اتاق بازی خارج شوید؟").assertIsDisplayed()
        composeRule.onNodeWithText("انصراف").assertIsDisplayed()
        composeRule.onNodeWithTag("bt_leave_cancel_button").assertIsDisplayed()
        composeRule.onNodeWithTag("bt_leave_confirm_button").assertIsDisplayed()
    }

    @Test
    fun `avatar badge shows golden halo and crown badge during hakem ceremony`() {
        composeRule.setContent {
            HokmProTheme {
                AvatarBadge(
                    avatarId = 0,
                    size = androidx.compose.ui.unit.Dp(48f),
                    isHakem = true,
                    isHakemHighlighted = true
                )
            }
        }
        composeRule.onNodeWithTag("hakem_ceremony_glow").assertIsDisplayed()
        composeRule.onNodeWithTag("hakem_crown_badge").assertIsDisplayed()
    }

    @Test
    fun `game table displays hakem ceremony banner and reconnect countdown notice`() {
        val state = GameState(
            gameMode = GameMode.BLUETOOTH_MULTIPLAYER,
            phase = GamePhase.CHOOSING_HOKM,
            hakemSeat = PlayerSeat.SOUTH,
            currentTurn = PlayerSeat.SOUTH,
            hands = PlayerSeat.entries.associateWith { listOf(Card(Suit.SPADES, Rank.ACE)) }
        )
        composeRule.setContent {
            HokmProTheme {
                GameTableScreen(
                    uiState = HokmUiState(
                        gameState = state,
                        isBluetoothMatch = true,
                        btMySeat = PlayerSeat.SOUTH,
                        activeHakemCeremony = HakemCeremonyEvent("ev-1", PlayerSeat.SOUTH, "میلاد", handNumber = 1),
                        btDisconnectedSeats = mapOf(PlayerSeat.EAST to 24),
                        btReconnectNotice = ReconnectGraceTracker.NOTICE_WAITING_PERSIAN
                    ),
                    soundEnabled = false,
                    singleTapPlay = true,
                    playerCustomAvatarPath = null,
                    animController = AnimationController(),
                    onCardTap = {},
                    onCardSwipeUp = {},
                    onSelectHokm = {},
                    onToggleMute = {},
                    onOpenPauseMenu = {},
                    onOpenLastTrick = {},
                    onStartNextHand = {},
                    onPlayAgain = {},
                    onBackToMenu = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("hakem_ceremony_banner").assertIsDisplayed()
        composeRule.onNodeWithText("حاکم انتخاب شد").assertIsDisplayed()
        composeRule.onNodeWithTag("bt_reconnect_notice_banner").assertIsDisplayed()
        composeRule.onNodeWithText("۲۴ ثانیه", substring = true).assertIsDisplayed()
    }

    @Test
    fun `guest lobby displays real discovered room metadata and disables full room`() {
        val openRoom = RoomInfoSnapshot(
            roomId = "rm-open",
            roomName = "اتاق تاج طلایی",
            hostName = "میلاد",
            deviceAddress = "11:22:33:44:55:66",
            deviceName = "Samsung S24",
            playerCount = 1,
            capacity = 2,
            targetMatchPoints = 7,
            roomMode = BtRoomMode.TWO_PLAYER_AI,
            isMatchStarted = false
        )
        val fullRoom = openRoom.copy(
            roomId = "rm-full",
            roomName = "اتاق تکمیل‌شده",
            deviceAddress = "66:55:44:33:22:11",
            playerCount = 2
        )
        composeRule.setContent {
            HokmProTheme {
                BluetoothLobbyScreen(
                    role = BtLobbyRole.GUEST,
                    roomMode = BtRoomMode.TWO_PLAYER_AI,
                    roomName = "",
                    roomState = null,
                    status = BtConnectionStatus.SEARCHING,
                    statusDetail = "در حال جستجوی اتاق‌ها...",
                    difficulty = Difficulty.MEDIUM,
                    isBluetoothSupported = true,
                    isBluetoothEnabled = true,
                    discoveredDevices = emptyList(),
                    discoveredRooms = listOf(openRoom, fullRoom),
                    isProbingRooms = false,
                    remoteAvatarBitmaps = emptyMap(),
                    playerName = "سهراب",
                    playerAvatarId = 1,
                    playerCustomAvatarPath = null,
                    onSelectRoomMode = {},
                    onRoomNameChanged = {},
                    onSelectHost = {},
                    onSelectGuest = {},
                    onSelectDifficulty = {},
                    onConnectDevice = {},
                    onStartMatchAsHost = {},
                    onRetryConnect = {},
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("اتاق تاج طلایی").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("اتاق تکمیل‌شده").performScrollTo().assertIsDisplayed()
        assertNull(fullRoom.takeIf { it.canJoin })
    }
}
