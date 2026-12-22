package com.example.hokm

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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
import com.example.hokm.engine.ReactionType
import com.example.hokm.engine.RuleEngine
import com.example.hokm.engine.Suit
import com.example.hokm.ui.BtLobbyRole
import com.example.hokm.ui.components.HandCompleteOverlay
import com.example.hokm.ui.components.ReactionPickerPanel
import com.example.hokm.ui.screens.AboutScreen
import com.example.hokm.ui.screens.BluetoothLobbyScreen
import com.example.hokm.ui.screens.MainMenuScreen
import com.example.hokm.ui.screens.ProfileScreen
import androidx.compose.ui.test.performTextClearance
import com.example.hokm.data.PlayerProfileEntity
import com.example.hokm.ui.screens.SettingsScreen
import com.example.hokm.ui.screens.SplashScreen
import com.example.hokm.ui.screens.StatsScreen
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
    fun `profile screen displays photo upload, name input, and all 6 studio 3d avatars`() {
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
        for (id in 0..5) {
            composeRule.onNodeWithTag("profile_avatar_$id").performScrollTo().assertIsDisplayed()
        }
    }

    @Test
    fun `profile screen allows clearing name completely without resetting to default`() {
        var lastSavedName: String? = null
        composeRule.setContent {
            HokmProTheme {
                ProfileScreen(
                    playerName = "میلاد",
                    avatarId = 0,
                    customAvatarPath = null,
                    wins = 0,
                    losses = 0,
                    kots = 0,
                    onNameChanged = { lastSavedName = it },
                    onSelectPresetAvatar = {},
                    onSaveCustomAvatarPath = {},
                    onRemoveCustomAvatar = {},
                    onOpenStats = {},
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("profile_name_input").performScrollTo().performTextClearance()
        composeRule.waitForIdle()
        assertEquals("", lastSavedName)
    }

    @Test
    fun `datastore saves empty player name without resetting to default`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = SettingsDataStore(context)
        store.updatePlayerName("میلاد")
        assertEquals("میلاد", store.getSettingsOnce().playerName)
        store.updatePlayerName("")
        assertEquals("", store.getSettingsOnce().playerName)
        store.updatePlayerName("   ")
        assertEquals("", store.getSettingsOnce().playerName)
    }

    @Test
    fun `about screen shows درباره ما, HOKM ROYALE, intro, MLD TECH, instagram link, and back action`() {
        assertEquals("2.0", BuildConfig.VERSION_NAME)
        var backClicked = false
        composeRule.setContent {
            HokmProTheme {
                AboutScreen(onBack = { backClicked = true })
            }
        }
        composeRule.mainClock.advanceTimeBy(900L)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("درباره ما").assertIsDisplayed()
        composeRule.onNodeWithTag("about_official_logo").assertIsDisplayed()
        composeRule.onNodeWithText("HOKM ROYALE").assertIsDisplayed()
        composeRule.onNodeWithText(
            "HOKM ROYALE تجربه‌ای متفاوت از بازی محبوب حکم است؛ ترکیبی از طراحی مدرن، فضای سلطنتی ایرانی و رقابت هیجان‌انگیز با دوستان و هوش مصنوعی."
        ).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Developed by MLD TECH").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("about_instagram_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("@ mld.tech1").assertIsDisplayed()
        composeRule.onNodeWithTag("about_version_text").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("subscreen_back_button").performClick()
        assertTrue(backClicked)
    }

    @Test
    fun `audio manager lowers music volume smoothly to 60-70 percent during gameplay without changing menu volume`() {
        val audio = com.example.hokm.audio.AudioManager(context = null)
        try {
            val ratio = com.example.hokm.audio.AudioManager.IN_GAME_MUSIC_VOLUME /
                com.example.hokm.audio.AudioManager.NORMAL_MUSIC_VOLUME
            assertTrue("In-game volume ratio should be between 0.60 and 0.70, got $ratio", ratio in 0.60f..0.70f)

            org.junit.Assert.assertFalse(audio.isInGameMusicMode())
            assertEquals(com.example.hokm.audio.AudioManager.NORMAL_MUSIC_VOLUME, audio.currentMusicVolume, 0.001f)

            audio.setInGameMode(true)
            assertTrue(audio.isInGameMusicMode())
            assertEquals(com.example.hokm.audio.AudioManager.IN_GAME_MUSIC_VOLUME, audio.currentMusicVolume, 0.001f)

            audio.setInGameMode(false)
            org.junit.Assert.assertFalse(audio.isInGameMusicMode())
            assertEquals(com.example.hokm.audio.AudioManager.NORMAL_MUSIC_VOLUME, audio.currentMusicVolume, 0.001f)
        } finally {
            audio.release()
        }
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
    fun `bluetooth lobby displays clear Persian permission error and retry button when denied`() {
        composeRule.setContent {
            HokmProTheme {
                BluetoothLobbyScreen(
                    role = BtLobbyRole.NONE,
                    roomMode = BtRoomMode.TWO_PLAYER_AI,
                    roomName = "اتاق تست",
                    roomState = null,
                    status = BtConnectionStatus.IDLE,
                    statusDetail = "منتظر دسترسی",
                    difficulty = Difficulty.MEDIUM,
                    isBluetoothSupported = true,
                    isBluetoothEnabled = false,
                    permissionErrorMessage = "برای اتصال و بازی بلوتوثی در اندروید ۱۲ و بالاتر، دسترسی‌های لازم را صادر کنید.",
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
        composeRule.onNodeWithTag("bt_permission_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("bt_grant_permission_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("دسترسی بلوتوث صادر نشده است").assertIsDisplayed()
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
        composeRule.onNodeWithTag("settings_section_appearance").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_reset_appearance_button").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("settings_section_audio").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_trump_cut_sound_switch").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("settings_section_gameplay").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_trump_cut_effect_switch").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_haptic_switch").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_intensity_slider").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_reduced_motion_switch").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `datastore persists gameplay effect toggles, animation intensity, and reduced motion`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = SettingsDataStore(context)
        store.setTrumpCutEffectEnabled(false)
        store.setHapticFeedbackEnabled(false)
        store.setTrumpCutSoundEnabled(false)
        store.updateAnimationIntensity(1.35f)
        store.setReducedMotionEnabled(true)
        val loaded = store.getSettingsOnce()
        assertEquals(false, loaded.trumpCutEffectEnabled)
        assertEquals(false, loaded.hapticFeedbackEnabled)
        assertEquals(false, loaded.trumpCutSoundEnabled)
        assertEquals(1.35f, loaded.animationIntensity, 0.01f)
        assertEquals(true, loaded.reducedMotionEnabled)
    }

    @Test
    fun `stats screen displays Hakem Kot highlight tile`() {
        composeRule.setContent {
            HokmProTheme {
                StatsScreen(
                    profile = PlayerProfileEntity(
                        gamesPlayed = 10,
                        gamesWon = 7,
                        gamesLost = 3,
                        kotsWon = 2,
                        hakemKotsWon = 1
                    ),
                    records = emptyList(),
                    onResetStats = {},
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("stats_hakem_kot_tile").assertIsDisplayed()
        composeRule.onNodeWithText("حاکم کت").assertIsDisplayed()
    }

    @Test
    fun `launcher icon resources exist and manifest references official icons`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val res = context.resources
        val pkg = context.packageName
        assertTrue(res.getIdentifier("ic_launcher", "mipmap", pkg) != 0)
        assertTrue(res.getIdentifier("ic_launcher_round", "mipmap", pkg) != 0)
        assertTrue(res.getIdentifier("ic_launcher_logo_fg", "drawable", pkg) != 0)
        assertTrue(res.getIdentifier("img_avatar_classic_f", "drawable", pkg) != 0)
        val appInfo = context.applicationInfo
        assertTrue("Manifest must specify launcher icon resource", appInfo.icon != 0)
    }

    @Test
    fun `reaction picker shows all 12 custom 3D stickers and triggers selection`() {
        var selected: ReactionType? = null
        composeRule.setContent {
            HokmProTheme {
                ReactionPickerPanel(
                    visible = true,
                    cooldownRemainingMs = 0L,
                    onSelect = { selected = it },
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("reaction_picker_panel").assertIsDisplayed()
        ReactionType.entries.forEach { reaction ->
            composeRule.onNodeWithTag("reaction_item_${reaction.id}").performScrollTo().assertIsDisplayed()
        }
        composeRule.onNodeWithTag("reaction_item_crown").performScrollTo().performClick()
        assertEquals(ReactionType.CROWN, selected)
    }

    @Test
    fun `hand complete overlay renders Kot 2 pts and Hakem Kot 3 pts strictly from HandResult`() {
        val kotResult = RuleEngine.calculateHandResult(
            handNumber = 1,
            tricksTeamA = 7,
            tricksTeamB = 0,
            hokmSuit = Suit.SPADES,
            currentHakem = PlayerSeat.SOUTH
        )
        composeRule.setContent {
            HokmProTheme {
                HandCompleteOverlay(
                    result = kotResult,
                    scoreTeamA = 2,
                    scoreTeamB = 0,
                    targetPoints = 7,
                    nextHakemName = "میلاد",
                    onContinue = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("hand_complete_kot").assertIsDisplayed()
        composeRule.onNodeWithText("کــــت!").assertIsDisplayed()
        composeRule.onNodeWithText("۲ امتیاز").assertIsDisplayed()
        composeRule.onNodeWithText("۷ - ۰").assertIsDisplayed()
    }

    @Test
    fun `hand complete overlay renders Hakem Kot 3 pts with crown`() {
        val hakemKot = RuleEngine.calculateHandResult(
            handNumber = 2,
            tricksTeamA = 0,
            tricksTeamB = 7,
            hokmSuit = Suit.HEARTS,
            currentHakem = PlayerSeat.SOUTH
        )
        composeRule.setContent {
            HokmProTheme {
                HandCompleteOverlay(
                    result = hakemKot,
                    scoreTeamA = 0,
                    scoreTeamB = 3,
                    targetPoints = 7,
                    nextHakemName = "سهراب",
                    onContinue = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("hand_complete_hakem_kot").assertIsDisplayed()
        composeRule.onNodeWithText("حــــاکم کــــت!").assertIsDisplayed()
        composeRule.onNodeWithText("۳ امتیاز").assertIsDisplayed()
        composeRule.onNodeWithText("۷ - ۰").assertIsDisplayed()
    }
}
