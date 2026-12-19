package com.example.hokm

import android.content.Context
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
    fun `card back collection has exactly 12 unique designs grouped 4 royal and 8 iranian`() {
        val entries = CardBackTheme.entries
        assertEquals(12, entries.size)
        assertEquals(12, entries.map { it.persianName }.toSet().size)

        val royal = entries.filter { it.categoryPersian == "سلطنتی و اختصاصی" }
        val iranian = entries.filter { it.categoryPersian == "تاریخ و هنر ایران" }
        assertEquals(4, royal.size)
        assertEquals(8, iranian.size)

        val official = entries.filter { it.isOfficialLogo }
        assertEquals(1, official.size)
        assertEquals(CardBackTheme.HOKM_ROYALE_OFFICIAL, official.first())
    }

    @Test
    fun `all 11 card back image drawables and official logo asset exist in resources`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val res = context.resources
        val pkg = context.packageName
        val requiredDrawables = listOf(
            "img_hokm_royale_logo",
            "img_card_back",
            "img_back_black_gold",
            "img_back_diamond",
            "img_back_achaemenid",
            "img_back_persepolis",
            "img_back_islimi",
            "img_back_tilework",
            "img_back_carpet",
            "img_back_miniature",
            "img_back_ghalamzani",
            "img_back_stucco"
        )
        requiredDrawables.forEach { name ->
            val id = res.getIdentifier(name, "drawable", pkg)
            assertTrue("Missing drawable resource: $name", id != 0)
        }
    }

    @Test
    fun `datastore persists all 12 card back themes without altering card face theme and resets cleanly`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = SettingsDataStore(context)
        store.updateCardTheme(CardTheme.PERSIAN_TRADITIONAL)

        CardBackTheme.entries.forEach { theme ->
            store.updateCardBackTheme(theme)
            val loaded = store.getSettingsOnce()
            assertEquals(theme.name, loaded.cardBackThemeId)
            // Card face theme must remain completely unaffected
            assertEquals(CardTheme.PERSIAN_TRADITIONAL.name, loaded.cardThemeId)
        }

        store.updateCardBackTheme(CardBackTheme.PERSIAN_MINIATURE)
        store.resetAppearanceDefaults()
        assertEquals(CardBackTheme.DEFAULT.name, store.getSettingsOnce().cardBackThemeId)
    }

    @Test
    fun `settings screen shows all 12 card back themes and handles selection and reset`() {
        var selectedTheme: CardBackTheme? = null
        var resetClicked = false
        composeRule.setContent {
            HokmProTheme {
                SettingsScreen(
                    settings = AppSettings(cardBackThemeId = CardBackTheme.ROYAL_EMERALD_GOLD.name),
                    hasSavedGame = false,
                    onDifficultyChange = {},
                    onTargetPointsChange = {},
                    onTableThemeChange = {},
                    onCardThemeChange = {},
                    onCardBackThemeChange = { selectedTheme = it },
                    onResetCardBackDefault = { resetClicked = true },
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
        composeRule.onNodeWithTag("settings_card_back_section").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("طرح پشت کارت‌ها (۱۲ طرح)").assertIsDisplayed()

        CardBackTheme.entries.forEach { theme ->
            composeRule.onNodeWithTag("card_back_theme_${theme.name.lowercase()}")
                .performScrollTo()
                .assertIsDisplayed()
        }

        composeRule.onNodeWithTag("card_back_theme_hokm_royale_official")
            .performScrollTo()
            .performClick()
        assertEquals(CardBackTheme.HOKM_ROYALE_OFFICIAL, selectedTheme)

        composeRule.onNodeWithTag("settings_reset_card_back_button")
            .performScrollTo()
            .performClick()
        assertTrue(resetClicked)
    }

    @Test
    fun `official logo card back renders exact official logo content description and inherits LocalCardBackTheme`() {
        composeRule.setContent {
            HokmProTheme(cardBackTheme = CardBackTheme.HOKM_ROYALE_OFFICIAL) {
                PlayingCardBack(modifier = Modifier.width(96.dp))
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("پشت کارت: لوگوی رسمی HOKM ROYALE")
            .assertIsDisplayed()
    }

    @Test
    fun `all 12 card backs render consistently via LocalCardBackTheme for single player and bluetooth tables`() {
        composeRule.setContent {
            HokmProTheme {
                androidx.compose.foundation.layout.Column {
                    CardBackTheme.entries.chunked(4).forEach { row ->
                        androidx.compose.foundation.layout.Row {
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
        // 1st press shows warning
        assertEquals(DoubleBackExitTracker.BackExitAction.SHOW_WARNING, tracker.onBackPressed(1_000L))
        // 2nd press within 2000ms exits
        assertEquals(DoubleBackExitTracker.BackExitAction.EXIT_APP, tracker.onBackPressed(2_500L))

        // Exact 2000ms boundary exits
        assertEquals(DoubleBackExitTracker.BackExitAction.SHOW_WARNING, tracker.onBackPressed(10_000L))
        assertEquals(DoubleBackExitTracker.BackExitAction.EXIT_APP, tracker.onBackPressed(12_000L))

        // >2000ms resets timer and counts as a new 1st press
        assertEquals(DoubleBackExitTracker.BackExitAction.SHOW_WARNING, tracker.onBackPressed(20_000L))
        assertEquals(DoubleBackExitTracker.BackExitAction.SHOW_WARNING, tracker.onBackPressed(22_001L))
        assertEquals(DoubleBackExitTracker.BackExitAction.EXIT_APP, tracker.onBackPressed(23_200L))

        // Manual reset clears pending state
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
    fun `rules screen displays all 6 sections matching RuleEngine scoring and handles back`() {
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
