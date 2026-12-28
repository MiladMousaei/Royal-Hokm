package com.example

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.core.view.WindowCompat
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.hokm.ui.AppScreen
import com.example.hokm.ui.DoubleBackExitTracker
import com.example.hokm.ui.HokmViewModel
import com.example.ui.theme.CardBackTheme
import com.example.ui.theme.EmeraldSurfaceElevated
import com.example.ui.theme.GoldHighlight
import com.example.ui.theme.RoyalGold
import kotlinx.coroutines.launch
import com.example.hokm.ui.components.DifficultyPickerDialog
import com.example.hokm.ui.components.InGamePauseDialog
import com.example.hokm.ui.components.LastTrickDialog
import com.example.hokm.ui.components.WebVersionDialog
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
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }
        setContent {
            val settings by viewModel.settingsState.collectAsStateWithLifecycle()
            HokmProTheme(
                tableTheme = TableTheme.fromName(settings.tableThemeId),
                cardTheme = CardTheme.fromName(settings.cardThemeId),
                cardBackTheme = CardBackTheme.fromName(settings.cardBackThemeId)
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
    val btPermissionDenied by viewModel.btPermissionDeniedState.collectAsStateWithLifecycle()
    val btEnabled by viewModel.btEnabledState.collectAsStateWithLifecycle()
    val btDevices by viewModel.btDiscoveredDevicesState.collectAsStateWithLifecycle()
    val btDiscoveredRooms by viewModel.btDiscoveredRoomsState.collectAsStateWithLifecycle()
    val btIsProbingRooms by viewModel.btIsProbingRoomsState.collectAsStateWithLifecycle()
    val btDiscoveredDeviceCount by viewModel.btDiscoveredDeviceCountState.collectAsStateWithLifecycle()
    val btIsDiscoverable by viewModel.btIsDiscoverableState.collectAsStateWithLifecycle()
    val btDiscoverableRejected by viewModel.btDiscoverableRejectedState.collectAsStateWithLifecycle()
    val btIsBleAdvertising by viewModel.btIsBleAdvertisingState.collectAsStateWithLifecycle()
    val btBleStatusMessage by viewModel.btBleStatusMessageState.collectAsStateWithLifecycle()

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

    val activity = LocalActivity.current
    val snackbarHostState = remember { SnackbarHostState() }
    val exitScope = rememberCoroutineScope()
    val doubleBackTracker = remember { DoubleBackExitTracker() }

    val hasOpenOverlay = uiState.showDifficultySheet ||
        uiState.showWebVersionDialog ||
        uiState.showInGameMenu ||
        uiState.showLastTrickDialog ||
        uiState.showLeaveRoomConfirm

    val isOnMainMenuRoot = uiState.currentScreen == AppScreen.MENU && !hasOpenOverlay

    LaunchedEffect(uiState.currentScreen) {
        viewModel.updateMusicScreen(uiState.currentScreen)
    }

    // Reset exit timer whenever the user leaves the Main Menu root
    LaunchedEffect(isOnMainMenuRoot) {
        if (!isOnMainMenuRoot) {
            doubleBackTracker.reset()
            snackbarHostState.currentSnackbarData?.dismiss()
        }
    }

    val shouldHandleSubScreenBack = (uiState.currentScreen != AppScreen.MENU && uiState.currentScreen != AppScreen.SPLASH) ||
        hasOpenOverlay

    BackHandler(enabled = shouldHandleSubScreenBack) {
        if (uiState.currentScreen == AppScreen.GAME &&
            !uiState.showInGameMenu &&
            !uiState.showLastTrickDialog
        ) {
            viewModel.toggleInGameMenu(true)
        } else {
            viewModel.navigateBack()
        }
    }

    // Double-back-to-exit strictly on the Main Menu root screen
    BackHandler(enabled = isOnMainMenuRoot) {
        when (doubleBackTracker.onBackPressed()) {
            DoubleBackExitTracker.BackExitAction.SHOW_WARNING -> {
                exitScope.launch {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar(
                        message = DoubleBackExitTracker.EXIT_WARNING_MESSAGE,
                        duration = SnackbarDuration.Short
                    )
                }
            }
            DoubleBackExitTracker.BackExitAction.EXIT_APP -> {
                snackbarHostState.currentSnackbarData?.dismiss()
                if (!uiState.isBluetoothMatch) {
                    viewModel.btManager.disconnectAndReset()
                }
                activity?.finish()
            }
        }
    }

    val rootFeltEdge = TableTheme.fromName(settings.tableThemeId).feltEdge
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(rootFeltEdge)
    ) {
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
                onOpenRules = { viewModel.navigateTo(AppScreen.RULES) },
                onPickDifficulty = { viewModel.toggleDifficultySheet(true) },
                onOpenWebVersion = { viewModel.toggleWebVersionDialog(true) },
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
                isBluetoothEnabled = btEnabled,
                permissionErrorMessage = btPermissionDenied,
                isDiscoverable = btIsDiscoverable,
                discoverableRejected = btDiscoverableRejected,
                isBleAdvertising = btIsBleAdvertising,
                bleStatusMessage = btBleStatusMessage,
                discoveredDeviceCount = btDiscoveredDeviceCount,
                discoveredDevices = btDevices,
                discoveredRooms = btDiscoveredRooms,
                isProbingRooms = btIsProbingRooms,
                targetHands = uiState.btRoomTargetHands,
                isMatchStarted = uiState.isBluetoothMatch,
                showLeaveRoomConfirm = uiState.showLeaveRoomConfirm,
                remoteAvatarBitmaps = uiState.btRemoteAvatarBitmaps,
                playerName = settings.playerName,
                playerAvatarId = settings.avatarId,
                playerCustomAvatarPath = settings.customAvatarPath,
                onSelectRoomMode = viewModel::selectBtRoomMode,
                onRoomNameChanged = viewModel::updateBtRoomName,
                onSelectTargetHands = viewModel::selectBtTargetHands,
                onSelectHost = viewModel::selectBtRoleHost,
                onSelectGuest = viewModel::selectBtRoleGuest,
                onSelectDifficulty = viewModel::updateDifficulty,
                onConnectDevice = viewModel::connectToBtDevice,
                onConnectRoom = viewModel::connectToBtRoom,
                onStartMatchAsHost = viewModel::startBluetoothMatchAsHost,
                onRetryConnect = viewModel::retryBluetoothReconnect,
                onHostDiscoverableResult = viewModel::onHostDiscoverableResult,
                onCheckBluetoothEnabled = { viewModel.btManager.isBluetoothEnabled() },
                onRefreshBluetoothState = viewModel::refreshBluetoothState,
                onPermissionDenied = viewModel::onBluetoothPermissionsDenied,
                onRequestLeaveRoom = { viewModel.toggleLeaveRoomConfirm(true) },
                onDismissLeaveRoom = { viewModel.toggleLeaveRoomConfirm(false) },
                onConfirmLeaveRoom = { viewModel.leaveBluetoothSession(returnToLobby = true, permanent = true) },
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
                onSelectPlayMode = viewModel::onSelectPlayMode,
                onToggleMute = viewModel::toggleSound,
                onOpenPauseMenu = { viewModel.toggleInGameMenu(true) },
                onOpenLastTrick = { viewModel.toggleLastTrickDialog(true) },
                onStartNextHand = viewModel::onStartNextHand,
                onPlayAgain = { viewModel.startNewGame() },
                onBackToMenu = {
                    if (uiState.isBluetoothMatch) viewModel.leaveBluetoothSession(returnToLobby = false, permanent = true)
                    else viewModel.navigateTo(AppScreen.MENU)
                },
                onRetryReconnect = viewModel::retryBluetoothReconnect,
                trumpCutEffectEnabled = settings.trumpCutEffectEnabled,
                hapticFeedbackEnabled = settings.hapticFeedbackEnabled,
                animationIntensity = settings.animationIntensity,
                reducedMotion = settings.reducedMotionEnabled,
                onToggleReactionPicker = viewModel::toggleReactionPicker,
                onSelectReaction = viewModel::sendReaction,
                onDismissLeaveRoom = { viewModel.toggleLeaveRoomConfirm(false) },
                onConfirmLeaveRoom = { viewModel.leaveBluetoothSession(returnToLobby = false, permanent = true) }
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
                onCardBackThemeChange = viewModel::updateCardBackTheme,
                onResetCardBackDefault = viewModel::resetCardBackDefault,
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
                onToggleEnableNers = viewModel::toggleEnableNers,
                onToggleEnableAceNers = viewModel::toggleEnableAceNers,
                onToggleEnableSers = viewModel::toggleEnableSers,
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

    if (uiState.showWebVersionDialog) {
        WebVersionDialog(
            onDismiss = { viewModel.toggleWebVersionDialog(false) }
        )
    }

    if (uiState.showInGameMenu) {
        InGamePauseDialog(
            onResume = { viewModel.toggleInGameMenu(false) },
            onNewGame = { viewModel.startNewGame() },
            onSettings = { viewModel.navigateTo(AppScreen.SETTINGS) },
            onMainMenu = {
                if (uiState.isBluetoothMatch) {
                    viewModel.leaveBluetoothSession(returnToLobby = false, permanent = false)
                } else {
                    viewModel.navigateTo(AppScreen.MENU)
                }
            },
            isBluetoothMatch = uiState.isBluetoothMatch,
            onLeaveRoom = {
                viewModel.toggleInGameMenu(false)
                viewModel.toggleLeaveRoomConfirm(true)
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

    // Royal green & gold Snackbar for double-back-to-exit warning
    SnackbarHost(
        hostState = snackbarHostState,
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 84.dp)
            .testTag("exit_snackbar_host")
    ) { data ->
        Snackbar(
            shape = RoundedCornerShape(16.dp),
            containerColor = EmeraldSurfaceElevated,
            contentColor = GoldHighlight,
            modifier = Modifier.border(
                width = 1.dp,
                color = RoyalGold.copy(alpha = 0.72f),
                shape = RoundedCornerShape(16.dp)
            )
        ) {
            androidx.compose.material3.Text(
                text = data.visuals.message,
                color = GoldHighlight,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.testTag("exit_snackbar_message")
            )
        }
    }
    }
}
