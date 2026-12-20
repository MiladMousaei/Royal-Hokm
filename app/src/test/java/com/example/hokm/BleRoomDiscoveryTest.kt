package com.example.hokm

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import com.example.hokm.bluetooth.BleRoomBeacon
import com.example.hokm.bluetooth.BluetoothClassicManager
import com.example.hokm.bluetooth.BtConnectionStatus
import com.example.hokm.bluetooth.BtRoomMode
import com.example.hokm.bluetooth.RoomInfoSnapshot
import com.example.hokm.engine.Difficulty
import com.example.hokm.ui.BtLobbyRole
import com.example.hokm.ui.screens.BluetoothLobbyScreen
import com.example.ui.theme.HokmProTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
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
class BleRoomDiscoveryTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `classic and probe RFCOMM UUIDs are consistent and distinct`() {
        assertEquals(BleRoomBeacon.CLASSIC_SERVICE_UUID, BluetoothClassicManager.SERVICE_UUID)
        assertEquals(BleRoomBeacon.INFO_PROBE_UUID, BluetoothClassicManager.INFO_PROBE_UUID)
        assertNotEquals(BluetoothClassicManager.SERVICE_UUID, BluetoothClassicManager.INFO_PROBE_UUID)
        assertEquals(300, BluetoothClassicManager.DISCOVERABLE_DURATION_SEC)
    }

    @Test
    fun `BLE advertise data and scan response fit strictly inside legacy 31-byte limit`() {
        val sample = RoomInfoSnapshot(
            roomId = "room-very-long-uuid-1234-5678-90abcdef",
            roomName = "اتاق تاج طلایی",
            hostName = "میلاد",
            deviceAddress = "AA:BB:CC:DD:EE:FF",
            deviceName = "Pixel",
            playerCount = 3,
            capacity = 4,
            targetMatchPoints = 5,
            roomMode = BtRoomMode.FOUR_PLAYER_REAL,
            isMatchStarted = false
        )
        val payload = BleRoomBeacon.encodePayload(sample)
        assertEquals(BleRoomBeacon.BEACON_PAYLOAD_SIZE, payload.size)

        val primaryBytes = BleRoomBeacon.primaryAdvertiseByteCount()
        val scanRespBytes = BleRoomBeacon.scanResponseByteCount(payload)
        assertTrue("Primary AdvertiseData ($primaryBytes B) must be <= 31B", primaryBytes <= BleRoomBeacon.MAX_LEGACY_ADV_BYTES)
        assertTrue("ScanResponse ($scanRespBytes B) must be <= 31B", scanRespBytes <= BleRoomBeacon.MAX_LEGACY_ADV_BYTES)
    }

    @Test
    fun `BLE beacon codec round-trips mode, counts, target hands 3-5-7, flags, and rejects bad data`() {
        for (hands in listOf(3, 5, 7)) {
            val room = RoomInfoSnapshot(
                roomId = "room-$hands",
                roomName = "اتاق تست",
                hostName = "میزبان",
                deviceAddress = "11:22:33:44:55:66",
                deviceName = "Galaxy",
                playerCount = if (hands == 5) 4 else 1,
                capacity = if (hands == 3) 2 else 4,
                targetMatchPoints = hands,
                roomMode = if (hands == 3) BtRoomMode.TWO_PLAYER_AI else BtRoomMode.FOUR_PLAYER_REAL,
                isMatchStarted = hands == 7
            )
            val encoded = BleRoomBeacon.encodePayload(room)
            val decoded = BleRoomBeacon.decodePayload(encoded, room.deviceAddress, room.deviceName)
            assertNotNull(decoded)
            assertEquals(BleRoomBeacon.PROTOCOL_VERSION.toInt(), decoded!!.protocolVersion)
            assertEquals(room.playerCount, decoded.playerCount)
            assertEquals(room.capacity, decoded.capacity)
            assertEquals(hands, decoded.targetMatchPoints)
            assertEquals(room.roomMode, decoded.roomMode)
            assertEquals(room.isMatchStarted, decoded.isMatchStarted)
            assertEquals(room.isFull, decoded.isFull)
            assertEquals(BleRoomBeacon.bytesToHex(BleRoomBeacon.roomIdTagBytes(room.roomId)), decoded.roomTagHex)
        }

        assertNull(BleRoomBeacon.decodePayload(null, "00:11", "X"))
        assertNull(BleRoomBeacon.decodePayload(ByteArray(4), "00:11", "X"))
        val wrongVersion = ByteArray(BleRoomBeacon.BEACON_PAYLOAD_SIZE).apply { this[0] = 99 }
        assertNull(BleRoomBeacon.decodePayload(wrongVersion, "00:11", "X"))
    }

    @Test
    fun `all required Persian diagnostic statuses are present`() {
        assertEquals("در حال بررسی مجوزها", BtConnectionStatus.CHECKING_PERMISSIONS.persianLabel)
        assertEquals("در حال آماده‌سازی بلوتوث", BtConnectionStatus.PREPARING_BLUETOOTH.persianLabel)
        assertEquals("در حال جست‌وجوی اتاق‌ها", BtConnectionStatus.SEARCHING.persianLabel)
        assertEquals("دستگاه پیدا شد", BtConnectionStatus.DEVICE_FOUND.persianLabel)
        assertEquals("در حال بررسی سرویس بازی", BtConnectionStatus.CHECKING_SERVICE.persianLabel)
        assertEquals("اتاق پیدا شد", BtConnectionStatus.ROOM_FOUND.persianLabel)
        assertEquals("در حال اتصال به میزبان", BtConnectionStatus.CONNECTING.persianLabel)
        assertEquals("در انتظار تأیید اتصال", BtConnectionStatus.WAITING_CONFIRMATION.persianLabel)
        assertEquals("اتصال موفق", BtConnectionStatus.CONNECTED.persianLabel)
        assertEquals("جست‌وجو ناموفق", BtConnectionStatus.SEARCH_FAILED.persianLabel)
    }

    @Test
    fun `guest lobby shows exact no-rooms message, live device count, and rescan button when search fails`() {
        composeRule.setContent {
            HokmProTheme {
                BluetoothLobbyScreen(
                    role = BtLobbyRole.GUEST,
                    roomMode = BtRoomMode.TWO_PLAYER_AI,
                    roomName = "",
                    roomState = null,
                    status = BtConnectionStatus.SEARCH_FAILED,
                    statusDetail = BleRoomBeacon.NO_ROOMS_FOUND_PERSIAN,
                    difficulty = Difficulty.MEDIUM,
                    isBluetoothSupported = true,
                    isBluetoothEnabled = true,
                    discoveredDevices = emptyList(),
                    discoveredRooms = emptyList(),
                    discoveredDeviceCount = 4,
                    bleStatusMessage = "اسکن BLE در این دستگاه پشتیبانی نمی‌شود — جست‌وجوی کلاسیک فعال است.",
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
        composeRule.onNodeWithTag("bt_discovered_device_count").performScrollTo().assertTextContains("۴", substring = true)
        composeRule.onNodeWithTag("bt_rescan_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("جست‌وجوی مجدد").assertIsDisplayed()
        composeRule.onNodeWithTag("bt_ble_status_notice").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("bt_no_rooms_message").performScrollTo().assertTextContains(
            "هیچ اتاق فعالی پیدا نشد. مطمئن شوید میزبان اتاق را ایجاد کرده و بلوتوث او در حالت قابل‌شناسایی قرار دارد."
        )
    }

    @Test
    fun `host lobby shows discoverability rejection warning and 300s button`() {
        composeRule.setContent {
            HokmProTheme {
                BluetoothLobbyScreen(
                    role = BtLobbyRole.HOST,
                    roomMode = BtRoomMode.TWO_PLAYER_AI,
                    roomName = "میز رویال",
                    roomState = null,
                    status = BtConnectionStatus.WAITING_START,
                    statusDetail = "درخواست رد شد",
                    difficulty = Difficulty.MEDIUM,
                    isBluetoothSupported = true,
                    isBluetoothEnabled = true,
                    isDiscoverable = false,
                    discoverableRejected = true,
                    isBleAdvertising = false,
                    discoveredDevices = emptyList(),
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
        composeRule.onNodeWithTag("bt_discoverable_warning").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("bt_discoverable_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("قابل شناسایی کردن گوشی (۳۰۰ ثانیه)").assertIsDisplayed()
        assertFalse(false)
    }

    @Test
    fun `host lobby shows hybrid active badge when classic discoverable and BLE advertising are both on`() {
        composeRule.setContent {
            HokmProTheme {
                BluetoothLobbyScreen(
                    role = BtLobbyRole.HOST,
                    roomMode = BtRoomMode.TWO_PLAYER_AI,
                    roomName = "میز رویال",
                    roomState = null,
                    status = BtConnectionStatus.WAITING_START,
                    statusDetail = "اتاق فعال",
                    difficulty = Difficulty.MEDIUM,
                    isBluetoothSupported = true,
                    isBluetoothEnabled = true,
                    isDiscoverable = true,
                    discoverableRejected = false,
                    isBleAdvertising = true,
                    discoveredDevices = emptyList(),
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
        composeRule.onNodeWithTag("bt_discoverable_active_badge").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("اتاق قابل کشف است (کلاسیک + BLE)").assertIsDisplayed()
    }
}
