package com.example.hokm

import android.Manifest
import android.app.Application
import android.bluetooth.BluetoothDevice
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.hokm.bluetooth.BluetoothClassicManager
import com.example.hokm.bluetooth.BondOutcome
import com.example.hokm.bluetooth.BtConnectionStatus
import com.example.hokm.bluetooth.BtRoomMode
import com.example.hokm.bluetooth.BtRoomPlayer
import com.example.hokm.bluetooth.BtRoomState
import com.example.hokm.bluetooth.PairingStrategy
import com.example.hokm.bluetooth.ReconnectGraceTracker
import com.example.hokm.bluetooth.RoomInfoSnapshot
import com.example.hokm.engine.Card
import com.example.hokm.engine.Difficulty
import com.example.hokm.engine.GameMode
import com.example.hokm.engine.GamePhase
import com.example.hokm.engine.GameState
import com.example.hokm.engine.PlayerSeat
import com.example.hokm.engine.Rank
import com.example.hokm.engine.RuleEngine
import com.example.hokm.engine.Suit
import com.example.hokm.ui.AnimationController
import com.example.hokm.ui.BtLobbyRole
import com.example.hokm.ui.HokmUiState
import com.example.hokm.ui.components.InGamePauseDialog
import com.example.hokm.ui.screens.BluetoothLobbyScreen
import com.example.hokm.ui.screens.GameTableScreen
import com.example.hokm.ui.screens.LeaveRoomConfirmDialog
import com.example.ui.theme.HokmProTheme
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@OptIn(ExperimentalCoroutinesApi::class)
class BluetoothAndHakemFixesTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `pairing strategy chooses direct connect, createBond, or await existing bond accurately`() {
        assertEquals(
            PairingStrategy.CONNECT_DIRECT,
            BluetoothClassicManager.decidePairingStrategy(BluetoothDevice.BOND_BONDED)
        )
        assertEquals(
            PairingStrategy.AWAIT_EXISTING_BOND,
            BluetoothClassicManager.decidePairingStrategy(BluetoothDevice.BOND_BONDING)
        )
        assertEquals(
            PairingStrategy.REQUEST_BOND,
            BluetoothClassicManager.decidePairingStrategy(BluetoothDevice.BOND_NONE)
        )
    }

    @Test
    fun `bond state listener handles bonding, bonded, rejection, and unrelated device cleanly`() = runTest {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val manager = BluetoothClassicManager(app)
        try {
            val addr = "AA:BB:CC:DD:EE:11"

            // Case 1: Bonding -> Bonded resolves BONDED and ignores unrelated device
            val bondedDeferred = manager.beginBondAwaitForTest(addr)
            manager.handleBondStateChanged("FF:FF:FF:FF:FF:FF", BluetoothDevice.BOND_BONDING, BluetoothDevice.BOND_NONE)
            assertFalse(bondedDeferred.isCompleted)

            manager.handleBondStateChanged(addr, BluetoothDevice.BOND_NONE, BluetoothDevice.BOND_BONDING)
            assertEquals(BtConnectionStatus.WAITING_CONFIRMATION, manager.status.value)
            assertFalse(bondedDeferred.isCompleted)

            manager.handleBondStateChanged(addr, BluetoothDevice.BOND_BONDING, BluetoothDevice.BOND_BONDED)
            assertTrue(bondedDeferred.isCompleted)
            assertEquals(BondOutcome.BONDED, bondedDeferred.await())
            assertEquals(BtConnectionStatus.CONNECTING, manager.status.value)

            // Case 2: Bonding -> None (user rejected or cancelled pairing dialog) resolves cleanly
            val rejectDeferred = manager.beginBondAwaitForTest(addr)
            manager.handleBondStateChanged(addr, BluetoothDevice.BOND_NONE, BluetoothDevice.BOND_BONDING)
            manager.handleBondStateChanged(addr, BluetoothDevice.BOND_BONDING, BluetoothDevice.BOND_NONE)
            assertTrue(rejectDeferred.isCompleted)
            assertEquals(BondOutcome.REJECTED_OR_FAILED, rejectDeferred.await())
            assertEquals(BtConnectionStatus.DISCONNECTED, manager.status.value)
            assertTrue(manager.statusDetail.value.contains("رد یا لغو"))
        } finally {
            manager.release()
        }
    }

    @Test
    fun `room info snapshot round-trips hasReconnectableSeat and marks room reconnectable`() {
        val room = RoomInfoSnapshot(
            roomId = "room-rec-1",
            roomName = "اتاق تخت جمشید",
            hostName = "کوروش",
            deviceAddress = "12:34:56:78:9A:BC",
            deviceName = "Pixel",
            playerCount = 1,
            capacity = 2,
            targetMatchPoints = 5,
            roomMode = BtRoomMode.TWO_PLAYER_AI,
            isMatchStarted = true,
            hasReconnectableSeat = true
        )
        assertFalse(room.canJoin)
        assertTrue(room.canReconnect)
        assertTrue(room.statusPersian.contains("قابل بازگشت"))

        val decoded = RoomInfoSnapshot.fromPayload(
            map = room.toPayload(),
            deviceAddress = room.deviceAddress,
            deviceName = room.deviceName,
            isBonded = true
        )
        assertEquals(true, decoded?.hasReconnectableSeat)
        assertEquals(true, decoded?.canReconnect)
    }

    @Test
    fun `reconnect grace tracker preserves seat during 30s and blocks late reconnect after takeover`() {
        val tracker = ReconnectGraceTracker(graceDurationMs = 30_000L)
        assertTrue(tracker.recordDisconnect(PlayerSeat.EAST, "p-east", "مهدی", nowElapsedMs = 1_000L))
        // Flapping disconnect never resets the countdown
        assertFalse(tracker.recordDisconnect(PlayerSeat.EAST, "p-east", "مهدی", nowElapsedMs = 12_000L))
        assertEquals(19, tracker.remainingSeconds(PlayerSeat.EAST, nowElapsedMs = 12_000L))

        // Reconnect inside 30s succeeds only with matching playerId
        assertFalse(tracker.tryReconnect(PlayerSeat.EAST, "wrong-player"))
        assertTrue(tracker.tryReconnect(PlayerSeat.EAST, "p-east"))
        assertFalse(tracker.hasAnyDisconnected())

        // After expiry and AI takeover, late reconnect is rejected cleanly
        assertTrue(tracker.recordDisconnect(PlayerSeat.WEST, "p-west", "آدرینا", nowElapsedMs = 20_000L))
        assertTrue(tracker.isExpired(PlayerSeat.WEST, nowElapsedMs = 50_000L))
        assertTrue(tracker.markAiTakeover(PlayerSeat.WEST))
        assertFalse(tracker.markAiTakeover(PlayerSeat.WEST))
        assertFalse(tracker.tryReconnect(PlayerSeat.WEST, "p-west"))
    }

    @Test
    fun `guest lobby enables reconnectable started room and displays بازگشت label`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        Shadows.shadowOf(app).grantPermissions(
            Manifest.permission.BLUETOOTH_CONNECT,
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.BLUETOOTH_ADVERTISE
        )
        val reconnectRoom = RoomInfoSnapshot(
            roomId = "rm-reconnect",
            roomName = "اتاق فعال",
            hostName = "کوروش",
            deviceAddress = "11:22:33:44:55:66",
            deviceName = "Samsung",
            playerCount = 1,
            capacity = 2,
            targetMatchPoints = 5,
            roomMode = BtRoomMode.TWO_PLAYER_AI,
            isMatchStarted = true,
            hasReconnectableSeat = true
        )
        var clickedRoom: RoomInfoSnapshot? = null
        composeRule.setContent {
            HokmProTheme {
                BluetoothLobbyScreen(
                    role = BtLobbyRole.GUEST,
                    roomMode = BtRoomMode.TWO_PLAYER_AI,
                    roomName = "",
                    roomState = null,
                    status = BtConnectionStatus.SEARCHING,
                    statusDetail = "در حال جستجو...",
                    difficulty = Difficulty.MEDIUM,
                    isBluetoothSupported = true,
                    isBluetoothEnabled = true,
                    discoveredDevices = emptyList(),
                    discoveredRooms = listOf(reconnectRoom),
                    isProbingRooms = false,
                    remoteAvatarBitmaps = emptyMap(),
                    playerName = "مهدی",
                    playerAvatarId = 1,
                    playerCustomAvatarPath = null,
                    onSelectRoomMode = {},
                    onRoomNameChanged = {},
                    onSelectHost = {},
                    onSelectGuest = {},
                    onSelectDifficulty = {},
                    onConnectDevice = {},
                    onConnectRoom = { clickedRoom = it },
                    onStartMatchAsHost = {},
                    onRetryConnect = {},
                    onCheckBluetoothEnabled = { true },
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bt_room_rm-reconnect").performScrollTo().assertIsEnabled()
        composeRule.onNodeWithText("بازگشت").assertIsDisplayed()
        composeRule.onNodeWithTag("bt_room_rm-reconnect").performClick()
        assertEquals("rm-reconnect", clickedRoom?.roomId)
    }

    @Test
    fun `lobby waiting screens omit leave room button for both host and guest`() {
        val roomState = BtRoomState(
            roomMode = BtRoomMode.TWO_PLAYER_AI,
            roomName = "اتاق آزمایشی",
            hostName = "کوروش",
            difficulty = Difficulty.MEDIUM,
            roomId = "rm-1",
            targetMatchPoints = 5,
            players = listOf(
                BtRoomPlayer(PlayerSeat.SOUTH, "کوروش", 0, connected = true, isHost = true),
                BtRoomPlayer(PlayerSeat.EAST, "مهدی", 1, connected = true, isHost = false)
            )
        )
        composeRule.setContent {
            HokmProTheme {
                BluetoothLobbyScreen(
                    role = BtLobbyRole.HOST,
                    roomMode = BtRoomMode.TWO_PLAYER_AI,
                    roomName = "اتاق آزمایشی",
                    roomState = roomState,
                    status = BtConnectionStatus.WAITING_START,
                    statusDetail = "منتظر شروع",
                    difficulty = Difficulty.MEDIUM,
                    isBluetoothSupported = true,
                    isBluetoothEnabled = true,
                    discoveredDevices = emptyList(),
                    remoteAvatarBitmaps = emptyMap(),
                    playerName = "کوروش",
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
        composeRule.onNodeWithTag("bt_host_leave_room_button").assertDoesNotExist()
        composeRule.onNodeWithTag("bt_guest_leave_room_button").assertDoesNotExist()
        composeRule.onNodeWithText("خروج از اتاق").assertDoesNotExist()
    }

    @Test
    fun `pause dialog displays leave room button strictly in bluetooth matches`() {
        var leaveClicked = false
        composeRule.setContent {
            HokmProTheme {
                InGamePauseDialog(
                    onResume = {},
                    onNewGame = {},
                    onSettings = {},
                    onMainMenu = {},
                    isBluetoothMatch = true,
                    onLeaveRoom = { leaveClicked = true }
                )
            }
        }
        composeRule.onNodeWithTag("pause_leave_room_button").assertIsDisplayed().performClick()
        assertTrue(leaveClicked)
        composeRule.onNodeWithTag("pause_new_game_button").assertDoesNotExist()
    }

    @Test
    fun `pause dialog hides leave room button in single player mode`() {
        composeRule.setContent {
            HokmProTheme {
                InGamePauseDialog(
                    onResume = {},
                    onNewGame = {},
                    onSettings = {},
                    onMainMenu = {},
                    isBluetoothMatch = false
                )
            }
        }
        composeRule.onNodeWithTag("pause_leave_room_button").assertDoesNotExist()
        composeRule.onNodeWithTag("pause_new_game_button").assertIsDisplayed()
    }

    @Test
    fun `leave room confirm dialog renders exact required Persian strings and callbacks`() {
        var dismissed = false
        var confirmed = false
        composeRule.setContent {
            HokmProTheme {
                LeaveRoomConfirmDialog(
                    onDismiss = { dismissed = true },
                    onConfirm = { confirmed = true }
                )
            }
        }
        composeRule.onNodeWithText("خروج از اتاق؟").assertIsDisplayed()
        composeRule.onNodeWithText("آیا مطمئن هستید که می‌خواهید از اتاق بازی خارج شوید؟").assertIsDisplayed()
        composeRule.onNodeWithTag("bt_leave_cancel_button").performClick()
        composeRule.onNodeWithTag("bt_leave_confirm_button").performClick()
        assertTrue(dismissed)
        assertTrue(confirmed)
    }

    @Test
    fun `game table keeps next Hakem seat EAST physically on the RIGHT and WEST on the LEFT under RTL theme`() {
        val state = GameState(
            gameMode = GameMode.SINGLE_PLAYER,
            phase = GamePhase.PLAYING,
            hakemSeat = PlayerSeat.SOUTH,
            currentTurn = PlayerSeat.SOUTH,
            hokmSuit = Suit.SPADES,
            hands = PlayerSeat.entries.associateWith { listOf(Card(Suit.SPADES, Rank.ACE)) }
        )
        composeRule.setContent {
            HokmProTheme {
                GameTableScreen(
                    uiState = HokmUiState(gameState = state),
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
                    onBackToMenu = {},
                    onRetryReconnect = {}
                )
            }
        }
        composeRule.waitForIdle()
        val eastBounds = composeRule.onNodeWithTag("seat_area_east").getBoundsInRoot()
        val westBounds = composeRule.onNodeWithTag("seat_area_west").getBoundsInRoot()
        // Under RTL theme, EAST (viewer's right / next Hakem) must still sit physically RIGHT of WEST.
        assertTrue(
            "Expected EAST (${eastBounds.left}) to be physically to the RIGHT of WEST (${westBounds.left})",
            eastBounds.left > westBounds.left
        )
    }

    @Test
    fun `hakem rotation passes consistently to player on right across all four seats`() {
        val s1 = RuleEngine.calculateHandResult(1, 2, 7, Suit.HEARTS, PlayerSeat.SOUTH)
        assertEquals(PlayerSeat.EAST, s1.nextHakem)
        val s2 = RuleEngine.calculateHandResult(2, 7, 2, Suit.HEARTS, PlayerSeat.EAST)
        assertEquals(PlayerSeat.NORTH, s2.nextHakem)
        val s3 = RuleEngine.calculateHandResult(3, 2, 7, Suit.HEARTS, PlayerSeat.NORTH)
        assertEquals(PlayerSeat.WEST, s3.nextHakem)
        val s4 = RuleEngine.calculateHandResult(4, 7, 2, Suit.HEARTS, PlayerSeat.WEST)
        assertEquals(PlayerSeat.SOUTH, s4.nextHakem)
    }
}
