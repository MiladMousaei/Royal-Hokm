package com.example.hokm.ui

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.hokm.audio.AudioManager
import com.example.hokm.bluetooth.BluetoothClassicManager
import com.example.hokm.bluetooth.BtClientEvent
import com.example.hokm.bluetooth.BtConnectionStatus
import com.example.hokm.bluetooth.BtMatchPairing
import com.example.hokm.bluetooth.BtMessageType
import com.example.hokm.bluetooth.BtEnvelope
import com.example.hokm.bluetooth.BtRoomMode
import com.example.hokm.bluetooth.BtRoomPlayer
import com.example.hokm.bluetooth.BtRoomState
import com.example.hokm.bluetooth.DiscoveredDeviceItem
import com.example.hokm.bluetooth.HostMoveValidator
import com.example.hokm.bluetooth.IncomingBtMessage
import com.example.hokm.bluetooth.PlayerReactionPayload
import com.example.hokm.bluetooth.ProjectedGameSnapshot
import com.example.hokm.bluetooth.ReconnectGraceTracker
import com.example.hokm.bluetooth.RoomInfoSnapshot
import java.util.UUID
import com.example.hokm.data.AppSettings
import com.example.hokm.data.AvatarStorageManager
import com.example.hokm.data.GameSnapshotEntity
import com.example.hokm.data.HokmDatabase
import com.example.hokm.data.HokmRepository
import com.example.hokm.data.MatchRecordEntity
import com.example.hokm.data.PlayerProfileEntity
import com.example.hokm.data.SettingsDataStore
import com.example.hokm.engine.ActiveReaction
import com.example.hokm.engine.AiDecisionEngine
import com.example.hokm.engine.Card
import com.example.hokm.engine.Difficulty
import com.example.hokm.engine.GameEngine
import com.example.hokm.engine.GameMode
import com.example.hokm.engine.GamePhase
import com.example.hokm.engine.GameState
import com.example.hokm.engine.HandResult
import com.example.hokm.engine.HokmPlayMode
import com.example.hokm.engine.MatchSummary
import com.example.hokm.engine.PlayerManager
import com.example.hokm.engine.PlayerSeat
import com.example.hokm.engine.ReactionCooldownTracker
import com.example.hokm.engine.ReactionType
import com.example.hokm.engine.RuleEngine
import com.example.hokm.engine.ScoreManager
import com.example.hokm.engine.SeatProfile
import com.example.hokm.engine.Suit
import com.example.hokm.engine.Team
import com.example.hokm.engine.TrumpCutDetector
import com.example.hokm.engine.TrumpCutEvent
import com.example.hokm.engine.TurnAutoPlaySelector
import com.example.hokm.engine.TurnTimerState
import com.example.ui.theme.CardBackTheme
import com.example.ui.theme.CardTheme
import com.example.ui.theme.TableTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.random.Random

enum class AppScreen {
    SPLASH,
    MENU,
    PROFILE,
    GAME,
    BLUETOOTH_LOBBY,
    SETTINGS,
    RULES,
    STATS,
    ABOUT
}

enum class BtLobbyRole {
    NONE,
    HOST,
    GUEST
}

data class HakemCeremonyEvent(
    val eventId: String,
    val hakemSeat: PlayerSeat,
    val hakemName: String,
    val handNumber: Int
)

data class HokmUiState(
    val currentScreen: AppScreen = AppScreen.SPLASH,
    val gameState: GameState? = null,
    val selectedCard: Card? = null,
    val isActionLocked: Boolean = false,
    val showLastTrickDialog: Boolean = false,
    val showDifficultySheet: Boolean = false,
    val showWebVersionDialog: Boolean = false,
    val showInGameMenu: Boolean = false,
    val showLeaveRoomConfirm: Boolean = false,
    val matchSummary: MatchSummary? = null,
    val hokmBannerSuit: Suit? = null,
    val activeHakemCeremony: HakemCeremonyEvent? = null,
    val trickWinnerFlashSeat: PlayerSeat? = null,
    val isSweepingTrick: Boolean = false,
    val transientToast: String? = null,
    // --- Bluetooth Classic Multiplayer State (2P+2AI and 4P Real) ---
    val isBluetoothMatch: Boolean = false,
    val btRole: BtLobbyRole = BtLobbyRole.NONE,
    val btRoomMode: BtRoomMode = BtRoomMode.TWO_PLAYER_AI,
    val btRoomName: String = "اتاق حکم رویال",
    val btActiveRoomId: String = "",
    val btRoomTargetHands: Int = BtRoomState.DEFAULT_HAND_COUNT,
    val btRoomState: BtRoomState? = null,
    val btRemoteAvatarBitmaps: Map<PlayerSeat, Bitmap> = emptyMap(),
    val btMySeat: PlayerSeat = PlayerSeat.SOUTH,
    val btHandCountsOverride: Map<PlayerSeat, Int>? = null,
    val btOnlineSeats: Set<PlayerSeat> = emptySet(),
    val btDisconnectedSeats: Map<PlayerSeat, Int> = emptyMap(),
    val btAiReplacedSeats: Set<PlayerSeat> = emptySet(),
    val btReconnectNotice: String? = null,
    val btPausedByDisconnect: Boolean = false,
    val btDisconnectMessage: String? = null,
    // --- Advanced Gameplay Effects State (Reactions & Trump Cut) ---
    val showReactionPicker: Boolean = false,
    val reactionCooldownRemainingMs: Long = 0L,
    val activeReactions: Map<PlayerSeat, ActiveReaction> = emptyMap(),
    val activeTrumpCutEvent: TrumpCutEvent? = null,
    // --- 40-Second Player Turn Timer ---
    val turnTimer: TurnTimerState = TurnTimerState()
)

class HokmViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val database = HokmDatabase.getInstance(application)
    private val repository = HokmRepository(database.hokmDao())
    val settingsStore = SettingsDataStore(application)
    private val engine = GameEngine()
    private val aiEngine = AiDecisionEngine()
    val audioManager = AudioManager(application)
    val btManager = BluetoothClassicManager(application)

    val settingsState: StateFlow<AppSettings> = settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    val profileState: StateFlow<PlayerProfileEntity> = repository.profileFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, PlayerProfileEntity())

    val savedSnapshotState: StateFlow<GameSnapshotEntity?> = repository.savedSnapshotFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val matchRecordsState: StateFlow<List<MatchRecordEntity>> = repository.matchRecordsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val btStatusState: StateFlow<BtConnectionStatus> = btManager.status
    val btStatusDetailState: StateFlow<String> = btManager.statusDetail
    val btPermissionDeniedState: StateFlow<String?> = btManager.permissionDeniedMessage
    val btEnabledState: StateFlow<Boolean> = btManager.isBluetoothEnabledState
    val btDiscoveredDevicesState: StateFlow<List<DiscoveredDeviceItem>> = btManager.discoveredDevices
    val btDiscoveredRoomsState: StateFlow<List<RoomInfoSnapshot>> = btManager.discoveredRooms
    val btIsProbingRoomsState: StateFlow<Boolean> = btManager.isProbingRooms
    val btDiscoveredDeviceCountState: StateFlow<Int> = btManager.discoveredDeviceCount
    val btIsDiscoverableState: StateFlow<Boolean> = btManager.isDiscoverable
    val btDiscoverableRejectedState: StateFlow<Boolean> = btManager.discoverableRejected
    val btIsBleSupportedState: StateFlow<Boolean> = btManager.isBleSupported
    val btIsBleAdvertisingState: StateFlow<Boolean> = btManager.isBleAdvertising
    val btBleStatusMessageState: StateFlow<String?> = btManager.bleStatusMessage
    val btPeerNameState: StateFlow<String?> = btManager.peerDeviceName

    private val myPlayerId: String = loadOrCreatePlayerId(application)

    private val _uiState = MutableStateFlow(HokmUiState())
    val uiState: StateFlow<HokmUiState> = _uiState.asStateFlow()

    // Authoritative Host-side client <-> seat bindings (never trusted from remote payload)
    private val btClientToSeat = mutableMapOf<String, PlayerSeat>()
    private val btSeatToClient = mutableMapOf<PlayerSeat, String>()
    private val btSeatMeta = mutableMapOf<PlayerSeat, BtRoomPlayer>()
    private val reconnectTracker = ReconnectGraceTracker()
    private val btSeatGraceJobs = mutableMapOf<PlayerSeat, Job>()
    private var btReconnectNoticeClearJob: Job? = null
    private var lastReconnectRoomId: String = ""
    private var lastReconnectExpiresAtElapsedMs: Long = 0L

    private var flowJob: Job? = null
    private var bannerJob: Job? = null
    private var hakemCeremonyJob: Job? = null
    private var toastJob: Job? = null
    private var trumpCutJob: Job? = null
    private var cooldownTickJob: Job? = null
    private var turnTimerJob: Job? = null
    private var turnTimerToken: Long = 0L
    private var pausedTurnSeat: PlayerSeat? = null
    private var pausedTurnRemainingMs: Long = 0L
    private val reactionClearJobs = mutableMapOf<PlayerSeat, Job>()
    private var matchRecordedForCurrentGame = false

    // Reaction anti-spam & cross-sync effect deduplication
    private val reactionCooldownTracker = ReactionCooldownTracker()
    private val seenTrumpCutEventIds = LinkedHashSet<String>()
    private val seenHandResultEventIds = LinkedHashSet<String>()
    private val seenHakemEventIds = LinkedHashSet<String>()
    private var lastHostTrumpCutEvent: TrumpCutEvent? = null
    private var lastHostHakemEventId: String? = null

    private fun loadOrCreatePlayerId(app: Application): String {
        val prefs = app.getSharedPreferences("hokm_bt_identity", Context.MODE_PRIVATE)
        val existing = prefs.getString("player_id", null)?.takeIf { it.isNotBlank() }
        if (existing != null) return existing
        val created = UUID.randomUUID().toString()
        prefs.edit().putString("player_id", created).apply()
        return created
    }

    init {
        viewModelScope.launch {
            settingsStore.settingsFlow.collect { settings ->
                audioManager.soundEnabled = settings.soundEnabled
                audioManager.trumpCutSoundEnabled = settings.trumpCutSoundEnabled
                audioManager.musicEnabled = settings.musicEnabled
            }
        }
        observeBluetoothEvents()
    }

    private fun observeBluetoothEvents() {
        // Guest connection state changes
        viewModelScope.launch {
            btManager.status.collect { status ->
                val ui = _uiState.value
                when (status) {
                    BtConnectionStatus.CONNECTED -> {
                        if (ui.btRole == BtLobbyRole.GUEST) {
                            val settings = settingsState.value
                            val avatarB64 = withContext(Dispatchers.IO) {
                                AvatarStorageManager.encodeFileToBtBase64(settings.customAvatarPath)
                            }
                            val payload = mutableMapOf(
                                "name" to settings.playerName,
                                "avatarId" to settings.avatarId.toString(),
                                "playerId" to myPlayerId,
                                "roomId" to ui.btActiveRoomId
                            )
                            if (!avatarB64.isNullOrBlank()) payload["avatarB64"] = avatarB64
                            val reconnectTarget = activeGuestReconnectRoomId()
                            val shouldSendReconnect = ui.isBluetoothMatch ||
                                (ui.btActiveRoomId.isNotBlank() && ui.btActiveRoomId == reconnectTarget)
                            btManager.send(
                                type = if (shouldSendReconnect) BtMessageType.RECONNECT else BtMessageType.JOIN_GAME,
                                payload = payload
                            )
                        }
                    }
                    BtConnectionStatus.DISCONNECTED -> {
                        if (ui.btRole == BtLobbyRole.GUEST && ui.isBluetoothMatch && ui.currentScreen == AppScreen.GAME) {
                            rememberGuestReconnectWindow(ui.btActiveRoomId)
                            flowJob?.cancel()
                            stopTurnTimer()
                            _uiState.update {
                                it.copy(
                                    btPausedByDisconnect = true,
                                    isActionLocked = true,
                                    btDisconnectMessage = "ارتباط با میزبان قطع شد. برای بازگشت به همان جایگاه ظرف ۳۰ ثانیه دوباره متصل شوید."
                                )
                            }
                            showToast("ارتباط با میزبان قطع شد")
                        }
                    }
                    else -> Unit
                }
            }
        }

        // Host per-client connect / disconnect events (supports 1 remote in 2P+2AI, up to 3 in 4P)
        viewModelScope.launch {
            btManager.clientEvents.collect { event ->
                val ui = _uiState.value
                if (ui.btRole != BtLobbyRole.HOST) return@collect
                when (event) {
                    is BtClientEvent.Connected -> {
                        // Seat binding happens on JOIN_GAME / RECONNECT frame carrying unique playerId & profile
                    }
                    is BtClientEvent.Disconnected -> {
                        val seat = btClientToSeat.remove(event.clientId)
                        if (seat != null) {
                            handleHostPlayerDisconnected(seat, fallbackName = event.deviceName)
                        }
                    }
                }
            }
        }

        viewModelScope.launch {
            btManager.incomingMessages.collect { incoming ->
                handleIncomingBtMessage(incoming)
            }
        }
    }

    private fun handleIncomingBtMessage(incoming: IncomingBtMessage) {
        val ui = _uiState.value
        val env = incoming.envelope
        val clientId = incoming.clientId

        when (env.type) {
            BtMessageType.ROOM_STATE -> {
                if (ui.btRole == BtLobbyRole.GUEST) {
                    val room = BtRoomState.fromPayload(env.payload) ?: return
                    _uiState.update {
                        it.copy(
                            btRoomMode = room.roomMode,
                            btRoomName = room.roomName,
                            btActiveRoomId = room.roomId.ifBlank { it.btActiveRoomId },
                            btRoomTargetHands = room.targetMatchPoints,
                            btRoomState = room
                        )
                    }
                }
            }

            BtMessageType.CREATE_GAME -> {
                val hostName = env.payload["name"] ?: "میزبان"
                val hostAvatarId = env.payload["avatarId"]?.toIntOrNull() ?: 0
                val hostBmp = AvatarStorageManager.decodeBtBase64(env.payload["avatarB64"])
                val assignedSeat = env.payload["assignedSeat"]?.let {
                    runCatching { PlayerSeat.valueOf(it) }.getOrNull()
                }
                val mode = env.payload["roomMode"]?.let {
                    runCatching { BtRoomMode.valueOf(it) }.getOrNull()
                }
                val roomId = env.payload["roomId"].orEmpty()
                val targetHands = env.payload["targetHands"]?.toIntOrNull()
                    ?.takeIf { it in BtRoomState.VALID_HAND_COUNTS }
                _uiState.update { current ->
                    val updatedBmps = current.btRemoteAvatarBitmaps.toMutableMap()
                    if (hostBmp != null) updatedBmps[PlayerSeat.SOUTH] = hostBmp
                    current.copy(
                        btMySeat = assignedSeat ?: current.btMySeat,
                        btRoomMode = mode ?: current.btRoomMode,
                        btActiveRoomId = roomId.ifBlank { current.btActiveRoomId },
                        btRoomTargetHands = targetHands ?: current.btRoomTargetHands,
                        btRemoteAvatarBitmaps = updatedBmps
                    )
                }
            }

            BtMessageType.JOIN_GAME -> {
                if (ui.btRole != BtLobbyRole.HOST) return
                val guestName = env.payload["name"]?.takeIf { it.isNotBlank() } ?: "بازیکن بلوتوثی"
                val guestAvatar = (env.payload["avatarId"]?.toIntOrNull() ?: 1).coerceIn(0, PlayerManager.avatarOptions.lastIndex)
                val guestPlayerId = env.payload["playerId"].orEmpty().ifBlank { clientId }
                val guestBmp = AvatarStorageManager.decodeBtBase64(env.payload["avatarB64"])

                // If the match is already running, route returning players directly through RECONNECT
                // so they reclaim their exact seat instead of creating duplicates or being blocked.
                if (ui.isBluetoothMatch && ui.gameState != null) {
                    val existingSeat = findReconnectSeat(clientId, guestPlayerId, ui.btRoomMode)
                    if (existingSeat != null) {
                        handleHostReconnect(clientId, env, ui)
                    } else {
                        btManager.sendTo(clientId, BtMessageType.ERROR_REJECT, mapOf("reason" to "این بازی قبلاً شروع شده است"))
                    }
                    return
                }

                val seat = assignOrFindSeatForClient(clientId, guestPlayerId, ui.btRoomMode) ?: run {
                    btManager.sendTo(clientId, BtMessageType.ERROR_REJECT, mapOf("reason" to "ظرفیت اتاق تکمیل است"))
                    return
                }
                if (ui.isBluetoothMatch && reconnectTracker.isTakenOverByAi(seat)) {
                    btManager.sendTo(
                        clientId,
                        BtMessageType.ERROR_REJECT,
                        mapOf("reason" to ReconnectGraceTracker.NOTICE_AI_REPLACED_PERSIAN)
                    )
                    return
                }

                btSeatMeta[seat] = BtRoomPlayer(
                    seat = seat,
                    name = guestName,
                    avatarId = guestAvatar,
                    connected = true,
                    isHost = false,
                    isAi = false,
                    clientId = clientId,
                    playerId = guestPlayerId
                )

                _uiState.update { current ->
                    val updatedBmps = current.btRemoteAvatarBitmaps.toMutableMap()
                    if (guestBmp != null) updatedBmps[seat] = guestBmp
                    current.copy(
                        btRemoteAvatarBitmaps = updatedBmps,
                        btOnlineSeats = activeOnlineSeats()
                    )
                }

                val settings = settingsState.value
                viewModelScope.launch {
                    val hostAvatarB64 = withContext(Dispatchers.IO) {
                        AvatarStorageManager.encodeFileToBtBase64(settings.customAvatarPath)
                    }
                    val curUi = _uiState.value
                    val reply = mutableMapOf(
                        "name" to settings.playerName,
                        "avatarId" to settings.avatarId.toString(),
                        "assignedSeat" to seat.name,
                        "roomMode" to curUi.btRoomMode.name,
                        "roomId" to curUi.btActiveRoomId,
                        "targetHands" to curUi.btRoomTargetHands.toString(),
                        "pairing" to BtMatchPairing.COMPETITIVE.name
                    )
                    if (!hostAvatarB64.isNullOrBlank()) reply["avatarB64"] = hostAvatarB64
                    btManager.sendTo(clientId, BtMessageType.CREATE_GAME, reply)
                    rebuildAndBroadcastRoomState()
                }
            }

            BtMessageType.GAME_READY -> {
                if (ui.btRole == BtLobbyRole.HOST) {
                    rebuildAndBroadcastRoomState()
                }
            }

            BtMessageType.START_GAME -> {
                if (ui.btRole == BtLobbyRole.GUEST) {
                    val assignedSeat = env.payload["assignedSeat"]?.let {
                        runCatching { PlayerSeat.valueOf(it) }.getOrNull()
                    }
                    val roomId = env.payload["roomId"].orEmpty()
                    val targetHands = env.payload["targetHands"]?.toIntOrNull()
                        ?.takeIf { it in BtRoomState.VALID_HAND_COUNTS }
                    btManager.markInGame()
                    clearGuestReconnectWindow()
                    resetTransientEffectState()
                    _uiState.update {
                        it.copy(
                            isBluetoothMatch = true,
                            btMySeat = assignedSeat ?: it.btMySeat,
                            btActiveRoomId = roomId.ifBlank { it.btActiveRoomId },
                            btRoomTargetHands = targetHands ?: it.btRoomTargetHands,
                            btPausedByDisconnect = false,
                            btDisconnectMessage = null,
                            btDisconnectedSeats = emptyMap(),
                            btAiReplacedSeats = emptySet(),
                            btReconnectNotice = null,
                            showLeaveRoomConfirm = false,
                            currentScreen = AppScreen.GAME,
                            matchSummary = null
                        )
                    }
                }
            }

            BtMessageType.GAME_STATE_SYNC -> {
                if (ui.btRole == BtLobbyRole.GUEST) {
                    val projected = ProjectedGameSnapshot.fromPayload(env.payload) ?: return
                    applyGuestProjection(projected)
                }
            }

            BtMessageType.CHOOSE_HOKM -> {
                if (ui.btRole == BtLobbyRole.HOST && ui.isBluetoothMatch) {
                    val state = ui.gameState ?: return
                    val senderSeat = btClientToSeat[clientId] ?: run {
                        btManager.sendTo(clientId, BtMessageType.ERROR_REJECT, mapOf("reason" to "نشست نامعتبر است"))
                        return
                    }
                    if (reconnectTracker.isTakenOverByAi(senderSeat)) {
                        btManager.sendTo(clientId, BtMessageType.ERROR_REJECT, mapOf("reason" to ReconnectGraceTracker.NOTICE_AI_REPLACED_PERSIAN))
                        return
                    }
                    if (!HostMoveValidator.validateGuestHokmChoice(state, senderSeat)) {
                        btManager.sendTo(clientId, BtMessageType.ERROR_REJECT, mapOf("reason" to "انتخاب حکم در این نوبت مجاز نیست"))
                        return
                    }
                    val playMode = HokmPlayMode.fromName(env.payload["playMode"])
                    val suit = env.payload["suit"]?.takeIf { it.isNotBlank() }?.let {
                        runCatching { Suit.valueOf(it) }.getOrNull()
                    }
                    if (!HostMoveValidator.validateGuestPlayMode(state, senderSeat, playMode, suit)) {
                        btManager.sendTo(clientId, BtMessageType.ERROR_REJECT, mapOf("reason" to "حالت بازی انتخاب‌شده مجاز نیست"))
                        return
                    }
                    audioManager.playHokmSelected()
                    val next = engine.selectPlayMode(state, playMode, suit)
                    _uiState.update { it.copy(gameState = next) }
                    if (!playMode.isNoTrump && suit != null) {
                        flashHokmBanner(suit)
                    } else {
                        showToast("حالت بازی: ${playMode.persianName}")
                    }
                    persistGame(next)
                    syncHostStateToAllGuests(next)
                    advanceGameFlow()
                }
            }

            BtMessageType.CARD_PLAYED -> {
                if (ui.btRole == BtLobbyRole.HOST && ui.isBluetoothMatch) {
                    val state = ui.gameState ?: return
                    val senderSeat = btClientToSeat[clientId] ?: run {
                        btManager.sendTo(clientId, BtMessageType.ERROR_REJECT, mapOf("reason" to "نشست نامعتبر است"))
                        return
                    }
                    if (reconnectTracker.isTakenOverByAi(senderSeat)) {
                        btManager.sendTo(clientId, BtMessageType.ERROR_REJECT, mapOf("reason" to ReconnectGraceTracker.NOTICE_AI_REPLACED_PERSIAN))
                        return
                    }
                    val card = runCatching { Card.fromId(env.payload.getValue("card")) }.getOrNull() ?: return
                    if (!HostMoveValidator.validateGuestCardPlay(state, senderSeat, card)) {
                        btManager.sendTo(clientId, BtMessageType.ERROR_REJECT, mapOf("reason" to "حرکت غیرمجاز توسط میزبان رد شد"))
                        return
                    }
                    stopTurnTimer()
                    val hokm = state.hokmSuit
                    val cutEvent = if (!state.playMode.isNoTrump && hokm != null) {
                        TrumpCutDetector.detectTrumpCut(
                            trickBeforePlay = state.currentTrick,
                            playedCard = card,
                            seat = senderSeat,
                            hokmSuit = hokm,
                            eventId = TrumpCutDetector.buildEventId(
                                handNumber = state.handNumber,
                                trickNumber = state.completedTricks.size + 1,
                                seat = senderSeat,
                                card = card
                            )
                        )
                    } else null
                    val next = engine.playCard(state, senderSeat, card) ?: return
                    if (cutEvent != null) {
                        lastHostTrumpCutEvent = cutEvent
                        triggerTrumpCutEffect(cutEvent)
                    } else {
                        audioManager.playCardPlace()
                    }
                    _uiState.update { it.copy(gameState = next, isActionLocked = true) }
                    persistGame(next)
                    btManager.broadcast(BtMessageType.TURN_CHANGED, mapOf("turn" to next.currentTurn.name))
                    syncHostStateToAllGuests(next, cutEvent ?: lastHostTrumpCutEvent)
                    advanceGameFlow()
                }
            }

            BtMessageType.RECONNECT -> {
                if (ui.btRole == BtLobbyRole.HOST && ui.isBluetoothMatch && ui.gameState != null) {
                    handleHostReconnect(clientId, env, ui)
                }
            }

            BtMessageType.ROUND_FINISHED -> {
                if (ui.btRole == BtLobbyRole.GUEST) {
                    val winner = runCatching { Team.valueOf(env.payload["winnerTeam"].orEmpty()) }.getOrNull()
                    val myTeam = _uiState.value.btMySeat.team
                    if (winner != null) audioManager.playRoundComplete(winner == myTeam)
                }
            }

            BtMessageType.GAME_FINISHED -> {
                if (ui.btRole == BtLobbyRole.GUEST) {
                    val state = _uiState.value.gameState ?: return
                    val summary = ScoreManager.buildMatchSummary(
                        teamAScore = state.scoreTeamA,
                        teamBScore = state.scoreTeamB,
                        handHistory = state.handHistory,
                        matchStartTimeMillis = state.matchStartTimeMillis
                    )
                    _uiState.update { it.copy(matchSummary = summary, isActionLocked = false) }
                }
            }

            BtMessageType.SCORE_UPDATED -> Unit

            BtMessageType.TURN_CHANGED -> {
                if (ui.btRole == BtLobbyRole.GUEST) {
                    audioManager.playCardPlace()
                }
            }

            BtMessageType.ERROR_REJECT -> {
                val reason = env.payload["reason"] ?: "حرکت توسط میزبان رد شد"
                if (reason == ReconnectGraceTracker.NOTICE_AI_REPLACED_PERSIAN) {
                    clearGuestReconnectWindow()
                }
                showToast(reason)
                _uiState.update { it.copy(isActionLocked = false, selectedCard = null) }
            }

            BtMessageType.PLAYER_REACTION -> {
                val payload = PlayerReactionPayload.fromPayload(env.payload) ?: return
                val resolvedSeat = if (ui.btRole == BtLobbyRole.HOST) {
                    // Never trust a spoofed seat from a guest; bind strictly to transport clientId
                    btClientToSeat[clientId] ?: return
                } else {
                    payload.seat
                }
                val accepted = displayIncomingReaction(
                    senderKey = "bt_${resolvedSeat.name}",
                    seat = resolvedSeat,
                    playerId = payload.playerId,
                    reactionId = payload.reactionId,
                    eventId = payload.eventId,
                    timestampMs = System.currentTimeMillis()
                )
                if (accepted && ui.btRole == BtLobbyRole.HOST && ui.btRoomMode == BtRoomMode.FOUR_PLAYER_REAL) {
                    // Relay verified reaction to the other connected real players without mutating game state
                    val relay = PlayerReactionPayload(
                        playerId = payload.playerId,
                        seat = resolvedSeat,
                        reactionId = payload.reactionId,
                        timestamp = System.currentTimeMillis(),
                        eventId = payload.eventId
                    ).toPayload()
                    btSeatToClient.forEach { (seat, targetClientId) ->
                        if (targetClientId != clientId && seat != resolvedSeat) {
                            btManager.sendTo(targetClientId, BtMessageType.PLAYER_REACTION, relay)
                        }
                    }
                }
            }

            BtMessageType.LEAVE_ROOM -> {
                if (ui.btRole == BtLobbyRole.HOST) {
                    val seat = btClientToSeat.remove(clientId)
                    val isPermanent = env.payload["permanent"]?.toBoolean() ?: false
                    if (seat != null) {
                        if (ui.isBluetoothMatch && ui.currentScreen == AppScreen.GAME) {
                            if (isPermanent) {
                                btSeatToClient.remove(seat)
                                btSeatGraceJobs.remove(seat)?.cancel()
                                val leaverName = btSeatMeta[seat]?.name ?: seat.defaultName
                                performAiTakeoverForSeat(
                                    seat = seat,
                                    customNotice = "«$leaverName» از اتاق خارج شد؛ هوش مصنوعی جایگزین او شد."
                                )
                            } else {
                                handleHostPlayerDisconnected(seat, fallbackName = btSeatMeta[seat]?.name ?: "بازیکن")
                            }
                        } else {
                            btSeatToClient.remove(seat)
                            btSeatMeta.remove(seat)
                            rebuildAndBroadcastRoomState()
                            showToast("یک بازیکن از اتاق خارج شد")
                        }
                    }
                }
            }

            BtMessageType.ROOM_CLOSED -> {
                if (ui.btRole == BtLobbyRole.GUEST) {
                    val wasInMatch = ui.isBluetoothMatch && ui.currentScreen == AppScreen.GAME
                    clearGuestReconnectWindow()
                    flowJob?.cancel()
                    stopTurnTimer()
                    btManager.disconnectAndReset()
                    btClientToSeat.clear()
                    btSeatToClient.clear()
                    btSeatMeta.clear()
                    _uiState.update {
                        it.copy(
                            currentScreen = if (wasInMatch) AppScreen.MENU else AppScreen.BLUETOOTH_LOBBY,
                            isBluetoothMatch = false,
                            btRole = BtLobbyRole.NONE,
                            btRoomState = null,
                            btActiveRoomId = "",
                            btRemoteAvatarBitmaps = emptyMap(),
                            btHandCountsOverride = null,
                            btOnlineSeats = emptySet(),
                            btDisconnectedSeats = emptyMap(),
                            btAiReplacedSeats = emptySet(),
                            btReconnectNotice = null,
                            btPausedByDisconnect = false,
                            btDisconnectMessage = null,
                            showLeaveRoomConfirm = false,
                            showInGameMenu = false
                        )
                    }
                    showToast("میزبان اتاق را بست")
                }
            }

            BtMessageType.PLAYER_DISCONNECTED -> {
                if (ui.btRole == BtLobbyRole.GUEST) {
                    val seat = env.payload["seat"]?.let { runCatching { PlayerSeat.valueOf(it) }.getOrNull() }
                    val rem = env.payload["remainingSec"]?.toIntOrNull()?.coerceAtLeast(0) ?: 0
                    val notice = env.payload["notice"]?.takeIf { it.isNotBlank() }
                        ?: ReconnectGraceTracker.NOTICE_WAITING_PERSIAN
                    _uiState.update { cur ->
                        val updatedMap = if (seat != null && rem > 0) cur.btDisconnectedSeats + (seat to rem)
                        else if (seat != null) cur.btDisconnectedSeats - seat
                        else cur.btDisconnectedSeats
                        cur.copy(
                            btDisconnectedSeats = updatedMap,
                            btReconnectNotice = notice
                        )
                    }
                }
            }

            BtMessageType.PLAYER_RECONNECTED -> {
                if (ui.btRole == BtLobbyRole.GUEST) {
                    val seat = env.payload["seat"]?.let { runCatching { PlayerSeat.valueOf(it) }.getOrNull() }
                    val name = env.payload["name"].orEmpty()
                    if (seat == ui.btMySeat) {
                        clearGuestReconnectWindow()
                    }
                    _uiState.update { cur ->
                        val updatedMap = if (seat != null) cur.btDisconnectedSeats - seat else cur.btDisconnectedSeats
                        cur.copy(
                            btDisconnectedSeats = updatedMap,
                            btReconnectNotice = if (updatedMap.isEmpty()) null else cur.btReconnectNotice
                        )
                    }
                    if (name.isNotBlank()) showToast("«$name» دوباره متصل شد")
                }
            }

            BtMessageType.AI_REPLACED -> {
                if (ui.btRole == BtLobbyRole.GUEST) {
                    val seat = env.payload["seat"]?.let { runCatching { PlayerSeat.valueOf(it) }.getOrNull() }
                    if (seat == ui.btMySeat) {
                        clearGuestReconnectWindow()
                    }
                    val notice = env.payload["notice"]?.takeIf { it.isNotBlank() }
                        ?: ReconnectGraceTracker.NOTICE_AI_REPLACED_PERSIAN
                    _uiState.update { cur ->
                        val updatedDisc = if (seat != null) cur.btDisconnectedSeats - seat else cur.btDisconnectedSeats
                        val updatedAi = if (seat != null) cur.btAiReplacedSeats + seat else cur.btAiReplacedSeats
                        cur.copy(
                            btDisconnectedSeats = updatedDisc,
                            btAiReplacedSeats = updatedAi,
                            btReconnectNotice = notice
                        )
                    }
                    showTransientReconnectNotice(notice)
                }
            }

            BtMessageType.ROOM_INFO_REQUEST,
            BtMessageType.ROOM_INFO_RESPONSE,
            BtMessageType.HEARTBEAT -> Unit
        }
    }

    private fun rememberGuestReconnectWindow(
        roomId: String,
        nowElapsedMs: Long = SystemClock.elapsedRealtime()
    ) {
        if (roomId.isBlank()) return
        if (lastReconnectRoomId == roomId && nowElapsedMs < lastReconnectExpiresAtElapsedMs) return
        lastReconnectRoomId = roomId
        lastReconnectExpiresAtElapsedMs = nowElapsedMs + ReconnectGraceTracker.GRACE_DURATION_MS
    }

    private fun clearGuestReconnectWindow() {
        lastReconnectRoomId = ""
        lastReconnectExpiresAtElapsedMs = 0L
    }

    private fun activeGuestReconnectRoomId(
        nowElapsedMs: Long = SystemClock.elapsedRealtime()
    ): String? {
        if (lastReconnectRoomId.isBlank()) return null
        return if (nowElapsedMs < lastReconnectExpiresAtElapsedMs) {
            lastReconnectRoomId
        } else {
            clearGuestReconnectWindow()
            null
        }
    }

    private fun handleHostReconnect(clientId: String, env: BtEnvelope, ui: HokmUiState) {
        val state = ui.gameState ?: return
        val claimedRoomId = env.payload["roomId"].orEmpty()
        if (claimedRoomId.isNotBlank() && ui.btActiveRoomId.isNotBlank() && claimedRoomId != ui.btActiveRoomId) {
            btManager.sendTo(clientId, BtMessageType.ERROR_REJECT, mapOf("reason" to "شناسه اتاق با نشست فعلی مطابقت ندارد"))
            return
        }
        val guestPlayerId = env.payload["playerId"].orEmpty()
        val seat = findReconnectSeat(clientId, guestPlayerId, ui.btRoomMode) ?: run {
            btManager.sendTo(clientId, BtMessageType.ERROR_REJECT, mapOf("reason" to "جایگاه قبلی برای اتصال مجدد یافت نشد"))
            return
        }
        if (reconnectTracker.isTakenOverByAi(seat)) {
            btManager.sendTo(
                clientId,
                BtMessageType.ERROR_REJECT,
                mapOf("reason" to ReconnectGraceTracker.NOTICE_AI_REPLACED_PERSIAN)
            )
            return
        }
        val existingClientForSeat = btSeatToClient[seat]
        if (!reconnectTracker.tryReconnect(seat, guestPlayerId) &&
            existingClientForSeat != null &&
            existingClientForSeat != clientId
        ) {
            btManager.sendTo(clientId, BtMessageType.ERROR_REJECT, mapOf("reason" to "این جایگاه هم‌اکنون فعال است"))
            return
        }

        // Bind verified returning player back to their exact seat & cancel only that seat's grace timer
        btSeatGraceJobs.remove(seat)?.cancel()
        btClientToSeat[clientId] = seat
        btSeatToClient[seat] = clientId
        val guestName = env.payload["name"]?.takeIf { it.isNotBlank() }
        val guestAvatar = env.payload["avatarId"]?.toIntOrNull()
        val guestBmp = AvatarStorageManager.decodeBtBase64(env.payload["avatarB64"])
        val prev = btSeatMeta[seat]
        val resolvedName = guestName ?: prev?.name ?: ui.btRoomMode.seatLabel(seat)
        btSeatMeta[seat] = BtRoomPlayer(
            seat = seat,
            name = resolvedName,
            avatarId = guestAvatar ?: prev?.avatarId ?: (seat.ordinal % 5),
            connected = true,
            isHost = false,
            isAi = false,
            clientId = clientId,
            playerId = guestPlayerId.ifBlank { prev?.playerId.orEmpty() },
            disconnectedAtMs = null,
            replacedByAi = false,
            reconnectRemainingSec = 0
        )

        val online = activeOnlineSeats()
        val remainingDisc = reconnectTracker.disconnectedRemainingMap(SystemClock.elapsedRealtime())
        val stillWaiting = remainingDisc.isNotEmpty()
        _uiState.update { current ->
            val updatedBmps = current.btRemoteAvatarBitmaps.toMutableMap()
            if (guestBmp != null) updatedBmps[seat] = guestBmp
            current.copy(
                btRemoteAvatarBitmaps = updatedBmps,
                btOnlineSeats = online,
                btDisconnectedSeats = remainingDisc,
                btPausedByDisconnect = false,
                btDisconnectMessage = null,
                btReconnectNotice = if (stillWaiting) ReconnectGraceTracker.NOTICE_WAITING_PERSIAN else null
            )
        }
        btManager.broadcast(
            BtMessageType.PLAYER_RECONNECTED,
            mapOf("seat" to seat.name, "name" to resolvedName)
        )
        rebuildAndBroadcastRoomState()
        btManager.markInGame()
        btManager.refreshHostBeacon()
        // Send FULL game state snapshot strictly tailored to each seat's own hand
        syncHostStateToAllGuests(state)
        showToast("«$resolvedName» دوباره متصل شد")
        if (!stillWaiting) {
            resumeTurnTimerIfEligible()
            advanceGameFlow()
        }
    }

    private fun findReconnectSeat(clientId: String, playerId: String, mode: BtRoomMode): PlayerSeat? {
        if (playerId.isNotBlank()) {
            btSeatMeta.entries.firstOrNull { (seat, meta) ->
                seat in mode.remoteSeats && meta.playerId == playerId
            }?.key?.let { return it }
        }
        btClientToSeat[clientId]?.let { return it }
        return btSeatMeta.entries.firstOrNull { (seat, meta) ->
            seat in mode.remoteSeats && !meta.connected && meta.clientId == clientId
        }?.key
    }

    private fun assignOrFindSeatForClient(clientId: String, playerId: String, mode: BtRoomMode): PlayerSeat? {
        if (playerId.isNotBlank()) {
            btSeatMeta.entries.firstOrNull { (seat, meta) ->
                seat in mode.remoteSeats && meta.playerId == playerId && !meta.replacedByAi
            }?.key?.let { existingSeat ->
                btClientToSeat[clientId] = existingSeat
                btSeatToClient[existingSeat] = clientId
                return existingSeat
            }
        }
        btClientToSeat[clientId]?.let { return it }
        val freeSeat = mode.remoteSeats.firstOrNull {
            it !in btSeatToClient && !reconnectTracker.isTakenOverByAi(it)
        } ?: return null
        btClientToSeat[clientId] = freeSeat
        btSeatToClient[freeSeat] = clientId
        return freeSeat
    }

    private fun handleHostPlayerDisconnected(seat: PlayerSeat, fallbackName: String) {
        val ui = _uiState.value
        btSeatToClient.remove(seat)
        val existing = btSeatMeta[seat]
        val droppedName = existing?.name ?: fallbackName
        val playerId = existing?.playerId.orEmpty()

        // If AI already owns this seat, do not restart grace timers or pause the match
        if (reconnectTracker.isTakenOverByAi(seat)) {
            rebuildAndBroadcastRoomState()
            return
        }

        if (existing != null) {
            btSeatMeta[seat] = existing.copy(connected = false)
        }

        if (!ui.isBluetoothMatch || ui.currentScreen != AppScreen.GAME) {
            rebuildAndBroadcastRoomState()
            return
        }

        // Record disconnect strictly ONCE per seat so flapping connections NEVER reset the 30s countdown
        val nowElapsed = SystemClock.elapsedRealtime()
        reconnectTracker.recordDisconnect(
            seat = seat,
            playerId = playerId,
            displayName = droppedName,
            nowElapsedMs = nowElapsed
        )

        // Pause turn timer cleanly if we are waiting for this seat so it doesn't auto-play during grace period
        if (ui.gameState?.currentTurn == seat) {
            pauseTurnTimer()
        }

        val initialRemaining = reconnectTracker.remainingSeconds(seat, nowElapsed)
        if (existing != null) {
            btSeatMeta[seat] = existing.copy(connected = false, reconnectRemainingSec = initialRemaining)
        }
        _uiState.update {
            it.copy(
                btOnlineSeats = activeOnlineSeats(),
                btDisconnectedSeats = reconnectTracker.disconnectedRemainingMap(nowElapsed),
                btReconnectNotice = ReconnectGraceTracker.NOTICE_WAITING_PERSIAN
            )
        }
        rebuildAndBroadcastRoomState()
        persistCurrentGameAsync()
        btManager.resumeHostAcceptingIfNeeded()
        btManager.refreshHostBeacon()

        btManager.broadcast(
            BtMessageType.PLAYER_DISCONNECTED,
            mapOf(
                "seat" to seat.name,
                "name" to droppedName,
                "remainingSec" to initialRemaining.toString(),
                "notice" to ReconnectGraceTracker.NOTICE_WAITING_PERSIAN
            )
        )

        // Single grace timer coroutine per disconnected seat
        if (btSeatGraceJobs[seat]?.isActive != true) {
            btSeatGraceJobs[seat] = viewModelScope.launch {
                while (true) {
                    delay(1000L)
                    val curUi = _uiState.value
                    if (!curUi.isBluetoothMatch || curUi.btRole != BtLobbyRole.HOST) break
                    if (reconnectTracker.isTakenOverByAi(seat)) break
                    val now = SystemClock.elapsedRealtime()
                    val rem = reconnectTracker.remainingSeconds(seat, now)
                    btSeatMeta[seat]?.let { meta ->
                        if (!meta.connected) btSeatMeta[seat] = meta.copy(reconnectRemainingSec = rem)
                    }
                    val discMap = reconnectTracker.disconnectedRemainingMap(now)
                    _uiState.update { it.copy(btDisconnectedSeats = discMap) }
                    if (rem <= 0 || reconnectTracker.isExpired(seat, now)) {
                        performAiTakeoverForSeat(seat)
                        break
                    } else {
                        btManager.broadcast(
                            BtMessageType.PLAYER_DISCONNECTED,
                            mapOf(
                                "seat" to seat.name,
                                "name" to droppedName,
                                "remainingSec" to rem.toString(),
                                "notice" to ReconnectGraceTracker.NOTICE_WAITING_PERSIAN
                            )
                        )
                    }
                }
            }
        }
    }

    /**
     * Authoritative Host-only AI takeover executed strictly ONCE after the 30-second grace window expires.
     * Preserves the exact seat and team so the match continues seamlessly without restarting.
     */
    private fun performAiTakeoverForSeat(
        seat: PlayerSeat,
        customNotice: String = ReconnectGraceTracker.NOTICE_AI_REPLACED_PERSIAN
    ) {
        if (!reconnectTracker.markAiTakeover(seat)) return
        btSeatGraceJobs.remove(seat)?.cancel()
        val prevMeta = btSeatMeta[seat]
        val baseName = (prevMeta?.name ?: seat.defaultName).removeSuffix(" (AI)").trim()
        val aiDisplayName = "$baseName (AI)"
        btSeatMeta[seat] = (prevMeta ?: BtRoomPlayer(seat, baseName, seat.ordinal % 5, connected = false)).copy(
            name = aiDisplayName,
            connected = false,
            isAi = true,
            replacedByAi = true,
            reconnectRemainingSec = 0
        )

        val currentState = _uiState.value.gameState
        val updatedState = currentState?.let { st ->
            val oldProfile = st.seatProfiles[seat] ?: SeatProfile(seat, baseName, seat.ordinal % 5, isHuman = true)
            val updatedProfiles = st.seatProfiles.toMutableMap().apply {
                put(seat, oldProfile.copy(name = aiDisplayName, isHuman = false))
            }
            st.copy(seatProfiles = updatedProfiles)
        }

        val takenOver = reconnectTracker.allTakenOverSeats()
        val remainingDisc = reconnectTracker.disconnectedRemainingMap(SystemClock.elapsedRealtime())
        _uiState.update { cur ->
            cur.copy(
                gameState = updatedState ?: cur.gameState,
                btOnlineSeats = activeOnlineSeats(),
                btDisconnectedSeats = remainingDisc,
                btAiReplacedSeats = takenOver,
                btReconnectNotice = customNotice,
                btPausedByDisconnect = false,
                btDisconnectMessage = null
            )
        }
        showTransientReconnectNotice(customNotice)
        btManager.broadcast(
            BtMessageType.AI_REPLACED,
            mapOf(
                "seat" to seat.name,
                "name" to aiDisplayName,
                "notice" to customNotice
            )
        )
        rebuildAndBroadcastRoomState()
        btManager.refreshHostBeacon()
        if (updatedState != null) {
            persistGame(updatedState)
            syncHostStateToAllGuests(updatedState)
        }
        advanceGameFlow()
    }

    private fun showTransientReconnectNotice(notice: String) {
        btReconnectNoticeClearJob?.cancel()
        btReconnectNoticeClearJob = viewModelScope.launch {
            delay(5000L)
            _uiState.update { cur ->
                if (cur.btReconnectNotice == notice && cur.btDisconnectedSeats.isEmpty()) {
                    cur.copy(btReconnectNotice = null)
                } else cur
            }
        }
    }

    private fun activeOnlineSeats(): Set<PlayerSeat> {
        val set = mutableSetOf(PlayerSeat.SOUTH)
        set.addAll(btSeatToClient.keys)
        return set
    }

    private fun buildHostRoomInfoSnapshot(): RoomInfoSnapshot? {
        val ui = _uiState.value
        if (ui.btRole != BtLobbyRole.HOST || ui.btActiveRoomId.isBlank()) return null
        val settings = settingsState.value
        val hostName = settings.playerName.ifBlank { "میزبان" }
        val connectedHumans = 1 + btSeatToClient.size
        return RoomInfoSnapshot(
            roomId = ui.btActiveRoomId,
            roomName = ui.btRoomName.ifBlank { "اتاق حکم رویال" },
            hostName = hostName,
            deviceAddress = "",
            deviceName = btManager.localDeviceName(),
            playerCount = connectedHumans.coerceIn(1, ui.btRoomMode.capacity),
            capacity = ui.btRoomMode.capacity,
            targetMatchPoints = ui.btRoomTargetHands,
            roomMode = ui.btRoomMode,
            isMatchStarted = ui.isBluetoothMatch,
            hasReconnectableSeat = ui.isBluetoothMatch && reconnectTracker.hasAnyDisconnected()
        )
    }

    private fun rebuildAndBroadcastRoomState() {
        val ui = _uiState.value
        val settings = settingsState.value
        val hostName = settings.playerName.ifBlank { "میزبان" }
        val mode = ui.btRoomMode

        val players = when (mode) {
            BtRoomMode.TWO_PLAYER_AI -> listOf(
                BtRoomPlayer(PlayerSeat.SOUTH, hostName, settings.avatarId, connected = true, isHost = true, playerId = myPlayerId),
                BtRoomPlayer(PlayerSeat.NORTH, "هم‌تیمی هوشمند", 3, connected = true, isAi = true),
                btSeatMeta[PlayerSeat.EAST] ?: BtRoomPlayer(PlayerSeat.EAST, "در انتظار بازیکن ۲...", 1, connected = false),
                BtRoomPlayer(PlayerSeat.WEST, "حریف هوشمند", 2, connected = true, isAi = true)
            )
            BtRoomMode.FOUR_PLAYER_REAL -> listOf(
                BtRoomPlayer(PlayerSeat.SOUTH, hostName, settings.avatarId, connected = true, isHost = true, playerId = myPlayerId),
                btSeatMeta[PlayerSeat.WEST] ?: BtRoomPlayer(
                    PlayerSeat.WEST,
                    if (ui.isBluetoothMatch) "حریف هوشمند" else "در انتظار بازیکن ۲...",
                    1,
                    connected = ui.isBluetoothMatch,
                    isAi = ui.isBluetoothMatch
                ),
                btSeatMeta[PlayerSeat.NORTH] ?: BtRoomPlayer(
                    PlayerSeat.NORTH,
                    if (ui.isBluetoothMatch) "هم‌تیمی هوشمند" else "در انتظار بازیکن ۳...",
                    3,
                    connected = ui.isBluetoothMatch,
                    isAi = ui.isBluetoothMatch
                ),
                btSeatMeta[PlayerSeat.EAST] ?: BtRoomPlayer(
                    PlayerSeat.EAST,
                    if (ui.isBluetoothMatch) "حریف هوشمند" else "در انتظار بازیکن ۴...",
                    4,
                    connected = ui.isBluetoothMatch,
                    isAi = ui.isBluetoothMatch
                )
            )
        }

        val roomState = BtRoomState(
            roomMode = mode,
            roomName = ui.btRoomName.ifBlank { "اتاق حکم رویال" },
            hostName = hostName,
            difficulty = settings.difficulty,
            players = players,
            roomId = ui.btActiveRoomId,
            targetMatchPoints = ui.btRoomTargetHands,
            isMatchStarted = ui.isBluetoothMatch,
            enabledSpecialModes = settings.enabledSpecialModes()
        )
        _uiState.update { it.copy(btRoomState = roomState, btOnlineSeats = activeOnlineSeats()) }
        if (ui.btRole == BtLobbyRole.HOST) {
            btManager.updateHostRoomInfoProvider(::buildHostRoomInfoSnapshot)
            btManager.refreshHostBeacon()
            btManager.broadcast(BtMessageType.ROOM_STATE, roomState.toPayload())
        }
    }

    private fun applyGuestProjection(projected: ProjectedGameSnapshot) {
        val prevHokm = _uiState.value.gameState?.hokmSuit
        val prevMode = _uiState.value.gameState?.playMode
        val aiSeats = projected.aiReplacedSeats
        val staticAi = projected.staticAiSeats
        val seatProfiles = PlayerSeat.entries.associateWith { seat ->
            val isHumanSeat = seat !in staticAi && seat !in aiSeats && (
                projected.roomMode == BtRoomMode.FOUR_PLAYER_REAL ||
                    seat == projected.viewerSeat ||
                    seat == PlayerSeat.SOUTH
                )
            SeatProfile(
                seat = seat,
                name = projected.seatNames[seat] ?: seat.defaultName,
                avatarId = projected.seatAvatars[seat] ?: (seat.ordinal % 5),
                isHuman = isHumanSeat
            )
        }
        val handsMap = PlayerSeat.entries.associateWith { seat ->
            if (seat == projected.viewerSeat) projected.myHand else emptyList()
        }
        val rendered = GameState(
            gameMode = GameMode.BLUETOOTH_MULTIPLAYER,
            difficulty = projected.difficulty,
            targetMatchPoints = projected.targetMatchPoints,
            phase = projected.phase,
            handNumber = projected.handNumber,
            hakemSeat = projected.hakemSeat,
            hokmSuit = projected.hokmSuit,
            playMode = projected.playMode,
            enabledSpecialModes = projected.enabledSpecialModes,
            currentTurn = projected.currentTurn,
            hands = handsMap,
            currentTrick = projected.currentTrick,
            completedTricks = listOfNotNull(projected.lastCompletedTrick),
            tricksTeamA = projected.tricksTeamA,
            tricksTeamB = projected.tricksTeamB,
            scoreTeamA = projected.scoreTeamA,
            scoreTeamB = projected.scoreTeamB,
            handHistory = listOfNotNull(projected.lastHandResult),
            lastTrickWinner = projected.lastTrickWinner,
            lastHandResult = projected.lastHandResult,
            seatProfiles = seatProfiles,
            matchStartTimeMillis = projected.matchStartTimeMillis,
            statusMessage = projected.statusMessage
        )

        if (!projected.playMode.isNoTrump && prevHokm == null && projected.hokmSuit != null) {
            audioManager.playHokmSelected()
            flashHokmBanner(projected.hokmSuit)
        } else if (projected.playMode.isNoTrump && prevMode != projected.playMode && projected.phase == GamePhase.PLAYING) {
            audioManager.playHokmSelected()
            showToast("حالت بازی: ${projected.playMode.persianName}")
        }

        // Trigger Hakem selection ceremony strictly once per unique eventId (deduped on reconnects/syncs)
        projected.hakemEventId?.let { evtId ->
            if (projected.phase == GamePhase.CHOOSING_HOKM) {
                triggerHakemCeremonyOnce(
                    eventId = evtId,
                    hakemSeat = projected.hakemSeat,
                    hakemName = rendered.seatName(projected.hakemSeat),
                    handNumber = projected.handNumber
                )
            }
        }

        // Play trump cut effect strictly once per unique eventId on Bluetooth guests
        projected.lastTrumpCutEvent?.let { cut ->
            triggerTrumpCutEffect(cut)
        }

        // Play Kot / Hakem Kot sound strictly once per hand on Bluetooth guests
        if (projected.phase == GamePhase.HAND_COMPLETE && projected.lastHandResult != null) {
            playHandResultAudioOnce(projected.lastHandResult)
        }

        val summary = if (projected.phase == GamePhase.MATCH_COMPLETE) {
            ScoreManager.buildMatchSummary(
                teamAScore = projected.scoreTeamA,
                teamBScore = projected.scoreTeamB,
                handHistory = rendered.handHistory,
                matchStartTimeMillis = projected.matchStartTimeMillis
            )
        } else null

        val myTurnNow = (projected.phase == GamePhase.PLAYING || projected.phase == GamePhase.CHOOSING_HOKM) &&
            projected.currentTurn == projected.viewerSeat &&
            projected.viewerSeat !in aiSeats

        _uiState.update {
            it.copy(
                currentScreen = AppScreen.GAME,
                isBluetoothMatch = true,
                gameState = rendered,
                btRoomMode = projected.roomMode,
                btRoomTargetHands = projected.targetMatchPoints,
                btMySeat = projected.viewerSeat,
                btHandCountsOverride = projected.handCounts,
                btOnlineSeats = projected.onlineSeats.ifEmpty { setOf(PlayerSeat.SOUTH, projected.viewerSeat) },
                btAiReplacedSeats = aiSeats,
                btReconnectNotice = projected.disconnectedNotice ?: it.btReconnectNotice.takeIf { _ -> it.btDisconnectedSeats.isNotEmpty() },
                btPausedByDisconnect = false,
                btDisconnectMessage = null,
                isActionLocked = !myTurnNow,
                trickWinnerFlashSeat = if (projected.phase == GamePhase.TRICK_COMPLETE) projected.lastTrickWinner else null,
                matchSummary = summary
            )
        }

        // Sync display-only 40s timer on Guests with server-reference clock-skew compensation
        if (TurnAutoPlaySelector.shouldRunTimerForState(rendered, isBluetoothMatch = true, btRoomMode = projected.roomMode, aiReplacedSeats = aiSeats)) {
            val rawRemaining = projected.turnRemainingMs ?: TurnTimerState.TURN_DURATION_MS
            val skewElapsed = if (projected.serverTimestampMs > 0L) {
                (System.currentTimeMillis() - projected.serverTimestampMs).coerceIn(0L, 4_000L)
            } else 0L
            val compensated = (rawRemaining - skewElapsed).coerceAtLeast(0L)
            startTurnTimer(seat = rendered.currentTurn, initialRemainingMs = compensated, authoritative = false)
        } else {
            stopTurnTimer()
        }
    }

    /**
     * Sends a UNIQUE privacy-preserving snapshot to EACH connected client individually.
     * NO client ever receives another player's hand cards!
     */
    private fun syncHostStateToAllGuests(
        state: GameState,
        trumpCutEvent: TrumpCutEvent? = lastHostTrumpCutEvent
    ) {
        val ui = _uiState.value
        if (!ui.isBluetoothMatch || ui.btRole != BtLobbyRole.HOST) return
        val online = activeOnlineSeats()
        val currentTimer = ui.turnTimer
        val syncedTimerMs = if (currentTimer.isRunning && currentTimer.activeSeat == state.currentTurn) {
            currentTimer.remainingMs
        } else {
            null
        }
        val nowMs = System.currentTimeMillis()
        val discMap = reconnectTracker.disconnectedRemainingMap(SystemClock.elapsedRealtime())
        val discSec = discMap.values.minOrNull() ?: 0
        val discNotice = if (discMap.isNotEmpty()) ReconnectGraceTracker.NOTICE_WAITING_PERSIAN else ui.btReconnectNotice
        val aiSeats = reconnectTracker.allTakenOverSeats()
        val staticAiSeats = PlayerSeat.entries
            .filter { state.seatProfiles[it]?.isHuman == false && it !in aiSeats }
            .toSet()
        val hakemEvt = if (state.phase == GamePhase.CHOOSING_HOKM) lastHostHakemEventId else null
        btSeatToClient.forEach { (seat, clientId) ->
            val projected = ProjectedGameSnapshot.fromHostState(
                state = state,
                recipientSeat = seat,
                pairing = BtMatchPairing.COMPETITIVE,
                roomMode = ui.btRoomMode,
                onlineSeats = online,
                lastTrumpCutEvent = trumpCutEvent,
                turnRemainingMs = syncedTimerMs,
                serverTimestampMs = nowMs,
                hakemEventId = hakemEvt,
                aiReplacedSeats = aiSeats,
                disconnectedNotice = discNotice,
                disconnectedCountdownSec = discSec,
                staticAiSeats = staticAiSeats
            )
            btManager.sendTo(clientId, BtMessageType.GAME_STATE_SYNC, projected.toPayload())
        }
    }

    // --- Bluetooth Lobby Actions ---
    fun openBluetoothLobby() {
        audioManager.playTap()
        btManager.refreshState()
        _uiState.update { it.copy(currentScreen = AppScreen.BLUETOOTH_LOBBY, showInGameMenu = false) }
    }

    fun refreshBluetoothState() {
        btManager.refreshState()
    }

    fun onBluetoothPermissionsDenied(missingPermissions: List<String>) {
        btManager.reportPermissionDenied(missingPermissions)
        showToast("برای اتصال بلوتوثی، لطفاً مجوزهای لازم را صادر کنید")
    }

    fun onHostDiscoverableResult(approved: Boolean, durationSec: Int) {
        btManager.onDiscoverableResult(approved, durationSec)
        if (!approved) {
            showToast("درخواست قابل‌شناسایی شدن رد شد")
        }
    }

    fun selectBtRoomMode(mode: BtRoomMode) {
        audioManager.playTap()
        if (_uiState.value.btRoomMode == mode) return
        if (_uiState.value.isBluetoothMatch) return
        btClientToSeat.clear()
        btSeatToClient.clear()
        btSeatMeta.clear()
        reconnectTracker.reset()
        val newRoomId = if (_uiState.value.btRole == BtLobbyRole.HOST) UUID.randomUUID().toString() else _uiState.value.btActiveRoomId
        _uiState.update {
            it.copy(
                btRoomMode = mode,
                btActiveRoomId = newRoomId,
                btRemoteAvatarBitmaps = emptyMap(),
                btRoomState = null
            )
        }
        if (_uiState.value.btRole == BtLobbyRole.HOST) {
            if (!btManager.hasConnectPermission()) {
                btManager.reportPermissionDenied()
                showToast("برای ایجاد اتاق بلوتوثی، اجازه دسترسی را صادر کنید")
                return
            }
            if (btManager.startHostRoom(maxClients = mode.maxRemoteClients, roomInfoProvider = ::buildHostRoomInfoSnapshot)) {
                rebuildAndBroadcastRoomState()
            }
        }
    }

    /**
     * Host-only Bluetooth room target hand count selector (strictly 3, 5, or 7; default 7).
     * Locked once the match begins. Does NOT modify Single Player settings.
     */
    fun selectBtTargetHands(hands: Int) {
        val ui = _uiState.value
        if (ui.btRole != BtLobbyRole.HOST || ui.isBluetoothMatch) return
        if (hands !in BtRoomState.VALID_HAND_COUNTS) return
        audioManager.playTap()
        _uiState.update { it.copy(btRoomTargetHands = hands) }
        rebuildAndBroadcastRoomState()
    }

    fun updateBtRoomName(name: String) {
        _uiState.update { it.copy(btRoomName = name) }
        if (_uiState.value.btRole == BtLobbyRole.HOST) {
            rebuildAndBroadcastRoomState()
        }
    }

    fun selectBtRoleHost() {
        audioManager.playTap()
        if (!btManager.hasConnectPermission()) {
            btManager.reportPermissionDenied()
            showToast("برای ایجاد اتاق بلوتوثی، دسترسی بلوتوث را صادر کنید")
            return
        }
        if (!btManager.isBluetoothEnabled()) {
            showToast("بلوتوث خاموش است — ابتدا آن را فعال کنید")
            return
        }
        btClientToSeat.clear()
        btSeatToClient.clear()
        btSeatMeta.clear()
        reconnectTracker.reset()
        val mode = _uiState.value.btRoomMode
        val newRoomId = UUID.randomUUID().toString()
        _uiState.update {
            it.copy(
                btRole = BtLobbyRole.HOST,
                btActiveRoomId = newRoomId,
                btRemoteAvatarBitmaps = emptyMap()
            )
        }
        if (btManager.startHostRoom(maxClients = mode.maxRemoteClients, roomInfoProvider = ::buildHostRoomInfoSnapshot)) {
            rebuildAndBroadcastRoomState()
        }
    }

    fun selectBtRoleGuest() {
        audioManager.playTap()
        if (!btManager.hasConnectPermission() || !btManager.hasScanPermission()) {
            btManager.reportPermissionDenied()
            showToast("برای جستجوی اتاق، دسترسی‌های بلوتوث را صادر کنید")
            return
        }
        if (!btManager.isBluetoothEnabled()) {
            showToast("بلوتوث خاموش است — ابتدا آن را فعال کنید")
            return
        }
        btClientToSeat.clear()
        btSeatToClient.clear()
        btSeatMeta.clear()
        val preservedReconnectId = activeGuestReconnectRoomId()
        if (preservedReconnectId == null) {
            reconnectTracker.reset()
        }
        _uiState.update {
            it.copy(
                btRole = BtLobbyRole.GUEST,
                btActiveRoomId = preservedReconnectId.orEmpty(),
                btRemoteAvatarBitmaps = if (preservedReconnectId != null) it.btRemoteAvatarBitmaps else emptyMap(),
                btRoomState = null
            )
        }
        btManager.startDiscovery()
    }

    fun connectToBtRoom(room: RoomInfoSnapshot) {
        audioManager.playTap()
        if (!btManager.hasConnectPermission()) {
            btManager.reportPermissionDenied()
            showToast("برای اتصال به اتاق، دسترسی بلوتوث را صادر کنید")
            return
        }
        if (!btManager.isBluetoothEnabled()) {
            showToast("بلوتوث خاموش است — ابتدا آن را فعال کنید")
            return
        }
        val allowReconnectRoomId = activeGuestReconnectRoomId()
            ?: _uiState.value.btActiveRoomId.takeIf { _uiState.value.isBluetoothMatch && it.isNotBlank() }
        val canAttemptReconnect = allowReconnectRoomId == room.roomId || room.hasReconnectableSeat
        if (!room.canJoin && !canAttemptReconnect) {
            showToast(if (room.isMatchStarted) "این بازی قبلاً شروع شده است" else "ظرفیت این اتاق تکمیل است")
            return
        }
        if (canAttemptReconnect && room.isMatchStarted) {
            rememberGuestReconnectWindow(room.roomId)
        }
        _uiState.update { it.copy(btActiveRoomId = room.roomId, btRoomName = room.roomName, btRoomTargetHands = room.targetMatchPoints) }
        btManager.connectToRoom(room, allowReconnectRoomId = allowReconnectRoomId)
    }

    fun connectToBtDevice(item: DiscoveredDeviceItem) {
        audioManager.playTap()
        if (!btManager.hasConnectPermission()) {
            btManager.reportPermissionDenied()
            showToast("برای اتصال به دستگاه، دسترسی بلوتوث را صادر کنید")
            return
        }
        if (!btManager.isBluetoothEnabled()) {
            showToast("بلوتوث خاموش است — ابتدا آن را فعال کنید")
            return
        }
        btManager.connectToDevice(item.address, item.name)
    }

    fun startBluetoothMatchAsHost() {
        val ui = _uiState.value
        if (ui.btRole != BtLobbyRole.HOST) return
        if (!btManager.hasConnectPermission()) {
            btManager.reportPermissionDenied()
            showToast("برای شروع بازی بلوتوثی، دسترسی بلوتوث لازم است")
            return
        }
        val roomState = ui.btRoomState
        if (roomState == null || !roomState.canStartMatch) {
            showToast("برای شروع بازی حداقل ۲ بازیکن متصل لازم است")
            return
        }

        audioManager.playTap()
        flowJob?.cancel()
        matchRecordedForCurrentGame = false

        val settings = settingsState.value
        val difficulty = settings.difficulty
        val isFourPlayer = ui.btRoomMode == BtRoomMode.FOUR_PLAYER_REAL

        val baseProfiles = PlayerManager.buildSeatProfiles(
            playerName = settings.playerName,
            playerAvatarId = settings.avatarId,
            gameMode = GameMode.BLUETOOTH_MULTIPLAYER,
            fourPlayerReal = isFourPlayer
        )

        val aiFallbackProfiles = PlayerManager.buildSeatProfiles(
            playerName = settings.playerName,
            playerAvatarId = settings.avatarId,
            gameMode = GameMode.SINGLE_PLAYER
        )

        val seatProfiles = baseProfiles.toMutableMap().apply {
            put(PlayerSeat.SOUTH, SeatProfile(PlayerSeat.SOUTH, settings.playerName.ifBlank { "بازیکن ۱" }, settings.avatarId, isHuman = true))
            if (isFourPlayer) {
                // Dynamic multiplayer: occupied seats are human phones, empty seats are filled with AI in the exact same team slot.
                for (seat in listOf(PlayerSeat.WEST, PlayerSeat.NORTH, PlayerSeat.EAST)) {
                    val isConnectedHuman = seat in btSeatToClient
                    val meta = btSeatMeta[seat]
                    if (isConnectedHuman && meta != null) {
                        put(seat, SeatProfile(seat, meta.name, meta.avatarId, isHuman = true))
                    } else {
                        put(seat, aiFallbackProfiles.getValue(seat).copy(isHuman = false))
                    }
                }
            } else {
                // 2P + 2AI: Host (SOUTH) + AI (NORTH) vs Guest (EAST) + AI (WEST)
                val eastMeta = btSeatMeta[PlayerSeat.EAST]
                put(PlayerSeat.EAST, SeatProfile(PlayerSeat.EAST, eastMeta?.name ?: "بازیکن ۲", eastMeta?.avatarId ?: 1, isHuman = true))
                put(PlayerSeat.NORTH, aiFallbackProfiles.getValue(PlayerSeat.NORTH).copy(isHuman = false))
                put(PlayerSeat.WEST, aiFallbackProfiles.getValue(PlayerSeat.WEST).copy(isHuman = false))
            }
        }

        val initial = engine.createNewMatch(
            gameMode = GameMode.BLUETOOTH_MULTIPLAYER,
            difficulty = difficulty,
            targetMatchPoints = ui.btRoomTargetHands,
            seatProfiles = seatProfiles,
            enabledSpecialModes = settings.enabledSpecialModes()
        )

        reconnectTracker.reset()
        btSeatGraceJobs.values.forEach { it.cancel() }
        btSeatGraceJobs.clear()
        resetTransientEffectState()
        btManager.markInGame()
        btSeatToClient.forEach { (seat, clientId) ->
            btManager.sendTo(
                clientId,
                BtMessageType.START_GAME,
                mapOf(
                    "pairing" to BtMatchPairing.COMPETITIVE.name,
                    "roomMode" to ui.btRoomMode.name,
                    "roomId" to ui.btActiveRoomId,
                    "targetHands" to ui.btRoomTargetHands.toString(),
                    "assignedSeat" to seat.name
                )
            )
        }

        _uiState.update {
            it.copy(
                currentScreen = AppScreen.GAME,
                gameState = initial,
                isBluetoothMatch = true,
                btMySeat = PlayerSeat.SOUTH,
                btHandCountsOverride = null,
                btOnlineSeats = activeOnlineSeats(),
                btDisconnectedSeats = emptyMap(),
                btAiReplacedSeats = emptySet(),
                btReconnectNotice = null,
                btPausedByDisconnect = false,
                btDisconnectMessage = null,
                showLeaveRoomConfirm = false,
                selectedCard = null,
                isActionLocked = false,
                showInGameMenu = false,
                matchSummary = null
            )
        }
        persistGame(initial)
        syncHostStateToAllGuests(initial)
        advanceGameFlow()
    }

    fun toggleLeaveRoomConfirm(show: Boolean) {
        audioManager.playTap()
        _uiState.update { it.copy(showLeaveRoomConfirm = show) }
    }

    fun retryBluetoothReconnect() {
        audioManager.playTap()
        if (!btManager.hasConnectPermission()) {
            btManager.reportPermissionDenied()
            showToast("برای اتصال مجدد، دسترسی بلوتوث را فعال کنید")
            return
        }
        if (!btManager.isBluetoothEnabled()) {
            showToast("بلوتوث خاموش است — ابتدا آن را فعال کنید")
            return
        }
        btManager.attemptReconnect(isHost = _uiState.value.btRole == BtLobbyRole.HOST)
    }

    fun leaveBluetoothSession(returnToLobby: Boolean = false, permanent: Boolean = true) {
        audioManager.playTap()
        val snap = _uiState.value
        val wasHost = snap.btRole == BtLobbyRole.HOST
        val roomId = snap.btActiveRoomId
        if (permanent) {
            clearGuestReconnectWindow()
        } else if (!wasHost && snap.isBluetoothMatch && roomId.isNotBlank()) {
            rememberGuestReconnectWindow(roomId)
        }
        flowJob?.cancel()
        stopTurnTimer()
        btSeatGraceJobs.values.forEach { it.cancel() }
        btSeatGraceJobs.clear()
        btReconnectNoticeClearJob?.cancel()
        reconnectTracker.reset()
        if (snap.btRole != BtLobbyRole.NONE) {
            btManager.sendLeaveAndDisconnect(
                roomId = roomId,
                playerId = myPlayerId,
                isHostClosing = wasHost,
                permanent = permanent
            )
        } else {
            btManager.disconnectAndReset()
        }
        btClientToSeat.clear()
        btSeatToClient.clear()
        btSeatMeta.clear()
        _uiState.update {
            it.copy(
                currentScreen = if (returnToLobby) AppScreen.BLUETOOTH_LOBBY else AppScreen.MENU,
                isBluetoothMatch = false,
                btRole = BtLobbyRole.NONE,
                btRoomState = null,
                btActiveRoomId = "",
                btRemoteAvatarBitmaps = emptyMap(),
                btHandCountsOverride = null,
                btOnlineSeats = emptySet(),
                btDisconnectedSeats = emptyMap(),
                btAiReplacedSeats = emptySet(),
                btReconnectNotice = null,
                btPausedByDisconnect = false,
                btDisconnectMessage = null,
                showLeaveRoomConfirm = false,
                showInGameMenu = false
            )
        }
    }

    fun animationController(): AnimationController {
        val s = settingsState.value
        return AnimationController(s.animationSpeed, s.animationIntensity)
    }

    fun onAppForeground() {
        audioManager.onForeground()
        btManager.refreshState()
        resumeTurnTimerIfEligible()
    }

    fun onAppBackground() {
        audioManager.onBackground()
        pauseTurnTimer()
        persistCurrentGameAsync()
    }

    fun updateMusicScreen(screen: AppScreen) {
        audioManager.setInGameMode(screen == AppScreen.GAME)
    }

    fun onSplashFinished() {
        if (_uiState.value.currentScreen == AppScreen.SPLASH) {
            _uiState.update { it.copy(currentScreen = AppScreen.MENU) }
        }
    }

    fun navigateTo(screen: AppScreen) {
        audioManager.playTap()
        if (screen != AppScreen.GAME) stopTurnTimer()
        _uiState.update { it.copy(currentScreen = screen, showInGameMenu = false) }
    }

    fun navigateBack() {
        audioManager.playTap()
        val current = _uiState.value
        when {
            current.showLastTrickDialog -> _uiState.update { it.copy(showLastTrickDialog = false) }
            current.showDifficultySheet -> _uiState.update { it.copy(showDifficultySheet = false) }
            current.showWebVersionDialog -> _uiState.update { it.copy(showWebVersionDialog = false) }
            current.showLeaveRoomConfirm -> _uiState.update { it.copy(showLeaveRoomConfirm = false) }
            current.showInGameMenu -> _uiState.update { it.copy(showInGameMenu = false) }
            current.currentScreen == AppScreen.BLUETOOTH_LOBBY -> {
                leaveBluetoothSession(returnToLobby = false)
            }
            current.currentScreen == AppScreen.GAME -> {
                if (current.isBluetoothMatch) {
                    _uiState.update { it.copy(showInGameMenu = true) }
                } else {
                    flowJob?.cancel()
                    stopTurnTimer()
                    persistCurrentGameAsync()
                    _uiState.update {
                        it.copy(
                            currentScreen = AppScreen.MENU,
                            isBluetoothMatch = false,
                            btHandCountsOverride = null,
                            btOnlineSeats = emptySet(),
                            btDisconnectedSeats = emptyMap(),
                            btAiReplacedSeats = emptySet(),
                            btReconnectNotice = null,
                            btPausedByDisconnect = false,
                            btDisconnectMessage = null
                        )
                    }
                }
            }
            current.currentScreen != AppScreen.MENU && current.currentScreen != AppScreen.SPLASH -> {
                _uiState.update { it.copy(currentScreen = AppScreen.MENU) }
            }
        }
    }

    fun startNewGame(overrideDifficulty: Difficulty? = null) {
        audioManager.playTap()
        flowJob?.cancel()
        stopTurnTimer()
        if (_uiState.value.isBluetoothMatch && _uiState.value.btRole == BtLobbyRole.HOST) {
            startBluetoothMatchAsHost()
            return
        }
        matchRecordedForCurrentGame = false

        val settings = settingsState.value
        val difficulty = overrideDifficulty ?: settings.difficulty
        val profiles = PlayerManager.buildSeatProfiles(
            playerName = settings.playerName,
            playerAvatarId = settings.avatarId,
            gameMode = GameMode.SINGLE_PLAYER
        )
        val initialState = engine.createNewMatch(
            gameMode = GameMode.SINGLE_PLAYER,
            difficulty = difficulty,
            targetMatchPoints = settings.targetMatchPoints,
            seatProfiles = profiles,
            enabledSpecialModes = settings.enabledSpecialModes()
        )

        resetTransientEffectState()
        _uiState.update {
            it.copy(
                currentScreen = AppScreen.GAME,
                gameState = initialState,
                isBluetoothMatch = false,
                btMySeat = PlayerSeat.SOUTH,
                btHandCountsOverride = null,
                btOnlineSeats = emptySet(),
                btPausedByDisconnect = false,
                btDisconnectMessage = null,
                selectedCard = null,
                isActionLocked = false,
                showInGameMenu = false,
                showLastTrickDialog = false,
                matchSummary = null,
                hokmBannerSuit = null,
                trickWinnerFlashSeat = null,
                isSweepingTrick = false,
                showReactionPicker = false,
                activeReactions = emptyMap(),
                activeTrumpCutEvent = null
            )
        }
        persistGame(initialState)
        advanceGameFlow()
    }

    fun continueSavedGame() {
        audioManager.playTap()
        flowJob?.cancel()
        stopTurnTimer()
        viewModelScope.launch {
            val snapshot = repository.getSavedSnapshotOnce()
            if (snapshot == null) {
                startNewGame()
                return@launch
            }
            val settings = settingsStore.getSettingsOnce()
            val profiles = PlayerManager.buildSeatProfiles(
                playerName = settings.playerName,
                playerAvatarId = settings.avatarId,
                gameMode = GameMode.SINGLE_PLAYER
            )
            val restored = engine.deserializeSnapshot(snapshot.serializedState, profiles)
            if (restored == null || restored.phase == GamePhase.MATCH_COMPLETE) {
                repository.clearSavedSnapshot()
                startNewGame()
                return@launch
            }
            matchRecordedForCurrentGame = false
            _uiState.update {
                it.copy(
                    currentScreen = AppScreen.GAME,
                    gameState = restored,
                    isBluetoothMatch = false,
                    btMySeat = PlayerSeat.SOUTH,
                    btHandCountsOverride = null,
                    btOnlineSeats = emptySet(),
                    btPausedByDisconnect = false,
                    btDisconnectMessage = null,
                    selectedCard = null,
                    isActionLocked = false,
                    showInGameMenu = false,
                    showLastTrickDialog = false,
                    matchSummary = null,
                    hokmBannerSuit = null,
                    trickWinnerFlashSeat = null,
                    isSweepingTrick = false
                )
            }
            advanceGameFlow()
        }
    }

    fun onSelectHokm(suit: Suit) {
        onSelectPlayMode(HokmPlayMode.NORMAL_HOKM, suit)
    }

    fun onSelectPlayMode(mode: HokmPlayMode, suit: Suit?) {
        val ui = _uiState.value
        val state = ui.gameState ?: return
        if (ui.isActionLocked || ui.btPausedByDisconnect) return
        if (state.phase != GamePhase.CHOOSING_HOKM) return

        if (mode.isNoTrump && mode !in state.enabledSpecialModes) {
            showToast("این حالت در تنظیمات فعال نشده است")
            return
        }
        if (!mode.isNoTrump && suit == null) return

        if (ui.isBluetoothMatch && ui.btRole == BtLobbyRole.GUEST) {
            if (state.currentTurn != ui.btMySeat) return
            audioManager.playHokmSelected()
            val payload = mutableMapOf("playMode" to mode.name)
            if (!mode.isNoTrump && suit != null) payload["suit"] = suit.name
            btManager.send(BtMessageType.CHOOSE_HOKM, payload)
            _uiState.update { it.copy(isActionLocked = true) }
            return
        }

        if (!state.isHumanTurn() || (ui.isBluetoothMatch && state.currentTurn != PlayerSeat.SOUTH)) return

        audioManager.playHokmSelected()
        val updated = engine.selectPlayMode(state, mode, suit)
        _uiState.update { it.copy(gameState = updated, selectedCard = null, isActionLocked = true) }
        if (!mode.isNoTrump && suit != null) {
            flashHokmBanner(suit)
        } else {
            showToast("حالت بازی: ${mode.persianName}")
        }
        persistGame(updated)
        syncHostStateToAllGuests(updated)
        advanceGameFlow()
    }

    fun onCardTapped(card: Card) {
        val ui = _uiState.value
        val state = ui.gameState ?: return
        if (ui.isActionLocked || ui.btPausedByDisconnect) return
        if (state.phase != GamePhase.PLAYING) return

        val mySeat = if (ui.isBluetoothMatch) ui.btMySeat else state.currentTurn
        if (ui.isBluetoothMatch && state.currentTurn != mySeat) return
        if (!ui.isBluetoothMatch && !state.isHumanTurn()) return

        val hand = state.hands[mySeat].orEmpty()
        val legalMoves = RuleEngine.legalMoves(hand, state.ledSuit)
        if (card !in legalMoves) {
            showToast("باید از خال «${state.ledSuit?.persianName.orEmpty()}» بازی کنید")
            return
        }

        val singleTap = settingsState.value.singleTapPlay
        if (singleTap || ui.selectedCard == card) {
            executeHumanPlay(card)
        } else {
            audioManager.playTap()
            _uiState.update { it.copy(selectedCard = card) }
        }
    }

    fun onCardSwipedUp(card: Card) {
        val ui = _uiState.value
        val state = ui.gameState ?: return
        if (ui.isActionLocked || ui.btPausedByDisconnect) return
        if (state.phase != GamePhase.PLAYING) return
        val mySeat = if (ui.isBluetoothMatch) ui.btMySeat else state.currentTurn
        if (ui.isBluetoothMatch && state.currentTurn != mySeat) return
        if (!ui.isBluetoothMatch && !state.isHumanTurn()) return
        val legalMoves = RuleEngine.legalMoves(state.hands[mySeat].orEmpty(), state.ledSuit)
        if (card !in legalMoves) {
            showToast("باید از خال «${state.ledSuit?.persianName.orEmpty()}» بازی کنید")
            return
        }
        executeHumanPlay(card)
    }

    private fun executeHumanPlay(card: Card, isAutoPlay: Boolean = false) {
        val ui = _uiState.value
        val state = ui.gameState ?: return

        if (ui.isBluetoothMatch && ui.btRole == BtLobbyRole.GUEST) {
            if (isAutoPlay) return // Guests never execute authoritative timeout auto-play
            stopTurnTimer()
            audioManager.playCardPlace()
            btManager.send(BtMessageType.CARD_PLAYED, mapOf("card" to card.id))
            _uiState.update { it.copy(selectedCard = null, isActionLocked = true) }
            return
        }

        stopTurnTimer()
        val hokm = state.hokmSuit
        val playingSeat = state.currentTurn
        val cutEvent = if (!state.playMode.isNoTrump && hokm != null) {
            TrumpCutDetector.detectTrumpCut(
                trickBeforePlay = state.currentTrick,
                playedCard = card,
                seat = playingSeat,
                hokmSuit = hokm,
                eventId = TrumpCutDetector.buildEventId(
                    handNumber = state.handNumber,
                    trickNumber = state.completedTricks.size + 1,
                    seat = playingSeat,
                    card = card
                )
            )
        } else null

        val nextState = engine.playCard(state, playingSeat, card) ?: return
        if (cutEvent != null) {
            lastHostTrumpCutEvent = cutEvent
            triggerTrumpCutEffect(cutEvent)
        } else {
            audioManager.playCardPlace()
        }
        _uiState.update { it.copy(gameState = nextState, selectedCard = null, isActionLocked = true) }
        persistGame(nextState)
        if (ui.isBluetoothMatch) {
            btManager.broadcast(BtMessageType.TURN_CHANGED, mapOf("turn" to nextState.currentTurn.name))
            syncHostStateToAllGuests(nextState, cutEvent ?: lastHostTrumpCutEvent)
        }
        advanceGameFlow()
    }

    fun onStartNextHand() {
        val ui = _uiState.value
        val state = ui.gameState ?: return
        if (ui.isBluetoothMatch && ui.btRole == BtLobbyRole.GUEST) {
            showToast("منتظر شروع دست بعدی توسط میزبان...")
            return
        }
        if (state.phase != GamePhase.HAND_COMPLETE) return
        audioManager.playTap()
        lastHostTrumpCutEvent = null
        val next = engine.startNextHand(state)
        _uiState.update {
            it.copy(
                gameState = next,
                selectedCard = null,
                isActionLocked = false,
                hokmBannerSuit = null,
                trickWinnerFlashSeat = null,
                isSweepingTrick = false,
                showReactionPicker = false,
                activeTrumpCutEvent = null
            )
        }
        persistGame(next)
        syncHostStateToAllGuests(next, null)
        advanceGameFlow()
    }

    private fun advanceGameFlow() {
        val uiSnap = _uiState.value
        if (uiSnap.isBluetoothMatch && uiSnap.btRole == BtLobbyRole.GUEST) return
        if (uiSnap.btPausedByDisconnect) return

        flowJob?.cancel()
        flowJob = viewModelScope.launch {
            val anim = animationController()
            while (true) {
                if (_uiState.value.btPausedByDisconnect) break
                val state = _uiState.value.gameState ?: break
                val isBtHost = _uiState.value.isBluetoothMatch && _uiState.value.btRole == BtLobbyRole.HOST
                val remoteSeats = if (isBtHost) _uiState.value.btRoomMode.remoteSeats else emptyList()

                when (state.phase) {
                    GamePhase.DEALING_INITIAL -> {
                        _uiState.update { it.copy(isActionLocked = true) }
                        repeat(5) {
                            audioManager.playCardDeal()
                            delay(anim.dealInitialMs / 5)
                        }
                        val next = engine.finishInitialDeal(state)
                        val hakemEventId = "hakem_h${next.handNumber}_${next.hakemSeat.name}"
                        lastHostHakemEventId = hakemEventId
                        _uiState.update { it.copy(gameState = next, isActionLocked = true) }
                        persistGame(next)
                        triggerHakemCeremonyOnce(
                            eventId = hakemEventId,
                            hakemSeat = next.hakemSeat,
                            hakemName = next.seatName(next.hakemSeat),
                            handNumber = next.handNumber
                        )
                        syncHostStateToAllGuests(next)
                        delay(anim.hakemCeremonyMs)
                        _uiState.update { it.copy(isActionLocked = false) }
                    }

                    GamePhase.CHOOSING_HOKM -> {
                        val aiTaken = if (isBtHost) reconnectTracker.allTakenOverSeats() else emptySet()
                        val isRemoteHumanTurn = isBtHost &&
                            state.currentTurn in remoteSeats &&
                            state.seatProfiles[state.currentTurn]?.isHuman == true &&
                            state.currentTurn !in aiTaken
                        if (isRemoteHumanTurn) {
                            _uiState.update { it.copy(isActionLocked = true) }
                            syncHostStateToAllGuests(state)
                            break
                        }
                        if (state.isHumanTurn() && state.currentTurn !in aiTaken) {
                            _uiState.update { it.copy(isActionLocked = false) }
                            break
                        } else {
                            // Only reached when seat is an AI (Single Player, 2P+2AI, or post-30s AI takeover)
                            _uiState.update { it.copy(isActionLocked = true) }
                            delay(anim.hokmChooseAiMs)
                            val hand5 = state.hands[state.hakemSeat].orEmpty()
                            val chosen = aiEngine.chooseHokmSuit(hand5, state.difficulty)
                            audioManager.playHokmSelected()
                            val next = engine.selectHokm(state, chosen)
                            _uiState.update { it.copy(gameState = next) }
                            flashHokmBanner(chosen)
                            persistGame(next)
                            syncHostStateToAllGuests(next)
                        }
                    }

                    GamePhase.DEALING_REMAINING -> {
                        _uiState.update { it.copy(isActionLocked = true) }
                        repeat(6) {
                            audioManager.playCardDeal()
                            delay(anim.dealRemainingMs / 6)
                        }
                        val next = engine.finishRemainingDeal(state)
                        _uiState.update { it.copy(gameState = next, isActionLocked = false) }
                        persistGame(next)
                        syncHostStateToAllGuests(next)
                    }

                    GamePhase.PLAYING -> {
                        val aiTaken = if (isBtHost) reconnectTracker.allTakenOverSeats() else emptySet()
                        val isRemoteHumanTurn = isBtHost &&
                            state.currentTurn in remoteSeats &&
                            state.seatProfiles[state.currentTurn]?.isHuman == true &&
                            state.currentTurn !in aiTaken
                        if (isRemoteHumanTurn) {
                            _uiState.update { it.copy(isActionLocked = true) }
                            if (state.currentTurn !in _uiState.value.btDisconnectedSeats) {
                                startTurnTimer(state.currentTurn)
                            } else {
                                stopTurnTimer()
                            }
                            syncHostStateToAllGuests(state)
                            break
                        }
                        if (state.isHumanTurn() && state.currentTurn !in aiTaken) {
                            _uiState.update { it.copy(isActionLocked = false) }
                            startTurnTimer(state.currentTurn)
                            if (isBtHost) syncHostStateToAllGuests(state)
                            break
                        } else {
                            // Only reached when seat is an AI (empty multiplayer slot or post-30s AI takeover)
                            stopTurnTimer()
                            _uiState.update { it.copy(isActionLocked = true) }
                            delay(anim.aiThinkBaseMs + Random.nextLong(anim.aiThinkVarianceMs))

                            val hokm = state.hokmSuit
                            if (!state.playMode.isNoTrump && hokm == null) break
                            val seat = state.currentTurn
                            val chosenCard = aiEngine.chooseCard(
                                seat = seat,
                                hand = state.hands[seat].orEmpty(),
                                currentTrick = state.currentTrick,
                                completedTricks = state.completedTricks,
                                hokmSuit = hokm,
                                difficulty = state.difficulty,
                                teamTricks = state.teamTricks(seat.team),
                                opponentTricks = state.teamTricks(seat.team.opponent()),
                                hakemSeat = state.hakemSeat,
                                playMode = state.playMode
                            )
                            val cutEvent = if (!state.playMode.isNoTrump && hokm != null) {
                                TrumpCutDetector.detectTrumpCut(
                                    trickBeforePlay = state.currentTrick,
                                    playedCard = chosenCard,
                                    seat = seat,
                                    hokmSuit = hokm,
                                    eventId = TrumpCutDetector.buildEventId(
                                        handNumber = state.handNumber,
                                        trickNumber = state.completedTricks.size + 1,
                                        seat = seat,
                                        card = chosenCard
                                    )
                                )
                            } else null
                            val next = engine.playCard(state, seat, chosenCard) ?: break
                            if (cutEvent != null) {
                                lastHostTrumpCutEvent = cutEvent
                                triggerTrumpCutEffect(cutEvent)
                            } else {
                                audioManager.playCardPlace()
                            }
                            _uiState.update { it.copy(gameState = next) }
                            persistGame(next)
                            if (isBtHost) {
                                btManager.broadcast(BtMessageType.TURN_CHANGED, mapOf("turn" to next.currentTurn.name))
                                syncHostStateToAllGuests(next, cutEvent ?: lastHostTrumpCutEvent)
                            }
                        }
                    }

                    GamePhase.TRICK_COMPLETE -> {
                        _uiState.update { it.copy(isActionLocked = true, trickWinnerFlashSeat = state.lastTrickWinner) }
                        val winnerTeam = state.lastTrickWinner?.team ?: Team.TEAM_A
                        val myTeam = if (_uiState.value.isBluetoothMatch) _uiState.value.btMySeat.team else Team.TEAM_A
                        audioManager.playTrickWin(winnerTeam == myTeam)
                        syncHostStateToAllGuests(state)
                        delay(anim.trickHoldMs)
                        _uiState.update { it.copy(isSweepingTrick = true) }
                        delay(anim.trickSweepMs)

                        val next = engine.collectCompletedTrick(state)
                        lastHostTrumpCutEvent = null
                        _uiState.update {
                            it.copy(
                                gameState = next,
                                trickWinnerFlashSeat = null,
                                isSweepingTrick = false,
                                isActionLocked = false,
                                activeTrumpCutEvent = null
                            )
                        }
                        if (isBtHost) {
                            btManager.broadcast(
                                BtMessageType.SCORE_UPDATED,
                                mapOf(
                                    "scoreA" to next.scoreTeamA.toString(),
                                    "scoreB" to next.scoreTeamB.toString(),
                                    "tricksA" to next.tricksTeamA.toString(),
                                    "tricksB" to next.tricksTeamB.toString()
                                )
                            )
                            syncHostStateToAllGuests(next, null)
                        }
                        if (next.phase == GamePhase.HAND_COMPLETE) {
                            next.lastHandResult?.let { playHandResultAudioOnce(it) }
                            if (isBtHost) {
                                btManager.broadcast(
                                    BtMessageType.ROUND_FINISHED,
                                    mapOf("winnerTeam" to (next.lastHandResult?.winnerTeam?.name ?: Team.TEAM_A.name))
                                )
                            }
                            persistGame(next)
                            break
                        } else if (next.phase == GamePhase.MATCH_COMPLETE) {
                            if (isBtHost) btManager.broadcast(BtMessageType.GAME_FINISHED)
                            handleMatchCompleted(next)
                            break
                        } else {
                            persistGame(next)
                        }
                    }

                    GamePhase.HAND_COMPLETE -> {
                        _uiState.update { it.copy(isActionLocked = false) }
                        break
                    }

                    GamePhase.MATCH_COMPLETE -> {
                        handleMatchCompleted(state)
                        break
                    }
                }
            }
        }
    }

    private fun handleMatchCompleted(state: GameState) {
        val summary = ScoreManager.buildMatchSummary(
            teamAScore = state.scoreTeamA,
            teamBScore = state.scoreTeamB,
            handHistory = state.handHistory,
            matchStartTimeMillis = state.matchStartTimeMillis
        )
        val myTeam = if (_uiState.value.isBluetoothMatch) _uiState.value.btMySeat.team else Team.TEAM_A
        audioManager.playRoundComplete(summary.winnerTeam == myTeam)
        _uiState.update { it.copy(matchSummary = summary, isActionLocked = false) }
        if (!matchRecordedForCurrentGame) {
            matchRecordedForCurrentGame = true
            viewModelScope.launch {
                repository.recordCompletedMatch(state, summary)
            }
        }
    }

    // --- UI Dialog & Sheet Controls ---
    fun toggleLastTrickDialog(show: Boolean) {
        audioManager.playTap()
        _uiState.update { it.copy(showLastTrickDialog = show) }
    }

    fun toggleDifficultySheet(show: Boolean) {
        audioManager.playTap()
        _uiState.update { it.copy(showDifficultySheet = show) }
    }

    fun toggleWebVersionDialog(show: Boolean) {
        audioManager.playTap()
        _uiState.update { it.copy(showWebVersionDialog = show) }
    }

    fun toggleInGameMenu(show: Boolean) {
        audioManager.playTap()
        _uiState.update { it.copy(showInGameMenu = show) }
        if (show) {
            pauseTurnTimer()
        } else {
            resumeTurnTimerIfEligible()
        }
    }

    // --- 50-Second Authoritative Turn Timer Management ---
    private fun startTurnTimer(
        seat: PlayerSeat,
        initialRemainingMs: Long = TurnTimerState.TURN_DURATION_MS,
        authoritative: Boolean = !(_uiState.value.isBluetoothMatch && _uiState.value.btRole == BtLobbyRole.GUEST)
    ) {
        val ui = _uiState.value
        val state = ui.gameState ?: return
        if (ui.currentScreen != AppScreen.GAME || ui.btPausedByDisconnect || ui.showInGameMenu) {
            stopTurnTimer()
            return
        }
        if (!TurnAutoPlaySelector.shouldRunTimerForState(state, ui.isBluetoothMatch, ui.btRoomMode, ui.btAiReplacedSeats)) {
            stopTurnTimer()
            return
        }
        if (state.currentTurn != seat) return

        // Always cancel any existing timer before starting a new one (strict single-instance guarantee)
        turnTimerJob?.cancel()
        val myToken = ++turnTimerToken
        pausedTurnSeat = null
        pausedTurnRemainingMs = 0L

        val safeInitial = initialRemainingMs.coerceIn(0L, TurnTimerState.TURN_DURATION_MS)
        val deadlineMs = SystemClock.elapsedRealtime() + safeInitial
        _uiState.update {
            it.copy(
                turnTimer = TurnTimerState(
                    activeSeat = seat,
                    remainingMs = safeInitial,
                    totalMs = TurnTimerState.TURN_DURATION_MS,
                    isRunning = true
                )
            )
        }

        turnTimerJob = viewModelScope.launch {
            while (true) {
                val now = SystemClock.elapsedRealtime()
                val remaining = (deadlineMs - now).coerceAtLeast(0L)
                val snap = _uiState.value
                val curState = snap.gameState
                if (
                    turnTimerToken != myToken ||
                    snap.currentScreen != AppScreen.GAME ||
                    snap.btPausedByDisconnect ||
                    snap.showInGameMenu ||
                    curState == null ||
                    curState.phase != GamePhase.PLAYING ||
                    curState.currentTurn != seat
                ) {
                    return@launch
                }

                _uiState.update {
                    it.copy(
                        turnTimer = TurnTimerState(
                            activeSeat = seat,
                            remainingMs = remaining,
                            totalMs = TurnTimerState.TURN_DURATION_MS,
                            isRunning = remaining > 0L
                        )
                    )
                }

                if (remaining <= 0L) {
                    if (authoritative) {
                        handleTurnTimeout(seat, myToken)
                    }
                    return@launch
                }
                delay(TurnTimerState.TICK_INTERVAL_MS.coerceAtMost(remaining))
            }
        }
    }

    private fun pauseTurnTimer() {
        val timer = _uiState.value.turnTimer
        if (timer.isRunning && timer.activeSeat != null && timer.remainingMs > 0L) {
            pausedTurnSeat = timer.activeSeat
            pausedTurnRemainingMs = timer.remainingMs
        }
        turnTimerJob?.cancel()
        turnTimerJob = null
        turnTimerToken++
        _uiState.update { it.copy(turnTimer = TurnTimerState()) }
    }

    private fun resumeTurnTimerIfEligible() {
        val ui = _uiState.value
        val state = ui.gameState ?: return
        if (ui.currentScreen != AppScreen.GAME || ui.btPausedByDisconnect || ui.showInGameMenu) return
        if (!TurnAutoPlaySelector.shouldRunTimerForState(state, ui.isBluetoothMatch, ui.btRoomMode, ui.btAiReplacedSeats)) {
            stopTurnTimer()
            return
        }
        val authoritative = !(ui.isBluetoothMatch && ui.btRole == BtLobbyRole.GUEST)
        val resumeMs = if (pausedTurnSeat == state.currentTurn && pausedTurnRemainingMs > 0L) {
            pausedTurnRemainingMs
        } else {
            TurnTimerState.TURN_DURATION_MS
        }
        startTurnTimer(state.currentTurn, initialRemainingMs = resumeMs, authoritative = authoritative)
    }

    private fun stopTurnTimer() {
        pausedTurnSeat = null
        pausedTurnRemainingMs = 0L
        turnTimerJob?.cancel()
        turnTimerJob = null
        turnTimerToken++
        if (_uiState.value.turnTimer.isRunning || _uiState.value.turnTimer.activeSeat != null) {
            _uiState.update { it.copy(turnTimer = TurnTimerState()) }
        }
    }

    private fun handleTurnTimeout(expectedSeat: PlayerSeat, token: Long) {
        if (turnTimerToken != token) return
        val ui = _uiState.value
        val state = ui.gameState ?: return
        if (ui.isBluetoothMatch && ui.btRole == BtLobbyRole.GUEST) return
        if (ui.btPausedByDisconnect || ui.showInGameMenu || ui.currentScreen != AppScreen.GAME) return
        if (state.phase != GamePhase.PLAYING || state.currentTurn != expectedSeat) return

        val autoCard = TurnAutoPlaySelector.selectLegalCard(state, expectedSeat) ?: return
        showToast("زمان نوبت تمام شد — کارت به‌صورت خودکار بازی شد")
        executeHumanPlay(autoCard, isAutoPlay = true)
    }

    // --- Profile, Avatar & Settings Persistence via Jetpack DataStore ---
    fun updatePlayerName(name: String) {
        viewModelScope.launch {
            settingsStore.updatePlayerName(name)
            val clean = if (name.isBlank()) "" else name.trim().take(16)
            repository.updateProfile { it.copy(playerName = clean) }
        }
    }

    fun updatePresetAvatar(avatarId: Int) {
        audioManager.playTap()
        viewModelScope.launch {
            settingsStore.updateCustomAvatarPath(null)
            settingsStore.updateAvatarId(avatarId)
            repository.updateProfile { it.copy(avatarId = avatarId) }
        }
    }

    fun saveCustomAvatarPath(path: String) {
        audioManager.playTap()
        viewModelScope.launch {
            settingsStore.updateCustomAvatarPath(path)
        }
    }

    fun removeCustomAvatar() {
        audioManager.playTap()
        viewModelScope.launch {
            settingsStore.updateCustomAvatarPath(null)
        }
    }

    fun updateDifficulty(difficulty: Difficulty) {
        audioManager.playTap()
        viewModelScope.launch {
            settingsStore.updateDifficulty(difficulty)
            repository.updateProfile { it.copy(difficultyName = difficulty.name) }
        }
        _uiState.update { it.copy(showDifficultySheet = false) }
        if (_uiState.value.btRole == BtLobbyRole.HOST) {
            rebuildAndBroadcastRoomState()
        }
    }

    fun updateTargetMatchPoints(points: Int) {
        audioManager.playTap()
        viewModelScope.launch {
            settingsStore.updateTargetMatchPoints(points)
            repository.updateProfile { it.copy(targetMatchPoints = points.coerceIn(3, 11)) }
        }
    }

    fun updateTableTheme(theme: TableTheme) {
        audioManager.playTap()
        viewModelScope.launch { settingsStore.updateTableTheme(theme) }
    }

    fun updateCardTheme(theme: CardTheme) {
        audioManager.playTap()
        viewModelScope.launch { settingsStore.updateCardTheme(theme) }
    }

    fun updateCardBackTheme(theme: CardBackTheme) {
        audioManager.playTap()
        viewModelScope.launch { settingsStore.updateCardBackTheme(theme) }
    }

    fun resetCardBackDefault() {
        audioManager.playTap()
        viewModelScope.launch {
            settingsStore.updateCardBackTheme(CardBackTheme.DEFAULT)
            showToast("طرح پشت کارت به حالت پیش‌فرض بازگشت")
        }
    }

    fun resetAppearanceDefaults() {
        audioManager.playTap()
        viewModelScope.launch {
            settingsStore.resetAppearanceDefaults()
            showToast("ظاهر میز و کارت‌ها به حالت اولیه بازگشت")
        }
    }

    fun toggleSound() {
        val next = !settingsState.value.soundEnabled
        viewModelScope.launch { settingsStore.setSoundEnabled(next) }
    }

    fun toggleMusic() {
        val next = !settingsState.value.musicEnabled
        viewModelScope.launch { settingsStore.setMusicEnabled(next) }
    }

    fun toggleSingleTapPlay() {
        audioManager.playTap()
        val next = !settingsState.value.singleTapPlay
        viewModelScope.launch { settingsStore.setSingleTapPlay(next) }
    }

    fun updateAnimationSpeed(speed: Float) {
        viewModelScope.launch { settingsStore.updateAnimationSpeed(speed) }
    }

    fun toggleTrumpCutEffect() {
        audioManager.playTap()
        val next = !settingsState.value.trumpCutEffectEnabled
        viewModelScope.launch { settingsStore.setTrumpCutEffectEnabled(next) }
    }

    fun toggleHapticFeedback() {
        audioManager.playTap()
        val next = !settingsState.value.hapticFeedbackEnabled
        viewModelScope.launch { settingsStore.setHapticFeedbackEnabled(next) }
    }

    fun toggleTrumpCutSound() {
        audioManager.playTap()
        val next = !settingsState.value.trumpCutSoundEnabled
        viewModelScope.launch { settingsStore.setTrumpCutSoundEnabled(next) }
    }

    fun updateAnimationIntensity(intensity: Float) {
        viewModelScope.launch { settingsStore.updateAnimationIntensity(intensity) }
    }

    fun toggleReducedMotion() {
        audioManager.playTap()
        val next = !settingsState.value.reducedMotionEnabled
        viewModelScope.launch { settingsStore.setReducedMotionEnabled(next) }
    }

    fun toggleEnableNers() {
        audioManager.playTap()
        val next = !settingsState.value.enableNers
        viewModelScope.launch {
            settingsStore.setEnableNers(next)
            if (_uiState.value.btRole == BtLobbyRole.HOST && !_uiState.value.isBluetoothMatch) {
                rebuildAndBroadcastRoomState()
            }
        }
    }

    fun toggleEnableAceNers() {
        audioManager.playTap()
        val next = !settingsState.value.enableAceNers
        viewModelScope.launch {
            settingsStore.setEnableAceNers(next)
            if (_uiState.value.btRole == BtLobbyRole.HOST && !_uiState.value.isBluetoothMatch) {
                rebuildAndBroadcastRoomState()
            }
        }
    }

    fun toggleEnableSers() {
        audioManager.playTap()
        val next = !settingsState.value.enableSers
        viewModelScope.launch {
            settingsStore.setEnableSers(next)
            if (_uiState.value.btRole == BtLobbyRole.HOST && !_uiState.value.isBluetoothMatch) {
                rebuildAndBroadcastRoomState()
            }
        }
    }

    // --- In-Game 3D Emoji Reactions (Purely Cosmetic, 2s Anti-Spam Cooldown) ---
    fun toggleReactionPicker(show: Boolean) {
        audioManager.playTap()
        val now = System.currentTimeMillis()
        val mySeat = if (_uiState.value.isBluetoothMatch) _uiState.value.btMySeat else PlayerSeat.SOUTH
        val rem = reactionCooldownTracker.remainingCooldownMs("local_${mySeat.name}", now)
        _uiState.update {
            it.copy(
                showReactionPicker = show,
                reactionCooldownRemainingMs = rem
            )
        }
        if (show && rem > 0L) startCooldownTicker("local_${mySeat.name}")
    }

    fun sendReaction(reaction: ReactionType) {
        val ui = _uiState.value
        val mySeat = if (ui.isBluetoothMatch) ui.btMySeat else PlayerSeat.SOUTH
        val senderKey = "local_${mySeat.name}"
        val now = System.currentTimeMillis()
        val eventId = "rx_${mySeat.name}_${now}_${Random.nextInt(1000, 9999)}"
        val remaining = reactionCooldownTracker.remainingCooldownMs(senderKey, now)

        if (remaining > 0L) {
            _uiState.update { it.copy(reactionCooldownRemainingMs = remaining) }
            showToast("لطفاً پیش از ارسال واکنش بعدی کمی صبر کنید")
            startCooldownTicker(senderKey)
            return
        }

        val effectivePlayerId = settingsState.value.playerName.ifBlank { "player_${mySeat.name}" }
        val accepted = displayIncomingReaction(
            senderKey = senderKey,
            seat = mySeat,
            playerId = effectivePlayerId,
            reactionId = reaction.id,
            eventId = eventId,
            timestampMs = now
        )
        if (!accepted) return

        audioManager.playEmojiSelect()
        _uiState.update {
            it.copy(
                showReactionPicker = false,
                reactionCooldownRemainingMs = ReactionCooldownTracker.DEFAULT_COOLDOWN_MS
            )
        }
        startCooldownTicker(senderKey)

        // Sync across Bluetooth without altering game state or turn order
        if (ui.isBluetoothMatch) {
            val payload = PlayerReactionPayload(
                playerId = effectivePlayerId,
                seat = mySeat,
                reactionId = reaction.id,
                timestamp = now,
                eventId = eventId
            ).toPayload()
            if (ui.btRole == BtLobbyRole.HOST) {
                btManager.broadcast(BtMessageType.PLAYER_REACTION, payload)
            } else {
                btManager.send(BtMessageType.PLAYER_REACTION, payload)
            }
        }
    }

    private fun displayIncomingReaction(
        senderKey: String,
        seat: PlayerSeat,
        playerId: String,
        reactionId: String,
        eventId: String,
        timestampMs: Long
    ): Boolean {
        val type = reactionCooldownTracker.recordIfAllowed(senderKey, eventId, reactionId, timestampMs) ?: return false
        val active = ActiveReaction(
            eventId = eventId,
            seat = seat,
            playerId = playerId,
            reaction = type,
            timestampMs = timestampMs
        )
        _uiState.update { current ->
            current.copy(activeReactions = current.activeReactions + (seat to active))
        }
        reactionClearJobs[seat]?.cancel()
        reactionClearJobs[seat] = viewModelScope.launch {
            delay(2350L)
            _uiState.update { current ->
                if (current.activeReactions[seat]?.eventId == eventId) {
                    current.copy(activeReactions = current.activeReactions - seat)
                } else {
                    current
                }
            }
        }
        return true
    }

    private fun startCooldownTicker(senderKey: String) {
        cooldownTickJob?.cancel()
        cooldownTickJob = viewModelScope.launch {
            while (true) {
                val rem = reactionCooldownTracker.remainingCooldownMs(senderKey, System.currentTimeMillis())
                _uiState.update { it.copy(reactionCooldownRemainingMs = rem) }
                if (rem <= 0L) break
                delay(200L)
            }
        }
    }

    private fun triggerTrumpCutEffect(event: TrumpCutEvent) {
        if (!seenTrumpCutEventIds.add(event.eventId)) return
        while (seenTrumpCutEventIds.size > 128) {
            val first = seenTrumpCutEventIds.iterator().next()
            seenTrumpCutEventIds.remove(first)
        }

        val settings = settingsState.value
        if (settings.trumpCutSoundEnabled) {
            audioManager.playTrumpCut()
        } else {
            audioManager.playCardPlace()
        }

        if (!settings.trumpCutEffectEnabled) return

        trumpCutJob?.cancel()
        trumpCutJob = viewModelScope.launch {
            _uiState.update { it.copy(activeTrumpCutEvent = event) }
            delay(animationController().trumpCutEffectMs)
            _uiState.update { current ->
                if (current.activeTrumpCutEvent?.eventId == event.eventId) {
                    current.copy(activeTrumpCutEvent = null)
                } else {
                    current
                }
            }
        }
    }

    private fun playHandResultAudioOnce(result: HandResult) {
        val eventId = TrumpCutDetector.buildHandResultEventId(result)
        if (!seenHandResultEventIds.add(eventId)) return
        while (seenHandResultEventIds.size > 64) {
            val first = seenHandResultEventIds.iterator().next()
            seenHandResultEventIds.remove(first)
        }
        val myTeam = if (_uiState.value.isBluetoothMatch) _uiState.value.btMySeat.team else Team.TEAM_A
        when {
            result.isHakemKot -> audioManager.playHakemKot()
            result.isKot -> audioManager.playKot()
            else -> audioManager.playRoundComplete(result.winnerTeam == myTeam)
        }
    }

    private fun triggerHakemCeremonyOnce(
        eventId: String,
        hakemSeat: PlayerSeat,
        hakemName: String,
        handNumber: Int
    ) {
        if (eventId.isBlank() || !seenHakemEventIds.add(eventId)) return
        while (seenHakemEventIds.size > 64) {
            val first = seenHakemEventIds.iterator().next()
            seenHakemEventIds.remove(first)
        }
        val event = HakemCeremonyEvent(
            eventId = eventId,
            hakemSeat = hakemSeat,
            hakemName = hakemName,
            handNumber = handNumber
        )
        hakemCeremonyJob?.cancel()
        hakemCeremonyJob = viewModelScope.launch {
            _uiState.update { it.copy(activeHakemCeremony = event) }
            delay(animationController().hakemCeremonyMs)
            _uiState.update { cur ->
                if (cur.activeHakemCeremony?.eventId == eventId) {
                    cur.copy(activeHakemCeremony = null)
                } else cur
            }
        }
    }

    private fun resetTransientEffectState() {
        trumpCutJob?.cancel()
        hakemCeremonyJob?.cancel()
        cooldownTickJob?.cancel()
        reactionClearJobs.values.forEach { it.cancel() }
        reactionClearJobs.clear()
        reactionCooldownTracker.reset()
        seenTrumpCutEventIds.clear()
        seenHandResultEventIds.clear()
        seenHakemEventIds.clear()
        lastHostTrumpCutEvent = null
        lastHostHakemEventId = null
        _uiState.update { it.copy(activeHakemCeremony = null) }
    }

    fun clearSavedGame() {
        audioManager.playTap()
        viewModelScope.launch {
            repository.clearSavedSnapshot()
            showToast("بازی ذخیره‌شده پاک شد")
        }
    }

    fun resetAllStats() {
        audioManager.playTap()
        viewModelScope.launch {
            repository.resetStats()
            showToast("آمار و رکوردها بازنشانی شد")
        }
    }

    private fun persistCurrentGameAsync() {
        val state = _uiState.value.gameState ?: return
        if (_uiState.value.isBluetoothMatch && _uiState.value.btRole == BtLobbyRole.GUEST) return
        if (state.phase != GamePhase.MATCH_COMPLETE) {
            persistGame(state)
        }
    }

    private fun persistGame(state: GameState) {
        if (state.phase == GamePhase.MATCH_COMPLETE) return
        if (_uiState.value.isBluetoothMatch && _uiState.value.btRole == BtLobbyRole.GUEST) return
        val serialized = engine.serializeSnapshot(state)
        viewModelScope.launch { repository.saveGameSnapshot(state, serialized) }
    }

    private fun flashHokmBanner(suit: Suit) {
        bannerJob?.cancel()
        bannerJob = viewModelScope.launch {
            _uiState.update { it.copy(hokmBannerSuit = suit) }
            delay(animationController().bannerDurationMs)
            _uiState.update { it.copy(hokmBannerSuit = null) }
        }
    }

    private fun showToast(message: String) {
        toastJob?.cancel()
        toastJob = viewModelScope.launch {
            _uiState.update { it.copy(transientToast = message) }
            delay(2000L)
            _uiState.update { it.copy(transientToast = null) }
        }
    }

    override fun onCleared() {
        super.onCleared()
        flowJob?.cancel()
        stopTurnTimer()
        btSeatGraceJobs.values.forEach { it.cancel() }
        btReconnectNoticeClearJob?.cancel()
        bannerJob?.cancel()
        hakemCeremonyJob?.cancel()
        toastJob?.cancel()
        trumpCutJob?.cancel()
        cooldownTickJob?.cancel()
        reactionClearJobs.values.forEach { it.cancel() }
        btManager.release()
        audioManager.release()
    }
}
