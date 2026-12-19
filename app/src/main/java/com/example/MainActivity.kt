package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.hokm.ui.AppScreen
import com.example.hokm.ui.HokmViewModel
import com.example.hokm.ui.components.DifficultyPickerDialog
import com.example.hokm.ui.components.InGamePauseDialog
import com.example.hokm.ui.components.LastTrickDialog
import com.example.hokm.ui.screens.AboutScreen
import com.example.hokm.ui.screens.BluetoothLobbyScreen
import com.example.hokm.ui.screens.GameTableScreen
import com.example.hokm.ui.screens.MainMenuScreen
import com.example.hokm.ui.screens.ProfileScreen
import com.example.hokm.ui.screens.RulesScreen
import com.example.hokm.ui.screens.SettingsScreen
import com.example.hokm.ui.screens.SplashScreen
import com.example.hokm.ui.screens.StatsScreen
import com.example.ui.theme.CardTheme
import com.example.ui.theme.HokmProTheme
import com.example.ui.theme.TableTheme

class MainActivity : ComponentActivity() {
    private val viewModel: HokmViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb())
        )
        setContent {
            val settings by viewModel.settingsState.collectAsStateWithLifecycle()
            HokmProTheme(
                tableTheme = TableTheme.fromName(settings.tableThemeId),
                cardTheme = CardTheme.fromName(settings.cardThemeId)
            ) {
                HokmRoyaleApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
fun HokmRoyaleApp(viewModel: HokmViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.settingsState.collectAsStateWithLifecycle()
    val profile by viewModel.profileState.collectAsStateWithLifecycle()
    val savedSnapshot by viewModel.savedSnapshotState.collectAsStateWithLifecycle()
    val matchRecords by viewModel.matchRecordsState.collectAsStateWithLifecycle()
    val btStatus by viewModel.btStatusState.collectAsStateWithLifecycle()
    val btStatusDetail by viewModel.btStatusDetailState.collectAsStateWithLifecycle()
    val btDevices by viewModel.btDiscoveredDevicesState.collectAsStateWithLifecycle()

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> viewModel.onAppForeground()
                Lifecycle.Event.ON_PAUSE -> viewModel.onAppBackground()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val shouldHandleBack = (uiState.currentScreen != AppScreen.MENU && uiState.currentScreen != AppScreen.SPLASH) ||
        uiState.showDifficultySheet ||
        uiState.showInGameMenu ||
        uiState.showLastTrickDialog

    BackHandler(enabled = shouldHandleBack) {
        if (uiState.currentScreen == AppScreen.GAME &&
            !uiState.showInGameMenu &&
            !uiState.showLastTrickDialog
        ) {
            viewModel.toggleInGameMenu(true)
        } else {
            viewModel.navigateBack()
        }
    }

    when (uiState.currentScreen) {
        AppScreen.SPLASH -> {
            SplashScreen(onFinished = viewModel::onSplashFinished)
        }

        AppScreen.MENU -> {
            MainMenuScreen(
                settings = settings,
                gamesWon = profile.gamesWon,
                savedSnapshot = savedSnapshot,
                onStartSinglePlayer = { viewModel.startNewGame() },
                onContinueSavedGame = { viewModel.continueSavedGame() },
                onOpenBluetooth = { viewModel.openBluetoothLobby() },
                onPickDifficulty = { viewModel.toggleDifficultySheet(true) },
                onOpenProfile = { viewModel.navigateTo(AppScreen.PROFILE) },
                onOpenSettings = { viewModel.navigateTo(AppScreen.SETTINGS) },
                onOpenAbout = { viewModel.navigateTo(AppScreen.ABOUT) }
            )
        }

        AppScreen.PROFILE -> {
            ProfileScreen(
                playerName = settings.playerName,
                avatarId = settings.avatarId,
                customAvatarPath = settings.customAvatarPath,
                wins = profile.gamesWon,
                losses = profile.gamesLost,
                kots = profile.kotsWon,
                onNameChanged = viewModel::updatePlayerName,
                onSelectPresetAvatar = viewModel::updatePresetAvatar,
                onSaveCustomAvatarPath = viewModel::saveCustomAvatarPath,
                onRemoveCustomAvatar = viewModel::removeCustomAvatar,
                onOpenStats = { viewModel.navigateTo(AppScreen.STATS) },
                onBack = { viewModel.navigateBack() }
            )
        }

        AppScreen.BLUETOOTH_LOBBY -> {
            BluetoothLobbyScreen(
                role = uiState.btRole,
                roomMode = uiState.btRoomMode,
                roomName = uiState.btRoomName,
                roomState = uiState.btRoomState,
                status = btStatus,
                statusDetail = btStatusDetail,
                difficulty = settings.difficulty,
                isBluetoothSupported = viewModel.btManager.isBluetoothSupported(),
                isBluetoothEnabled = viewModel.btManager.isBluetoothEnabled(),
                discoveredDevices = btDevices,
                remoteAvatarBitmaps = uiState.btRemoteAvatarBitmaps,
                playerName = settings.playerName,
                playerAvatarId = settings.avatarId,
                playerCustomAvatarPath = settings.customAvatarPath,
                onSelectRoomMode = viewModel::selectBtRoomMode,
                onRoomNameChanged = viewModel::updateBtRoomName,
                onSelectHost = viewModel::selectBtRoleHost,
                onSelectGuest = viewModel::selectBtRoleGuest,
                onSelectDifficulty = viewModel::updateDifficulty,
                onConnectDevice = viewModel::connectToBtDevice,
                onStartMatchAsHost = viewModel::startBluetoothMatchAsHost,
                onRetryConnect = viewModel::retryBluetoothReconnect,
                onBack = { viewModel.navigateBack() }
            )
        }

        AppScreen.GAME -> {
            GameTableScreen(
                uiState = uiState,
                soundEnabled = settings.soundEnabled,
                singleTapPlay = settings.singleTapPlay,
                playerCustomAvatarPath = settings.customAvatarPath,
                animController = viewModel.animationController(),
                onCardTap = viewModel::onCardTapped,
                onCardSwipeUp = viewModel::onCardSwipedUp,
                onSelectHokm = viewModel::onSelectHokm,
                onToggleMute = viewModel::toggleSound,
                onOpenPauseMenu = { viewModel.toggleInGameMenu(true) },
                onOpenLastTrick = { viewModel.toggleLastTrickDialog(true) },
                onStartNextHand = viewModel::onStartNextHand,
                onPlayAgain = { viewModel.startNewGame() },
                onBackToMenu = {
                    if (uiState.isBluetoothMatch) viewModel.leaveBluetoothSession()
                    else viewModel.navigateTo(AppScreen.MENU)
                },
                onRetryReconnect = viewModel::retryBluetoothReconnect,
                trumpCutEffectEnabled = settings.trumpCutEffectEnabled,
                hapticFeedbackEnabled = settings.hapticFeedbackEnabled,
                animationIntensity = settings.animationIntensity,
                reducedMotion = settings.reducedMotionEnabled,
                onToggleReactionPicker = viewModel::toggleReactionPicker,
                onSelectReaction = viewModel::sendReaction
            )
        }

        AppScreen.SETTINGS -> {
            SettingsScreen(
                settings = settings,
                hasSavedGame = savedSnapshot != null,
                onDifficultyChange = viewModel::updateDifficulty,
                onTargetPointsChange = viewModel::updateTargetMatchPoints,
                onTableThemeChange = viewModel::updateTableTheme,
                onCardThemeChange = viewModel::updateCardTheme,
                onResetAppearanceDefaults = viewModel::resetAppearanceDefaults,
                onToggleSound = viewModel::toggleSound,
                onToggleMusic = viewModel::toggleMusic,
                onToggleSingleTap = viewModel::toggleSingleTapPlay,
                onAnimationSpeedChange = viewModel::updateAnimationSpeed,
                onToggleTrumpCutEffect = viewModel::toggleTrumpCutEffect,
                onToggleHapticFeedback = viewModel::toggleHapticFeedback,
                onToggleTrumpCutSound = viewModel::toggleTrumpCutSound,
                onAnimationIntensityChange = viewModel::updateAnimationIntensity,
                onToggleReducedMotion = viewModel::toggleReducedMotion,
                onClearSavedGame = viewModel::clearSavedGame,
                onOpenProfile = { viewModel.navigateTo(AppScreen.PROFILE) },
                onOpenRules = { viewModel.navigateTo(AppScreen.RULES) },
                onOpenStats = { viewModel.navigateTo(AppScreen.STATS) },
                onBack = { viewModel.navigateBack() }
            )
        }

        AppScreen.RULES -> RulesScreen(onBack = { viewModel.navigateBack() })

        AppScreen.STATS -> {
            StatsScreen(
                profile = profile,
                records = matchRecords,
                onResetStats = viewModel::resetAllStats,
                onBack = { viewModel.navigateBack() }
            )
        }

        AppScreen.ABOUT -> AboutScreen(onBack = { viewModel.navigateBack() })
    }

    if (uiState.showDifficultySheet) {
        DifficultyPickerDialog(
            currentDifficulty = settings.difficulty,
            onSelect = viewModel::updateDifficulty,
            onDismiss = { viewModel.toggleDifficultySheet(false) }
        )
    }

    if (uiState.showInGameMenu) {
        InGamePauseDialog(
            onResume = { viewModel.toggleInGameMenu(false) },
            onNewGame = { viewModel.startNewGame() },
            onSettings = { viewModel.navigateTo(AppScreen.SETTINGS) },
            onMainMenu = {
                if (uiState.isBluetoothMatch) viewModel.leaveBluetoothSession()
                else viewModel.navigateTo(AppScreen.MENU)
            }
        )
    }

    val currentGameState = uiState.gameState
    val lastTrick = currentGameState?.lastCompletedTrick
    if (uiState.showLastTrickDialog && currentGameState != null && lastTrick != null) {
        LastTrickDialog(
            trick = lastTrick,
            state = currentGameState,
            onDismiss = { viewModel.toggleLastTrickDialog(false) }
        )
    }
}
