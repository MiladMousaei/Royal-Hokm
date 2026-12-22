package com.example.hokm

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.hokm.audio.AudioManager
import com.example.hokm.bluetooth.BtMatchPairing
import com.example.hokm.bluetooth.BtRoomMode
import com.example.hokm.bluetooth.BtRoomPlayer
import com.example.hokm.bluetooth.BtRoomState
import com.example.hokm.bluetooth.HostMoveValidator
import com.example.hokm.bluetooth.PlayerReactionPayload
import com.example.hokm.bluetooth.ProjectedGameSnapshot
import com.example.hokm.bluetooth.ReconnectGraceTracker
import com.example.hokm.data.AppSettings
import com.example.hokm.engine.AiDecisionEngine
import com.example.hokm.engine.Card
import com.example.hokm.engine.Difficulty
import com.example.hokm.engine.GameEngine
import com.example.hokm.engine.GameMode
import com.example.hokm.engine.GamePhase
import com.example.hokm.engine.HandResult
import com.example.hokm.engine.HokmPlayMode
import com.example.hokm.engine.PlayedCard
import com.example.hokm.engine.PlayerManager
import com.example.hokm.engine.PlayerSeat
import com.example.hokm.engine.Rank
import com.example.hokm.engine.ReactionType
import com.example.hokm.engine.RuleEngine
import com.example.hokm.engine.ScoreManager
import com.example.hokm.engine.Suit
import com.example.hokm.engine.Team
import com.example.hokm.engine.TurnAutoPlaySelector
import com.example.hokm.ui.HokmUiState
import com.example.hokm.ui.components.HandCompleteOverlay
import com.example.hokm.ui.components.HokmSelectionOverlay
import com.example.hokm.ui.components.MatchCompleteOverlay
import com.example.hokm.ui.components.WebVersionDialog
import com.example.hokm.ui.components.reactionDrawableFor
import com.example.hokm.ui.screens.GameTableScreen
import com.example.hokm.ui.screens.MainMenuScreen
import com.example.hokm.ui.screens.ProfileScreen
import com.example.hokm.ui.screens.RulesScreen
import com.example.hokm.ui.screens.SettingsScreen
import com.example.hokm.ui.AnimationController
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
@Config(sdk = [34])
class TenPartUpgradeTest {

    @get:Rule
    val composeRule = createComposeRule()

    // --- 1. Score & Tricks Perspective in Bluetooth Multiplayer ---

    @Test
    fun gameTableHud_showsViewerTeamPerspective_forHostAndGuest() {
        val engine = GameEngine()
        val base = engine.createNewMatch(GameMode.BLUETOOTH_MULTIPLAYER, Difficulty.MEDIUM, 7, PlayerManager.buildSeatProfiles("میزبان", 0, GameMode.BLUETOOTH_MULTIPLAYER, fourPlayerReal = true))
        val playing = base.copy(
            phase = GamePhase.PLAYING,
            hokmSuit = Suit.SPADES,
            tricksTeamA = 4,
            tricksTeamB = 1,
            scoreTeamA = 3,
            scoreTeamB = 2,
            hands = PlayerSeat.entries.associateWith { listOf(Card(Suit.SPADES, Rank.ACE)) }
        )

        // Guest sits at EAST (TEAM_B): must see "ما: ۲" & "۱/۷", "حریف: ۳" & "۴/۷"
        composeRule.setContent {
            HokmProTheme {
                GameTableScreen(
                    uiState = HokmUiState(
                        gameState = playing,
                        isBluetoothMatch = true,
                        btMySeat = PlayerSeat.EAST
                    ),
                    soundEnabled = true,
                    singleTapPlay = true,
                    playerCustomAvatarPath = null,
                    animController = AnimationController(1f, 1f),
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

        composeRule.onNodeWithText("ما: ۲").assertIsDisplayed()
        composeRule.onNodeWithText("۱/۷").assertIsDisplayed()
        composeRule.onNodeWithText("حریف: ۳").assertIsDisplayed()
        composeRule.onNodeWithText("۴/۷").assertIsDisplayed()
    }

    @Test
    fun handAndMatchCompleteOverlays_useViewerTeamPerspective() {
        val result = HandResult(
            handNumber = 2,
            winnerTeam = Team.TEAM_A,
            tricksTeamA = 7,
            tricksTeamB = 0,
            pointsAwarded = 2,
            isKot = true,
            isHakemKot = false,
            hokmSuit = Suit.HEARTS,
            previousHakem = PlayerSeat.SOUTH,
            nextHakem = PlayerSeat.SOUTH
        )
        val summary = ScoreManager.buildMatchSummary(
            teamAScore = 7,
            teamBScore = 4,
            handHistory = listOf(result),
            matchStartTimeMillis = 1_000L,
            nowMillis = 61_000L
        )
        assertEquals(1, summary.kotsByTeamA)
        assertEquals(0, summary.kotsByTeamB)

        composeRule.setContent {
            HokmProTheme {
                HandCompleteOverlay(
                    result = result,
                    scoreTeamA = 5,
                    scoreTeamB = 2,
                    targetPoints = 7,
                    nextHakemName = "کوروش",
                    reducedMotion = true,
                    viewerTeam = Team.TEAM_B,
                    onContinue = {}
                )
            }
        }
        composeRule.onNodeWithText("تیم برنده: تیم حریف").assertIsDisplayed()
    }

    @Test
    fun matchCompleteOverlay_showsTeamBKotsCorrectly() {
        val teamBWonKot = HandResult(
            handNumber = 1,
            winnerTeam = Team.TEAM_B,
            tricksTeamA = 0,
            tricksTeamB = 7,
            pointsAwarded = 2,
            isKot = true,
            isHakemKot = false,
            hokmSuit = Suit.CLUBS,
            previousHakem = PlayerSeat.WEST,
            nextHakem = PlayerSeat.WEST
        )
        val summary = ScoreManager.buildMatchSummary(
            teamAScore = 2,
            teamBScore = 7,
            handHistory = listOf(teamBWonKot),
            matchStartTimeMillis = 0L,
            nowMillis = 120_000L
        )
        assertEquals(1, summary.kotsByTeamB)

        composeRule.setContent {
            HokmProTheme {
                MatchCompleteOverlay(
                    summary = summary,
                    viewerTeam = Team.TEAM_B,
                    onPlayAgain = {},
                    onBackToMenu = {}
                )
            }
        }
        composeRule.onNodeWithText("تبریک! قهرمان شدید").assertIsDisplayed()
    }

    // --- 2. Special Game Modes: Ners, Ace Ners, Sers ---

    @Test
    fun specialModes_rankStrengthAndTrickWinners_areExact() {
        // SERS: A > K > Q > ... > 2
        val trickSers = listOf(
            PlayedCard(PlayerSeat.SOUTH, Card(Suit.SPADES, Rank.TWO)),
            PlayedCard(PlayerSeat.EAST, Card(Suit.SPADES, Rank.ACE)),
            PlayedCard(PlayerSeat.NORTH, Card(Suit.SPADES, Rank.KING)),
            PlayedCard(PlayerSeat.WEST, Card(Suit.HEARTS, Rank.ACE)) // off-suit never wins (no trump!)
        )
        assertEquals(PlayerSeat.EAST, RuleEngine.determineTrickWinner(trickSers, hokmSuit = null, playMode = HokmPlayMode.SERS).seat)

        // NERS: 2 > 3 > ... > K > A
        val trickNers = listOf(
            PlayedCard(PlayerSeat.SOUTH, Card(Suit.SPADES, Rank.ACE)),
            PlayedCard(PlayerSeat.EAST, Card(Suit.SPADES, Rank.TWO)),
            PlayedCard(PlayerSeat.NORTH, Card(Suit.SPADES, Rank.THREE)),
            PlayedCard(PlayerSeat.WEST, Card(Suit.CLUBS, Rank.TWO)) // off-suit never wins
        )
        assertEquals(PlayerSeat.EAST, RuleEngine.determineTrickWinner(trickNers, hokmSuit = Suit.CLUBS, playMode = HokmPlayMode.NERS).seat)
        assertFalse(RuleEngine.isTrumpCutPlay(trickNers.take(3), Card(Suit.CLUBS, Rank.TWO), seat = PlayerSeat.WEST, trumpSuit = Suit.CLUBS, playMode = HokmPlayMode.NERS))

        // ACE_NERS: A > 2 > 3 > ... > K
        assertTrue(RuleEngine.cardStrength(Rank.ACE, HokmPlayMode.ACE_NERS) > RuleEngine.cardStrength(Rank.TWO, HokmPlayMode.ACE_NERS))
        assertTrue(RuleEngine.cardStrength(Rank.TWO, HokmPlayMode.ACE_NERS) > RuleEngine.cardStrength(Rank.KING, HokmPlayMode.ACE_NERS))
        val trickAceNers = listOf(
            PlayedCard(PlayerSeat.SOUTH, Card(Suit.DIAMONDS, Rank.KING)),
            PlayedCard(PlayerSeat.EAST, Card(Suit.DIAMONDS, Rank.TWO)),
            PlayedCard(PlayerSeat.NORTH, Card(Suit.DIAMONDS, Rank.ACE)),
            PlayedCard(PlayerSeat.WEST, Card(Suit.DIAMONDS, Rank.TEN))
        )
        assertEquals(PlayerSeat.NORTH, RuleEngine.determineTrickWinner(trickAceNers, hokmSuit = null, playMode = HokmPlayMode.ACE_NERS).seat)
    }

    @Test
    fun specialModes_scoringIsStandardOnePoint_noKotBonus() {
        val result = RuleEngine.calculateHandResult(
            handNumber = 1,
            tricksTeamA = 7,
            tricksTeamB = 0,
            hokmSuit = null,
            currentHakem = PlayerSeat.SOUTH,
            playMode = HokmPlayMode.NERS
        )
        assertEquals(Team.TEAM_A, result.winnerTeam)
        assertEquals(1, result.pointsAwarded)
        assertFalse(result.isKot)
        assertFalse(result.isHakemKot)
        assertNull(result.hokmSuit)
        assertEquals(HokmPlayMode.NERS, result.playMode)
    }

    @Test
    fun specialModes_engineSelection_snapshotAndHostValidation() {
        val engine = GameEngine()
        val profiles = PlayerManager.buildSeatProfiles("کوروش", 0, GameMode.SINGLE_PLAYER)
        val initial = engine.createNewMatch(
            gameMode = GameMode.SINGLE_PLAYER,
            difficulty = Difficulty.PRO,
            targetMatchPoints = 7,
            seatProfiles = profiles,
            enabledSpecialModes = setOf(HokmPlayMode.NERS)
        )
        val choosing = engine.finishInitialDeal(initial).copy(hakemSeat = PlayerSeat.SOUTH, currentTurn = PlayerSeat.SOUTH)

        // Disabled mode (SERS) must be rejected by Host validator and ignored by engine
        assertFalse(HostMoveValidator.validateGuestPlayMode(choosing, PlayerSeat.SOUTH, HokmPlayMode.SERS, null))
        assertTrue(HostMoveValidator.validateGuestPlayMode(choosing, PlayerSeat.SOUTH, HokmPlayMode.NERS, null))
        assertFalse(HostMoveValidator.validateGuestPlayMode(choosing, PlayerSeat.SOUTH, HokmPlayMode.NORMAL_HOKM, null))

        val selected = engine.selectPlayMode(choosing, HokmPlayMode.NERS, Suit.SPADES)
        assertEquals(HokmPlayMode.NERS, selected.playMode)
        assertNull(selected.hokmSuit)
        assertEquals(GamePhase.DEALING_REMAINING, selected.phase)

        val serialized = engine.serializeSnapshot(selected)
        val restored = engine.deserializeSnapshot(serialized, profiles)
        assertNotNull(restored)
        assertEquals(HokmPlayMode.NERS, restored!!.playMode)
        assertNull(restored.hokmSuit)
        assertEquals(setOf(HokmPlayMode.NERS), restored.enabledSpecialModes)

        // AI plays legal card in no-trump mode without crashing
        val playing = engine.finishRemainingDeal(selected)
        val aiCard = AiDecisionEngine().chooseCard(
            seat = playing.currentTurn,
            hand = playing.hands[playing.currentTurn].orEmpty(),
            currentTrick = emptyList(),
            completedTricks = emptyList(),
            hokmSuit = null,
            difficulty = Difficulty.PRO,
            teamTricks = 0,
            opponentTricks = 0,
            hakemSeat = playing.hakemSeat,
            playMode = HokmPlayMode.NERS
        )
        assertTrue(aiCard in playing.hands[playing.currentTurn].orEmpty())
    }

    @Test
    fun projectedSnapshot_roundTripsSpecialModeAndNullableHandResultSuit() {
        val engine = GameEngine()
        val state = engine.createNewMatch(
            gameMode = GameMode.BLUETOOTH_MULTIPLAYER,
            difficulty = Difficulty.MEDIUM,
            targetMatchPoints = 7,
            seatProfiles = PlayerManager.buildSeatProfiles("مهدی", 2, GameMode.BLUETOOTH_MULTIPLAYER, fourPlayerReal = true),
            enabledSpecialModes = setOf(HokmPlayMode.NERS, HokmPlayMode.ACE_NERS)
        ).copy(
            playMode = HokmPlayMode.ACE_NERS,
            hokmSuit = null,
            lastHandResult = HandResult(1, Team.TEAM_B, 2, 7, 1, false, false, null, PlayerSeat.SOUTH, PlayerSeat.EAST, HokmPlayMode.ACE_NERS)
        )
        val projected = ProjectedGameSnapshot.fromHostState(
            state = state,
            recipientSeat = PlayerSeat.EAST,
            pairing = BtMatchPairing.COMPETITIVE,
            roomMode = BtRoomMode.FOUR_PLAYER_REAL,
            staticAiSeats = setOf(PlayerSeat.NORTH, PlayerSeat.WEST)
        )
        val decoded = ProjectedGameSnapshot.fromPayload(projected.toPayload())
        assertNotNull(decoded)
        assertEquals(HokmPlayMode.ACE_NERS, decoded!!.playMode)
        assertNull(decoded.hokmSuit)
        assertNull(decoded.lastHandResult?.hokmSuit)
        assertEquals(HokmPlayMode.ACE_NERS, decoded.lastHandResult?.playMode)
        assertEquals(setOf(HokmPlayMode.NERS, HokmPlayMode.ACE_NERS), decoded.enabledSpecialModes)
        assertEquals(setOf(PlayerSeat.NORTH, PlayerSeat.WEST), decoded.staticAiSeats)
    }

    @Test
    fun hokmSelectionOverlay_disablesSuitsWhenSpecialModeChosen() {
        var selectedResult: Pair<HokmPlayMode, Suit?>? = null
        composeRule.setContent {
            HokmProTheme {
                HokmSelectionOverlay(
                    handFive = listOf(Card(Suit.SPADES, Rank.TWO), Card(Suit.HEARTS, Rank.THREE)),
                    hakemName = "کوروش",
                    enabledSpecialModes = setOf(HokmPlayMode.NERS, HokmPlayMode.SERS),
                    onSelectSuit = {},
                    onSelectPlayMode = { mode, suit -> selectedResult = mode to suit }
                )
            }
        }
        composeRule.onNodeWithTag("hokm_mode_ners").performClick()
        composeRule.onNodeWithTag("hokm_choice_spades").assertIsNotEnabled()
        composeRule.onNodeWithTag("hokm_confirm_special_mode_button").performClick()
        assertEquals(HokmPlayMode.NERS to null, selectedResult)
    }

    // --- 3. Dynamic Multiplayer 2-4 Players + AI Fill & 30s Grace Compatibility ---

    @Test
    fun multiplayerRoomState_allows2To4HumansWithDynamicAiFill() {
        val twoHumans = BtRoomState(
            roomMode = BtRoomMode.FOUR_PLAYER_REAL,
            roomName = "اتاق چندنفره",
            hostName = "کوروش",
            difficulty = Difficulty.MEDIUM,
            players = listOf(
                BtRoomPlayer(PlayerSeat.SOUTH, "کوروش", 0, connected = true, isHost = true),
                BtRoomPlayer(PlayerSeat.WEST, "مهدی", 2, connected = true),
                BtRoomPlayer(PlayerSeat.NORTH, "خالی", 3, connected = false),
                BtRoomPlayer(PlayerSeat.EAST, "خالی", 4, connected = false)
            ),
            enabledSpecialModes = setOf(HokmPlayMode.NERS)
        )
        assertTrue(twoHumans.canStartMatch)
        assertEquals(2, twoHumans.humanSeatCount)
        assertEquals(2, twoHumans.aiFillCount)

        val decoded = BtRoomState.fromPayload(twoHumans.toPayload())
        assertNotNull(decoded)
        assertEquals(setOf(HokmPlayMode.NERS), decoded!!.enabledSpecialModes)

        val tracker = ReconnectGraceTracker()
        assertTrue(tracker.recordDisconnect(PlayerSeat.WEST, "pid-west", "مهدی", nowElapsedMs = 0L))
        assertEquals(30, tracker.remainingSeconds(PlayerSeat.WEST, nowElapsedMs = 0L))
        assertFalse(tracker.isTakenOverByAi(PlayerSeat.WEST))
        assertTrue(tracker.isExpired(PlayerSeat.WEST, nowElapsedMs = 30_000L))
    }

    @Test
    fun turnTimer_skipsStaticAiSeatsInDynamicMultiplayer() {
        val engine = GameEngine()
        val profiles = PlayerManager.buildSeatProfiles("کوروش", 0, GameMode.SINGLE_PLAYER)
        val state = engine.createNewMatch(GameMode.BLUETOOTH_MULTIPLAYER, Difficulty.MEDIUM, 7, profiles)
            .copy(phase = GamePhase.PLAYING, currentTurn = PlayerSeat.NORTH) // NORTH is AI in 2P+2AI / empty slot
        assertFalse(TurnAutoPlaySelector.shouldRunTimerForState(state, isBluetoothMatch = true, btRoomMode = BtRoomMode.FOUR_PLAYER_REAL))
    }

    // --- 4. Reactions: MIDDLE_FINGER replaces HEARTBROKEN ---

    @Test
    fun reactions_contain12Stickers_middleFingerReplacesHeartbroken() {
        assertEquals(12, ReactionType.entries.size)
        assertTrue(ReactionType.MIDDLE_FINGER in ReactionType.entries)
        assertNull(ReactionType.fromId("heartbroken"))
        assertEquals(ReactionType.MIDDLE_FINGER, ReactionType.fromId("middle_finger"))
        assertNull(reactionDrawableFor(ReactionType.MIDDLE_FINGER))

        val payload = PlayerReactionPayload("pid1", PlayerSeat.EAST, ReactionType.MIDDLE_FINGER.id, 12345L, "evt-1")
        val decoded = PlayerReactionPayload.fromPayload(payload.toPayload())
        assertEquals(payload, decoded)
    }

    // --- 5. Character Names & Profile Sync ---

    @Test
    fun playerManager_defaultNamesAreUpdated() {
        assertEquals("کوروش", PlayerManager.avatarById(0).persianName)
        assertEquals("مهدی", PlayerManager.avatarById(2).persianName)
        assertEquals("آدرینا", PlayerManager.avatarById(3).persianName)
    }

    @Test
    fun profileScreen_autoFillsBlankName_andConfirmsBeforeOverwritingCustomName() {
        var latestName = ""
        composeRule.setContent {
            HokmProTheme {
                ProfileScreen(
                    playerName = "",
                    avatarId = 0,
                    customAvatarPath = null,
                    wins = 0,
                    losses = 0,
                    kots = 0,
                    onNameChanged = { latestName = it },
                    onSelectPresetAvatar = {},
                    onSaveCustomAvatarPath = {},
                    onRemoveCustomAvatar = {},
                    onOpenStats = {},
                    onBack = {}
                )
            }
        }
        composeRule.onNodeWithTag("profile_avatar_3").performScrollTo().performClick()
        assertEquals("آدرینا", latestName)
    }

    @Test
    fun profileScreen_preservesCustomNameWhenUserDeclinesConfirmation() {
        var latestName = "سحر"
        composeRule.setContent {
            HokmProTheme {
                ProfileScreen(
                    playerName = "سحر",
                    avatarId = 0,
                    customAvatarPath = null,
                    wins = 0,
                    losses = 0,
                    kots = 0,
                    onNameChanged = { latestName = it },
                    onSelectPresetAvatar = {},
                    onSaveCustomAvatarPath = {},
                    onRemoveCustomAvatar = {},
                    onOpenStats = {},
                    onBack = {}
                )
            }
        }
        composeRule.onNodeWithTag("profile_avatar_2").performScrollTo().performClick()
        composeRule.onNodeWithTag("profile_rename_confirm_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("profile_rename_confirm_no").performClick()
        assertEquals("سحر", latestName)
    }

    // --- 6. Audio Mute Sync Without Overwriting Music Preference ---

    @Test
    fun audioManager_muteDoesNotOverwriteMusicEnabledPreference() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val audio = AudioManager(app)
        try {
            audio.musicEnabled = false
            audio.soundEnabled = false
            audio.soundEnabled = true
            assertFalse(audio.musicEnabled)

            audio.musicEnabled = true
            audio.soundEnabled = false
            assertTrue(audio.musicEnabled)
            audio.soundEnabled = true
            assertTrue(audio.musicEnabled)
        } finally {
            audio.release()
        }
    }

    // --- 7. Main Menu Web Version Button & Exact Dialog Text ---

    @Test
    fun mainMenu_showsWebVersionButton_andRemovesDifficultyChip() {
        var webClicked = false
        composeRule.setContent {
            HokmProTheme {
                MainMenuScreen(
                    settings = AppSettings(),
                    gamesWon = 5,
                    savedSnapshot = null,
                    onStartSinglePlayer = {},
                    onContinueSavedGame = {},
                    onOpenBluetooth = {},
                    onOpenWebVersion = { webClicked = true },
                    onOpenProfile = {},
                    onOpenSettings = {},
                    onOpenAbout = {}
                )
            }
        }
        composeRule.onNodeWithTag("menu_web_version_button").assertIsDisplayed().performClick()
        assertTrue(webClicked)
        composeRule.onNodeWithTag("menu_difficulty_chip").assertDoesNotExist()
    }

    @Test
    fun webVersionDialog_displaysExactRequiredPersianText() {
        composeRule.setContent {
            HokmProTheme {
                WebVersionDialog(onDismiss = {})
            }
        }
        composeRule.onNodeWithText("نسخه وب HOKM ROYALE در حال توسعه است.").assertIsDisplayed()
        composeRule.onNodeWithText("به‌زودی می‌توانید بدون نصب بازی و از طریق مرورگر، با دوستان خود بازی کنید.").assertIsDisplayed()
    }

    // --- 8. Rules & Settings Special Modes UI ---

    @Test
    fun rulesAndSettings_showSpecialModesProperly() {
        composeRule.setContent {
            HokmProTheme {
                RulesScreen(onBack = {})
            }
        }
        composeRule.onNodeWithTag("rules_section_special_modes").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("بلوتوثی چندنفره (۲ تا ۴ بازیکن)").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun settingsScreen_specialModeSwitchesDefaultToOff() {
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
        composeRule.onNodeWithTag("settings_section_gameplay").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_enable_ners_switch").performScrollTo().assertIsOff()
        composeRule.onNodeWithTag("settings_enable_ace_ners_switch").performScrollTo().assertIsOff()
        composeRule.onNodeWithTag("settings_enable_sers_switch").performScrollTo().assertIsOff()

        // Collapse again cleanly
        composeRule.onNodeWithTag("settings_section_gameplay").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_enable_ners_switch").assertDoesNotExist()
    }
}
