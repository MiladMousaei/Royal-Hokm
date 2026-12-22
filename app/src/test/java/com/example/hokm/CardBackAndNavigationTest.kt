package com.example.hokm

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.R
import com.example.hokm.audio.AudioManager
import com.example.hokm.data.AppSettings
import com.example.hokm.data.SettingsDataStore
import com.example.hokm.engine.PlayerSeat
import com.example.hokm.engine.RuleEngine
import com.example.hokm.engine.Suit
import com.example.hokm.ui.DoubleBackExitTracker
import com.example.hokm.ui.components.PlayingCardBack
import com.example.hokm.ui.screens.MainMenuScreen
import com.example.hokm.ui.screens.RulesScreen
import com.example.hokm.ui.screens.SettingsScreen
import com.example.ui.theme.CardBackTheme
import com.example.ui.theme.CardTheme
import com.example.ui.theme.HokmProTheme
import com.example.ui.theme.LocalCardBackTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CardBackAndNavigationTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `card back collection has exact 8 designs including official logo and 3 uploaded artworks`() {
        val entries = CardBackTheme.entries
        assertEquals(8, entries.size)
        assertEquals(8, entries.map { it.persianName }.toSet().size)

        val expectedOrder = listOf(
            CardBackTheme.HOKM_ROYALE_OFFICIAL,
            CardBackTheme.CYRUS_THE_GREAT,
            CardBackTheme.PERSEPOLIS_PHOTO,
            CardBackTheme.LION_AND_SUN,
            CardBackTheme.ROYAL_EMERALD,
            CardBackTheme.BLACK_PREMIUM,
            CardBackTheme.PERSIAN_HERITAGE,
            CardBackTheme.PERSIAN_TILE
        )
        assertEquals(expectedOrder, entries)

        val framed = entries.filter { it.isFramedArtwork }
        assertEquals(
            setOf(
                CardBackTheme.CYRUS_THE_GREAT,
                CardBackTheme.PERSEPOLIS_PHOTO,
                CardBackTheme.LION_AND_SUN
            ),
            framed.toSet()
        )
        assertEquals(1, entries.count { it.isOfficialLogo })

        // Verify legacy DataStore enum migration
        assertEquals(CardBackTheme.ROYAL_EMERALD, CardBackTheme.fromName("ROYAL_EMERALD_GOLD"))
        assertEquals(CardBackTheme.BLACK_PREMIUM, CardBackTheme.fromName("LUXURY_BLACK_GOLD"))
        assertEquals(CardBackTheme.PERSIAN_HERITAGE, CardBackTheme.fromName("PERSIAN_ISLIMI"))
        assertEquals(CardBackTheme.PERSIAN_TILE, CardBackTheme.fromName("PERSIAN_TILEWORK"))
        assertEquals(CardBackTheme.PERSEPOLIS_PHOTO, CardBackTheme.fromName("PERSEPOLIS_RELIEF"))
        assertEquals(CardBackTheme.DEFAULT, CardBackTheme.fromName("UNKNOWN_VALUE"))
    }

    @Test
    fun `all 8 card back drawables and real Persian royal background music raw file exist`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val res = context.resources
        val pkg = context.packageName
        val requiredDrawables = listOf(
            "img_hokm_royale_logo",
            "img_back_cyrus",
            "img_back_persepolis_photo",
            "img_back_lion_sun",
            "img_card_back",
            "img_back_black_gold",
            "img_back_islimi",
            "img_back_tilework"
        )
        requiredDrawables.forEach { name ->
            val id = res.getIdentifier(name, "drawable", pkg)
            assertTrue("Missing drawable resource: $name", id != 0)
        }

        val musicId = res.getIdentifier("bg_music_persian_royal", "raw", pkg)
        assertEquals(R.raw.bg_music_persian_royal, musicId)
        val rawLength = res.openRawResource(musicId).use { it.readBytes().size }
        assertTrue(
            "Trimmed background music OGG file must be lightweight and substantial (250KB..1MB), got $rawLength",
            rawLength in 250_000..1_000_000
        )
    }

    @Test
    fun `datastore persists all 8 card back themes without altering card face theme and persists music toggle`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = SettingsDataStore(context)
        store.updateCardTheme(CardTheme.PERSIAN_TRADITIONAL)

        CardBackTheme.entries.forEach { theme ->
            store.updateCardBackTheme(theme)
            val loaded = store.getSettingsOnce()
            assertEquals(theme.name, loaded.cardBackThemeId)
            assertEquals(CardTheme.PERSIAN_TRADITIONAL.name, loaded.cardThemeId)
        }

        store.setMusicEnabled(false)
        assertFalse(store.getSettingsOnce().musicEnabled)
        store.setMusicEnabled(true)
        assertTrue(store.getSettingsOnce().musicEnabled)

        store.updateCardBackTheme(CardBackTheme.LION_AND_SUN)
        store.resetAppearanceDefaults()
        assertEquals(CardBackTheme.DEFAULT.name, store.getSettingsOnce().cardBackThemeId)
    }

    @Test
    fun `audio manager releases music player cleanly on release and keeps existing toggle API`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val audio = AudioManager(context)
        audio.musicEnabled = true
        audio.onForeground()
        audio.musicEnabled = false
        audio.onBackground()
        audio.release()
        assertFalse(audio.isMusicPlaying())
        assertFalse(audio.hasActiveMusicPlayerInstance())
    }

    @Test
    fun `settings screen shows exact 8 card back themes, existing single music switch, and handles selection and reset`() {
        var selectedTheme: CardBackTheme? = null
        var resetClicked = false
        var musicToggled = false
        composeRule.setContent {
            HokmProTheme {
                SettingsScreen(
                    settings = AppSettings(cardBackThemeId = CardBackTheme.ROYAL_EMERALD.name),
                    hasSavedGame = false,
                    onDifficultyChange = {},
                    onTargetPointsChange = {},
                    onTableThemeChange = {},
                    onCardThemeChange = {},
                    onCardBackThemeChange = { selectedTheme = it },
                    onResetCardBackDefault = { resetClicked = true },
                    onResetAppearanceDefaults = {},
                    onToggleSound = {},
                    onToggleMusic = { musicToggled = true },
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
        // All 4 expandable sections start collapsed
        composeRule.onNodeWithTag("settings_section_appearance").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_section_audio").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_section_gameplay").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_section_multiplayer").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_card_back_section").assertDoesNotExist()
        composeRule.onNodeWithTag("settings_music_switch").assertDoesNotExist()

        // Expand Appearance section
        composeRule.onNodeWithTag("settings_section_appearance").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_card_back_section").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("طرح پشت کارت‌ها (۸ طرح)").assertIsDisplayed()

        CardBackTheme.entries.forEach { theme ->
            composeRule.onNodeWithTag("card_back_theme_${theme.name.lowercase()}")
                .performScrollTo()
                .assertIsDisplayed()
        }

        composeRule.onNodeWithTag("card_back_theme_cyrus_the_great")
            .performScrollTo()
            .performClick()
        assertEquals(CardBackTheme.CYRUS_THE_GREAT, selectedTheme)

        composeRule.onNodeWithTag("card_back_theme_persepolis_photo")
            .performScrollTo()
            .performClick()
        assertEquals(CardBackTheme.PERSEPOLIS_PHOTO, selectedTheme)

        composeRule.onNodeWithTag("card_back_theme_lion_and_sun")
            .performScrollTo()
            .performClick()
        assertEquals(CardBackTheme.LION_AND_SUN, selectedTheme)

        composeRule.onNodeWithTag("settings_reset_card_back_button")
            .performScrollTo()
            .performClick()
        assertTrue(resetClicked)

        // Expand Audio section simultaneously (Appearance remains open)
        composeRule.onNodeWithTag("settings_section_audio").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_music_switch")
            .performScrollTo()
            .performClick()
        assertTrue(musicToggled)
        composeRule.onNodeWithTag("settings_card_back_section").assertExists()
    }

    @Test
    fun `all 8 card backs render consistently via LocalCardBackTheme for single player and bluetooth tables`() {
        composeRule.setContent {
            HokmProTheme {
                Column {
                    CardBackTheme.entries.chunked(4).forEach { row ->
                        Row {
                            row.forEach { theme ->
                                CompositionLocalProvider(LocalCardBackTheme provides theme) {
                                    PlayingCardBack(modifier = Modifier.width(64.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        CardBackTheme.entries.forEach { theme ->
            val expectedDesc = if (theme.isOfficialLogo) {
                "پشت کارت: لوگوی رسمی HOKM ROYALE"
            } else {
                "پشت کارت: ${theme.persianName}"
            }
            composeRule.onNodeWithContentDescription(expectedDesc).assertIsDisplayed()
        }
    }

    @Test
    fun `double back exit tracker enforces exact 2000ms window and exact Persian message`() {
        assertEquals(
            "برای خروج، یک بار دیگر دکمه بازگشت را بزنید",
            DoubleBackExitTracker.EXIT_WARNING_MESSAGE
        )
        assertEquals(2_000L, DoubleBackExitTracker.DEFAULT_EXIT_WINDOW_MS)

        val tracker = DoubleBackExitTracker()
        assertEquals(DoubleBackExitTracker.BackExitAction.SHOW_WARNING, tracker.onBackPressed(1_000L))
        assertEquals(DoubleBackExitTracker.BackExitAction.EXIT_APP, tracker.onBackPressed(2_500L))

        assertEquals(DoubleBackExitTracker.BackExitAction.SHOW_WARNING, tracker.onBackPressed(10_000L))
        assertEquals(DoubleBackExitTracker.BackExitAction.EXIT_APP, tracker.onBackPressed(12_000L))

        assertEquals(DoubleBackExitTracker.BackExitAction.SHOW_WARNING, tracker.onBackPressed(20_000L))
        assertEquals(DoubleBackExitTracker.BackExitAction.SHOW_WARNING, tracker.onBackPressed(22_001L))
        assertEquals(DoubleBackExitTracker.BackExitAction.EXIT_APP, tracker.onBackPressed(23_200L))

        assertEquals(DoubleBackExitTracker.BackExitAction.SHOW_WARNING, tracker.onBackPressed(30_000L))
        tracker.reset()
        assertEquals(DoubleBackExitTracker.BackExitAction.SHOW_WARNING, tracker.onBackPressed(30_500L))
    }

    @Test
    fun `main menu places rules button directly below bluetooth button and triggers navigation`() {
        var rulesOpened = false
        composeRule.setContent {
            HokmProTheme {
                MainMenuScreen(
                    settings = AppSettings(playerName = "میلاد", avatarId = 0),
                    gamesWon = 4,
                    savedSnapshot = null,
                    onStartSinglePlayer = {},
                    onContinueSavedGame = {},
                    onOpenBluetooth = {},
                    onOpenRules = { rulesOpened = true },
                    onPickDifficulty = {},
                    onOpenProfile = {},
                    onOpenSettings = {},
                    onOpenAbout = {}
                )
            }
        }
        composeRule.waitForIdle()
        val rulesNode = composeRule.onNodeWithTag("menu_rules_button")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.waitForIdle()
        val btBounds = composeRule.onNodeWithTag("menu_bluetooth_button")
            .getUnclippedBoundsInRoot()
        val rulesBounds = rulesNode.getUnclippedBoundsInRoot()

        assertTrue(
            "Rules button (${rulesBounds.top}) must sit below Bluetooth button (${btBounds.bottom})",
            rulesBounds.top >= btBounds.bottom
        )
        composeRule.onNodeWithText("قوانین بازی و راهنما").assertIsDisplayed()
        rulesNode.performClick()
        assertTrue(rulesOpened)
    }

    @Test
    fun `rules screen displays all 6 sections matching RuleEngine scoring and 8 card backs`() {
        var backPressed = false
        composeRule.setContent {
            HokmProTheme {
                RulesScreen(onBack = { backPressed = true })
            }
        }
        composeRule.waitForIdle()
        val sections = listOf(
            "rules_section_intro",
            "rules_section_hakem",
            "rules_section_gameplay",
            "rules_section_scoring",
            "rules_section_modes",
            "rules_section_features"
        )
        sections.forEach { tag ->
            composeRule.onNodeWithTag(tag).performScrollTo().assertIsDisplayed()
        }
        composeRule.onNodeWithTag("rules_section_scoring").performScrollTo()
        composeRule.onNodeWithText("۱ امتیاز").assertIsDisplayed()
        composeRule.onNodeWithText("۲ امتیاز").assertIsDisplayed()
        composeRule.onNodeWithText("۳ امتیاز").assertIsDisplayed()

        composeRule.onNodeWithTag("rules_section_features").performScrollTo()
        composeRule.onNodeWithText("۶ طرح میز، ۵ طرح رویه کارت و ۸ طرح اختصاصی و ایرانی پشت کارت با ذخیره دائمی.")
            .assertIsDisplayed()

        composeRule.onNodeWithTag("subscreen_back_button").performClick()
        assertTrue(backPressed)
    }

    @Test
    fun `rule engine scoring remains intact at 1 normal, 2 kot, and 3 hakem kot`() {
        val normal = RuleEngine.calculateHandResult(1, 7, 3, Suit.SPADES, PlayerSeat.SOUTH)
        val kot = RuleEngine.calculateHandResult(2, 7, 0, Suit.HEARTS, PlayerSeat.SOUTH)
        val hakemKot = RuleEngine.calculateHandResult(3, 0, 7, Suit.DIAMONDS, PlayerSeat.SOUTH)

        assertEquals(1, normal.pointsAwarded)
        assertEquals(2, kot.pointsAwarded)
        assertEquals(3, hakemKot.pointsAwarded)
        assertNotEquals(normal.pointsAwarded, kot.pointsAwarded)
        assertNotEquals(kot.pointsAwarded, hakemKot.pointsAwarded)
    }
}
