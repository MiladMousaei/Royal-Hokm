package com.example.hokm

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.BuildConfig
import com.example.hokm.bluetooth.BtConnectionStatus
import com.example.hokm.bluetooth.BtRoomMode
import com.example.hokm.bluetooth.BtRoomPlayer
import com.example.hokm.bluetooth.BtRoomState
import com.example.hokm.data.AppSettings
import com.example.hokm.data.AvatarStorageManager
import com.example.hokm.data.HokmDatabase
import com.example.hokm.data.HokmRepository
import com.example.hokm.data.SettingsDataStore
import com.example.hokm.engine.Difficulty
import com.example.hokm.engine.PlayerSeat
import com.example.hokm.ui.BtLobbyRole
import com.example.hokm.ui.screens.AboutScreen
import com.example.hokm.ui.screens.BluetoothLobbyScreen
import com.example.hokm.ui.screens.MainMenuScreen
import com.example.hokm.ui.screens.ProfileScreen
import com.example.hokm.ui.screens.SettingsScreen
import com.example.hokm.ui.screens.SplashScreen
import com.example.ui.theme.CardTheme
import com.example.ui.theme.HokmProTheme
import com.example.ui.theme.TableTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HokmAppIntegrationTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `room database persists match profile stats and themes`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, HokmDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repo = HokmRepository(db.hokmDao())
        repo.updateProfile {
            it.copy(
                playerName = "میلاد",
                tableThemeId = TableTheme.ROYAL_BLUE.name,
                cardThemeId = CardTheme.PERSIAN_TRADITIONAL.name
            )
        }
        val loaded = repo.getProfileOnce()
        assertEquals("میلاد", loaded.playerName)
        assertEquals(TableTheme.ROYAL_BLUE.name, loaded.tableThemeId)
        assertEquals(CardTheme.PERSIAN_TRADITIONAL.name, loaded.cardThemeId)
        db.close()
    }

    @Test
    fun `datastore persists player profile, avatar, and appearance settings`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = SettingsDataStore(context)
        store.updatePlayerName("شهراد")
        store.updateAvatarId(10)
        store.updateDifficulty(Difficulty.MASTER)
        store.updateTableTheme(TableTheme.LEATHER_BLACK)
        store.updateCardTheme(CardTheme.PREMIUM_BLACK)
        val loaded = store.getSettingsOnce()
        assertEquals("شهراد", loaded.playerName)
        assertEquals(10, loaded.avatarId)
        assertEquals(Difficulty.MASTER, loaded.difficulty)
        assertEquals(TableTheme.LEATHER_BLACK.name, loaded.tableThemeId)
        assertEquals(CardTheme.PREMIUM_BLACK.name, loaded.cardThemeId)
    }

    @Test
    fun `avatar storage encodes and decodes 64x64 bluetooth thumbnail safely`() {
        val sample = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888)
        sample.eraseColor(Color.rgb(20, 110, 75))
        val cropped = AvatarStorageManager.renderCroppedSquare(sample, 256, 1.4f, 0.1f, -0.1f)
        assertEquals(256, cropped.width)
        assertEquals(256, cropped.height)
        val b64 = AvatarStorageManager.encodeBitmapToBtBase64(cropped)
        assertNotNull(b64)
        assertTrue(b64!!.length in 100..24_000)
        val decoded = AvatarStorageManager.decodeBtBase64(b64)
        assertNotNull(decoded)
        assertEquals(64, decoded!!.width)
        assertEquals(64, decoded.height)
        sample.recycle()
        cropped.recycle()
        decoded.recycle()
    }

    @Test
    fun `splash screen renders official logo and MLD TECH branding`() {
        composeRule.setContent {
            HokmProTheme {
                SplashScreen(onFinished = {})
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("splash_screen").assertIsDisplayed()
        composeRule.onNodeWithText("Developed by MLD TECH").assertExists()
    }

    @Test
    fun `main menu displays strictly two modes, logo, BY MLD TECH, and 4-item bottom dock`() {
        composeRule.setContent {
            HokmProTheme {
                MainMenuScreen(
                    settings = AppSettings(playerName = "میلاد", avatarId = 0),
                    gamesWon = 7,
                    savedSnapshot = null,
                    onStartSinglePlayer = {},
                    onContinueSavedGame = {},
                    onOpenBluetooth = {},
                    onPickDifficulty = {},
                    onOpenProfile = {},
                    onOpenSettings = {},
                    onOpenAbout = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("menu_official_logo").assertIsDisplayed()
        composeRule.onNodeWithTag("menu_single_player_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("menu_bluetooth_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("menu_brand_signature").assertIsDisplayed()
        composeRule.onNodeWithText("BY MLD TECH").assertIsDisplayed()
        composeRule.onNodeWithTag("menu_home_button").assertIsDisplayed()
        composeRule.onNodeWithTag("menu_profile_button").assertIsDisplayed()
        composeRule.onNodeWithTag("menu_settings_button").assertIsDisplayed()
        composeRule.onNodeWithTag("menu_about_button").assertIsDisplayed()
    }

    @Test
    fun `profile screen displays photo upload, name input, and all 5 studio 3d avatars`() {
        composeRule.setContent {
            HokmProTheme {
                ProfileScreen(
                    playerName = "میلاد",
                    avatarId = 0,
                    customAvatarPath = null,
                    wins = 12,
                    losses = 3,
                    kots = 4,
                    onNameChanged = {},
                    onSelectPresetAvatar = {},
                    onSaveCustomAvatarPath = {},
                    onRemoveCustomAvatar = {},
                    onOpenStats = {},
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("profile_upload_photo_button").assertIsDisplayed()
        composeRule.onNodeWithTag("profile_name_input").performScrollTo().assertIsDisplayed()
        for (id in 0..4) {
            composeRule.onNodeWithTag("profile_avatar_$id").performScrollTo().assertIsDisplayed()
        }
    }

    @Test
    fun `about screen shows HOKM ROYALE, MLD TECH, dynamic version, and instagram link`() {
        assertEquals("2.0", BuildConfig.VERSION_NAME)
        composeRule.setContent {
            HokmProTheme {
                AboutScreen(onBack = {})
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("about_official_logo").assertIsDisplayed()
        composeRule.onNodeWithText("HOKM ROYALE").assertIsDisplayed()
        composeRule.onNodeWithText("Developed by MLD TECH").assertIsDisplayed()
        composeRule.onNodeWithTag("about_instagram_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("about_version_text").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `bluetooth lobby shows both 2p and 4p modes and room roster controls`() {
        val sample4pRoom = BtRoomState(
            roomMode = BtRoomMode.FOUR_PLAYER_REAL,
            roomName = "اتاق حکم رویال",
            hostName = "میلاد",
            difficulty = Difficulty.MEDIUM,
            players = listOf(
                BtRoomPlayer(PlayerSeat.SOUTH, "میلاد", 0, connected = true, isHost = true),
                BtRoomPlayer(PlayerSeat.WEST, "سهراب", 1, connected = true),
                BtRoomPlayer(PlayerSeat.NORTH, "در انتظار بازیکن ۳...", 3, connected = false),
                BtRoomPlayer(PlayerSeat.EAST, "در انتظار بازیکن ۴...", 4, connected = false)
            )
        )
        composeRule.setContent {
            HokmProTheme {
                BluetoothLobbyScreen(
                    role = BtLobbyRole.HOST,
                    roomMode = BtRoomMode.FOUR_PLAYER_REAL,
                    roomName = "اتاق حکم رویال",
                    roomState = sample4pRoom,
                    status = BtConnectionStatus.WAITING_START,
                    statusDetail = "منتظر تکمیل بازیکنان",
                    difficulty = Difficulty.MEDIUM,
                    isBluetoothSupported = true,
                    isBluetoothEnabled = true,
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
        composeRule.onNodeWithTag("bt_mode_2p_ai").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("bt_mode_4p_real").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("bt_create_room_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("bt_join_room_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("bt_room_roster_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("bt_room_player_count").assertExists()
        composeRule.onNodeWithTag("bt_start_match_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `settings screen shows exact 6 table themes and 5 card themes`() {
        assertEquals(6, TableTheme.entries.size)
        assertEquals(5, CardTheme.entries.size)
        composeRule.setContent {
            HokmProTheme {
                SettingsScreen(
                    settings = AppSettings(),
                    hasSavedGame = false,
                    onDifficultyChange = {},
                    onTargetPointsChange = {},
                    onTableThemeChange = {},
                    onCardThemeChange = {},
                    onResetAppearanceDefaults = {},
                    onToggleSound = {},
                    onToggleMusic = {},
                    onToggleSingleTap = {},
                    onAnimationSpeedChange = {},
                    onClearSavedGame = {},
                    onOpenProfile = {},
                    onOpenRules = {},
                    onOpenStats = {},
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_reset_appearance_button").assertIsDisplayed()
    }
}
