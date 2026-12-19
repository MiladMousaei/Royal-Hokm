package com.example.hokm.ui

import android.app.Application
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
import com.example.hokm.bluetooth.BtRoomMode
import com.example.hokm.bluetooth.BtRoomPlayer
import com.example.hokm.bluetooth.BtRoomState
import com.example.hokm.bluetooth.DiscoveredDeviceItem
import com.example.hokm.bluetooth.HostMoveValidator
import com.example.hokm.bluetooth.IncomingBtMessage
import com.example.hokm.bluetooth.PlayerReactionPayload
import com.example.hokm.bluetooth.ProjectedGameSnapshot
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

data class HokmUiState(
    val currentScreen: AppScreen = AppScreen.SPLASH,
    val gameState: GameState? = null,
    val selectedCard: Card? = null,
    val isActionLocked: Boolean = false,
    val showLastTrickDialog: Boolean = false,
    val showDifficultySheet: Boolean = false,
    val showInGameMenu: Boolean = false,
    val matchSummary: MatchSummary? = null,
    val hokmBannerSuit: Suit? = null,
    val trickWinnerFlashSeat: PlayerSeat? = null,
    val isSweepingTrick: Boolean = false,
    val transientToast: String? = null,
    // --- Bluetooth Classic Multiplayer State (2P+2AI and 4P Real) ---
    val isBluetoothMatch: Boolean = false,
    val btRole: BtLobbyRole = BtLobbyRole.NONE,
    val btRoomMode: BtRoomMode = BtRoomMode.TWO_PLAYER_AI,
    val btRoomName: String = "اتاق حکم رویال",
    val btRoomState: BtRoomState? = null,
    val btRemoteAvatarBitmaps: Map<PlayerSeat, Bitmap> = emptyMap(),
    val btMySeat: PlayerSeat = PlayerSeat.SOUTH,
    val btHandCountsOverride: Map<PlayerSeat, Int>? = null,
    val btOnlineSeats: Set<PlayerSeat> = emptySet(),
    val btPausedByDisconnect: Boolean = false,
    val btDisconnectMessage: String? = null,
    // --- Advanced Gameplay Effects State (Reactions & Trump Cut) ---
    val showReactionPicker: Boolean = false,
    val reactionCooldownRemainingMs: Long = 0L,
    val activeReactions: Map<PlayerSeat, ActiveReaction> = emptyMap(),
    val activeTrumpCutEvent: TrumpCutEvent? = null,
    // --- 50-Second Player Turn Timer ---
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
    val btPeerNameState: StateFlow<String?> = btManager.peerDeviceName

    private val _uiState = MutableStateFlow(HokmUiState())
    val uiState: StateFlow<HokmUiState> = _uiState.asStateFlow()

    // Authoritative Host-side client <-> seat bindings (never trusted from remote payload)
    private val btClientToSeat = mutableMapOf<String, PlayerSeat>()
    private val btSeatToClient = mutableMapOf<PlayerSeat, String>()
    private val btSeatMeta = mutableMapOf<PlayerSeat, BtRoomPlayer>()

    private var flowJob: Job? = null
    private var bannerJob: Job? = null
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
    private var lastHostTrumpCutEvent: TrumpCutEvent? = null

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
                                "avatarId" to settings.avatarId.toString()
                            )
                            if (!avatarB64.isNullOrBlank()) payload["avatarB64"] = avatarB64
                            btManager.send(
                                type = if (ui.isBluetoothMatch) BtMessageType.RECONNECT else BtMessageType.JOIN_GAME,
                                payload = payload
                            )
                        }
                    }
                    BtConnectionStatus.DISCONNECTED -> {
                        if (ui.btRole == BtLobbyRole.GUEST && ui.isBluetoothMatch && ui.currentScreen == AppScreen.GAME) {
                            flowJob?.cancel()
                            stopTurnTimer()
                            _uiState.update {
                                it.copy(
                                    btPausedByDisconnect = true,
                                    isActionLocked = true,
                                    btDisconnectMessage = "ارتباط با میزبان قطع شد. وضعیت بازی ذخیره شده است — برای ادامه دوباره متصل شوید."
                                )
                            }
                            showToast("ارتباط با میزبان قطع شد — بازی متوقف شد")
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
                        // Actual seat assignment happens upon JOIN_GAME / RECONNECT frame carrying profile data
                        Unit
                    }
                    is BtClientEvent.Disconnected -> {
                        val seat = btClientToSeat.remove(event.clientId)
                        if (seat != null) {
                            btSeatToClient.remove(seat)
                            val existing = btSeatMeta[seat]
                            if (existing != null) {
                                btSeatMeta[seat] = existing.copy(connected = false)
                            }
                            rebuildAndBroadcastRoomState()
                            if (ui.isBluetoothMatch && ui.currentScreen == AppScreen.GAME) {
                                flowJob?.cancel()
                                stopTurnTimer()
                                val droppedName = existing?.name ?: event.deviceName
                                _uiState.update {
                                    it.copy(
                                        btOnlineSeats = activeOnlineSeats(),
                                        btPausedByDisconnect = true,
                                        isActionLocked = true,
                                        btDisconnectMessage = "ارتباط با «$droppedName» قطع شد. بازی ذخیره و متوقف شده است — پس از اتصال مجدد از همین مرحله ادامه می‌یابد."
                                    )
                                }
                                showToast("اتصال $droppedName قطع شد — بازی متوقف شد")
                                persistCurrentGameAsync()
                                btManager.resumeHostAcceptingIfNeeded()
                            }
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
                _uiState.update { current ->
                    val updatedBmps = current.btRemoteAvatarBitmaps.toMutableMap()
                    if (hostBmp != null) updatedBmps[PlayerSeat.SOUTH] = hostBmp
                    current.copy(
                        btMySeat = assignedSeat ?: current.btMySeat,
                        btRoomMode = mode ?: current.btRoomMode,
                        btRemoteAvatarBitmaps = updatedBmps
                    )
                }
            }

            BtMessageType.JOIN_GAME -> {
                if (ui.btRole != BtLobbyRole.HOST) return
                val guestName = env.payload["name"]?.takeIf { it.isNotBlank() } ?: "بازیکن بلوتوثی"
                val guestAvatar = (env.payload["avatarId"]?.toIntOrNull() ?: 1).coerceIn(0, PlayerManager.avatarOptions.lastIndex)
                val guestBmp = AvatarStorageManager.decodeBtBase64(env.payload["avatarB64"])

                val seat = assignOrFindSeatForClient(clientId, ui.btRoomMode) ?: run {
                    btManager.sendTo(clientId, BtMessageType.ERROR_REJECT, mapOf("reason" to "ظرفیت اتاق تکمیل است"))
                    return
                }

                btSeatMeta[seat] = BtRoomPlayer(
                    seat = seat,
                    name = guestName,
                    avatarId = guestAvatar,
                    connected = true,
                    isHost = false,
                    isAi = false,
                    clientId = clientId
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
                    val reply = mutableMapOf(
                        "name" to settings.playerName,
                        "avatarId" to settings.avatarId.toString(),
                        "assignedSeat" to seat.name,
                        "roomMode" to _uiState.value.btRoomMode.name,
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
                    btManager.markInGame()
                    _uiState.update {
                        it.copy(
                            isBluetoothMatch = true,
                            btMySeat = assignedSeat ?: it.btMySeat,
                            btPausedByDisconnect = false,
                            btDisconnectMessage = null,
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
                    if (!HostMoveValidator.validateGuestHokmChoice(state, senderSeat)) {
                        btManager.sendTo(clientId, BtMessageType.ERROR_REJECT, mapOf("reason" to "انتخاب حکم در این نوبت مجاز نیست"))
                        return
                    }
                    val suit = runCatching { Suit.valueOf(env.payload.getValue("suit")) }.getOrNull() ?: return
                    audioManager.playHokmSelected()
                    val next = engine.selectHokm(state, suit)
                    _uiState.update { it.copy(gameState = next) }
                    flashHokmBanner(suit)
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
                    val card = runCatching { Card.fromId(env.payload.getValue("card")) }.getOrNull() ?: return
                    if (!HostMoveValidator.validateGuestCardPlay(state, senderSeat, card)) {
                        btManager.sendTo(clientId, BtMessageType.ERROR_REJECT, mapOf("reason" to "حرکت غیرمجاز توسط میزبان رد شد"))
                        return
                    }
                    stopTurnTimer()
                    val hokm = state.hokmSuit
                    val cutEvent = if (hokm != null) {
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
                    val seat = assignOrFindSeatForClient(clientId, ui.btRoomMode) ?: return
                    val guestName = env.payload["name"]?.takeIf { it.isNotBlank() }
                    val guestAvatar = env.payload["avatarId"]?.toIntOrNull()
                    val guestBmp = AvatarStorageManager.decodeBtBase64(env.payload["avatarB64"])
                    val prev = btSeatMeta[seat]
                    btSeatMeta[seat] = BtRoomPlayer(
                        seat = seat,
                        name = guestName ?: prev?.name ?: ui.btRoomMode.seatLabel(seat),
                        avatarId = guestAvatar ?: prev?.avatarId ?: (seat.ordinal % 5),
                        connected = true,
                        isHost = false,
                        isAi = false,
                        clientId = clientId
                    )

                    val online = activeOnlineSeats()
                    val allHumansBack = ui.btRoomMode.remoteSeats.all { it in online }
                    _uiState.update { current ->
                        val updatedBmps = current.btRemoteAvatarBitmaps.toMutableMap()
                        if (guestBmp != null) updatedBmps[seat] = guestBmp
                        current.copy(
                            btRemoteAvatarBitmaps = updatedBmps,
                            btOnlineSeats = online,
                            btPausedByDisconnect = !allHumansBack,
                            btDisconnectMessage = if (allHumansBack) null else "در انتظار اتصال مجدد سایر بازیکنان..."
                        )
                    }
                    rebuildAndBroadcastRoomState()
                    if (allHumansBack) {
                        btManager.markInGame()
                        syncHostStateToAllGuests(ui.gameState)
                        showToast("همه بازیکنان دوباره متصل شدند — ادامه بازی!")
                        advanceGameFlow()
                    } else {
                        syncHostStateToAllGuests(ui.gameState)
                    }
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
                showToast(env.payload["reason"] ?: "حرکت توسط میزبان رد شد")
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

            BtMessageType.HEARTBEAT -> Unit
        }
    }

    private fun assignOrFindSeatForClient(clientId: String, mode: BtRoomMode): PlayerSeat? {
        btClientToSeat[clientId]?.let { return it }
        // Re-bind to a previously disconnected seat if the same phone reconnects
        val disconnectedMatch = btSeatMeta.entries.firstOrNull { (seat, meta) ->
            seat in mode.remoteSeats && !meta.connected && meta.clientId == clientId
        }?.key
        val freeSeat = disconnectedMatch ?: mode.remoteSeats.firstOrNull { it !in btSeatToClient } ?: return null
        btClientToSeat[clientId] = freeSeat
        btSeatToClient[freeSeat] = clientId
        return freeSeat
    }

    private fun activeOnlineSeats(): Set<PlayerSeat> {
        val set = mutableSetOf(PlayerSeat.SOUTH)
        set.addAll(btSeatToClient.keys)
        return set
    }

    private fun rebuildAndBroadcastRoomState() {
        val ui = _uiState.value
        val settings = settingsState.value
        val hostName = settings.playerName.ifBlank { "میزبان" }
        val mode = ui.btRoomMode

        val players = when (mode) {
            BtRoomMode.TWO_PLAYER_AI -> listOf(
                BtRoomPlayer(PlayerSeat.SOUTH, hostName, settings.avatarId, connected = true, isHost = true),
                BtRoomPlayer(PlayerSeat.NORTH, "هم‌تیمی هوشمند", 3, connected = true, isAi = true),
                btSeatMeta[PlayerSeat.EAST] ?: BtRoomPlayer(PlayerSeat.EAST, "در انتظار بازیکن ۲...", 1, connected = false),
                BtRoomPlayer(PlayerSeat.WEST, "حریف هوشمند", 2, connected = true, isAi = true)
            )
            BtRoomMode.FOUR_PLAYER_REAL -> listOf(
                BtRoomPlayer(PlayerSeat.SOUTH, hostName, settings.avatarId, connected = true, isHost = true),
                btSeatMeta[PlayerSeat.WEST] ?: BtRoomPlayer(PlayerSeat.WEST, "در انتظار بازیکن ۲...", 1, connected = false),
                btSeatMeta[PlayerSeat.NORTH] ?: BtRoomPlayer(PlayerSeat.NORTH, "در انتظار بازیکن ۳...", 3, connected = false),
                btSeatMeta[PlayerSeat.EAST] ?: BtRoomPlayer(PlayerSeat.EAST, "در انتظار بازیکن ۴...", 4, connected = false)
            )
        }

        val roomState = BtRoomState(
            roomMode = mode,
            roomName = ui.btRoomName.ifBlank { "اتاق حکم رویال" },
            hostName = hostName,
            difficulty = settings.difficulty,
            players = players
        )
        _uiState.update { it.copy(btRoomState = roomState, btOnlineSeats = activeOnlineSeats()) }
        if (ui.btRole == BtLobbyRole.HOST) {
            btManager.broadcast(BtMessageType.ROOM_STATE, roomState.toPayload())
        }
    }

    private fun applyGuestProjection(projected: ProjectedGameSnapshot) {
        val prevHokm = _uiState.value.gameState?.hokmSuit
        val seatProfiles = PlayerSeat.entries.associateWith { seat ->
            val isHumanSeat = projected.roomMode == BtRoomMode.FOUR_PLAYER_REAL ||
                seat == projected.viewerSeat ||
                seat == PlayerSeat.SOUTH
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

        if (prevHokm == null && projected.hokmSuit != null) {
            audioManager.playHokmSelected()
            flashHokmBanner(projected.hokmSuit)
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
            projected.currentTurn == projected.viewerSeat

        _uiState.update {
            it.copy(
                currentScreen = AppScreen.GAME,
                isBluetoothMatch = true,
                gameState = rendered,
                btRoomMode = projected.roomMode,
                btMySeat = projected.viewerSeat,
                btHandCountsOverride = projected.handCounts,
                btOnlineSeats = projected.onlineSeats.ifEmpty { setOf(PlayerSeat.SOUTH, projected.viewerSeat) },
                btPausedByDisconnect = false,
                btDisconnectMessage = null,
                isActionLocked = !myTurnNow,
                trickWinnerFlashSeat = if (projected.phase == GamePhase.TRICK_COMPLETE) projected.lastTrickWinner else null,
                matchSummary = summary
            )
        }

        // Sync display-only timer on Bluetooth Guests (Host remains the sole authority for timeout auto-play)
        if (TurnAutoPlaySelector.shouldRunTimerForState(rendered, isBluetoothMatch = true, btRoomMode = projected.roomMode)) {
            val syncedRemaining = projected.turnRemainingMs ?: TurnTimerState.TURN_DURATION_MS
            startTurnTimer(seat = rendered.currentTurn, initialRemainingMs = syncedRemaining, authoritative = false)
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
        btSeatToClient.forEach { (seat, clientId) ->
            val projected = ProjectedGameSnapshot.fromHostState(
                state = state,
                recipientSeat = seat,
                pairing = BtMatchPairing.COMPETITIVE,
                roomMode = ui.btRoomMode,
                onlineSeats = online,
                lastTrumpCutEvent = trumpCutEvent,
                turnRemainingMs = syncedTimerMs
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

    fun selectBtRoomMode(mode: BtRoomMode) {
        audioManager.playTap()
        if (_uiState.value.btRoomMode == mode) return
        btClientToSeat.clear()
        btSeatToClient.clear()
        btSeatMeta.clear()
        _uiState.update {
            it.copy(
                btRoomMode = mode,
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
            if (btManager.startHostRoom(maxClients = mode.maxRemoteClients)) {
                rebuildAndBroadcastRoomState()
            }
        }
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
        val mode = _uiState.value.btRoomMode
        _uiState.update {
            it.copy(
                btRole = BtLobbyRole.HOST,
                btRemoteAvatarBitmaps = emptyMap()
            )
        }
        if (btManager.startHostRoom(maxClients = mode.maxRemoteClients)) {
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
        _uiState.update {
            it.copy(
                btRole = BtLobbyRole.GUEST,
                btRemoteAvatarBitmaps = emptyMap(),
                btRoomState = null
            )
        }
        btManager.startDiscovery()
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
            showToast("تا تکمیل تمام بازیکنان (${ui.btRoomMode.capacity} نفر) امکان شروع بازی وجود ندارد")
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

        val seatProfiles = baseProfiles.toMutableMap().apply {
            put(PlayerSeat.SOUTH, SeatProfile(PlayerSeat.SOUTH, settings.playerName.ifBlank { "بازیکن ۱" }, settings.avatarId, isHuman = true))
            if (isFourPlayer) {
                // ZERO AI players: Player 1 (SOUTH) & Player 3 (NORTH) vs Player 2 (WEST) & Player 4 (EAST)
                for (seat in listOf(PlayerSeat.WEST, PlayerSeat.NORTH, PlayerSeat.EAST)) {
                    val meta = btSeatMeta[seat]
                    put(seat, SeatProfile(seat, meta?.name ?: ui.btRoomMode.seatLabel(seat), meta?.avatarId ?: (seat.ordinal % 5), isHuman = true))
                }
            } else {
                // 2P + 2AI: Host (SOUTH) + AI (NORTH) vs Guest (EAST) + AI (WEST)
                val eastMeta = btSeatMeta[PlayerSeat.EAST]
                put(PlayerSeat.EAST, SeatProfile(PlayerSeat.EAST, eastMeta?.name ?: "بازیکن ۲", eastMeta?.avatarId ?: 1, isHuman = true))
                put(PlayerSeat.NORTH, baseProfiles.getValue(PlayerSeat.NORTH).copy(isHuman = false))
                put(PlayerSeat.WEST, baseProfiles.getValue(PlayerSeat.WEST).copy(isHuman = false))
            }
        }

        val initial = engine.createNewMatch(
            gameMode = GameMode.BLUETOOTH_MULTIPLAYER,
            difficulty = difficulty,
            targetMatchPoints = settings.targetMatchPoints,
            seatProfiles = seatProfiles
        )

        btManager.markInGame()
        btSeatToClient.forEach { (seat, clientId) ->
            btManager.sendTo(
                clientId,
                BtMessageType.START_GAME,
                mapOf(
                    "pairing" to BtMatchPairing.COMPETITIVE.name,
                    "roomMode" to ui.btRoomMode.name,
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
                btPausedByDisconnect = false,
                btDisconnectMessage = null,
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

    fun leaveBluetoothSession() {
        audioManager.playTap()
        flowJob?.cancel()
        stopTurnTimer()
        btManager.disconnectAndReset()
        btClientToSeat.clear()
        btSeatToClient.clear()
        btSeatMeta.clear()
        _uiState.update {
            it.copy(
                currentScreen = AppScreen.MENU,
                isBluetoothMatch = false,
                btRole = BtLobbyRole.NONE,
                btRoomState = null,
                btRemoteAvatarBitmaps = emptyMap(),
                btHandCountsOverride = null,
                btOnlineSeats = emptySet(),
                btPausedByDisconnect = false,
                btDisconnectMessage = null,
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
            current.showInGameMenu -> _uiState.update { it.copy(showInGameMenu = false) }
            current.currentScreen == AppScreen.BLUETOOTH_LOBBY -> {
                btManager.disconnectAndReset()
                btClientToSeat.clear()
                btSeatToClient.clear()
                btSeatMeta.clear()
                _uiState.update {
                    it.copy(
                        currentScreen = AppScreen.MENU,
                        btRole = BtLobbyRole.NONE,
                        btRoomState = null,
                        btRemoteAvatarBitmaps = emptyMap()
                    )
                }
            }
            current.currentScreen == AppScreen.GAME -> {
                flowJob?.cancel()
                stopTurnTimer()
                persistCurrentGameAsync()
                if (current.isBluetoothMatch) {
                    btManager.disconnectAndReset()
                    btClientToSeat.clear()
                    btSeatToClient.clear()
                    btSeatMeta.clear()
                }
                _uiState.update {
                    it.copy(
                        currentScreen = AppScreen.MENU,
                        isBluetoothMatch = false,
                        btHandCountsOverride = null,
                        btOnlineSeats = emptySet(),
                        btPausedByDisconnect = false,
                        btDisconnectMessage = null
                    )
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
            seatProfiles = profiles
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
        val ui = _uiState.value
        val state = ui.gameState ?: return
        if (ui.isActionLocked || ui.btPausedByDisconnect) return
        if (state.phase != GamePhase.CHOOSING_HOKM) return

        if (ui.isBluetoothMatch && ui.btRole == BtLobbyRole.GUEST) {
            if (state.currentTurn != ui.btMySeat) return
            audioManager.playHokmSelected()
            btManager.send(BtMessageType.CHOOSE_HOKM, mapOf("suit" to suit.name))
            _uiState.update { it.copy(isActionLocked = true) }
            return
        }

        if (!state.isHumanTurn() || (ui.isBluetoothMatch && state.currentTurn != PlayerSeat.SOUTH)) return

        audioManager.playHokmSelected()
        val updated = engine.selectHokm(state, suit)
        _uiState.update { it.copy(gameState = updated, selectedCard = null, isActionLocked = true) }
        flashHokmBanner(suit)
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
        val cutEvent = if (hokm != null) {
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
                        repeat(3) {
                            audioManager.playCardDeal()
                            delay(anim.dealInitialMs / 3)
                        }
                        val next = engine.finishInitialDeal(state)
                        _uiState.update { it.copy(gameState = next, isActionLocked = false) }
                        persistGame(next)
                        syncHostStateToAllGuests(next)
                    }

                    GamePhase.CHOOSING_HOKM -> {
                        if (isBtHost && state.currentTurn in remoteSeats) {
                            _uiState.update { it.copy(isActionLocked = true) }
                            syncHostStateToAllGuests(state)
                            break
                        }
                        if (state.isHumanTurn()) {
                            _uiState.update { it.copy(isActionLocked = false) }
                            break
                        } else {
                            // Only reached when seat is an AI (Single Player or 2P+2AI)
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
                        repeat(4) {
                            audioManager.playCardDeal()
                            delay(anim.dealRemainingMs / 4)
                        }
                        val next = engine.finishRemainingDeal(state)
                        _uiState.update { it.copy(gameState = next, isActionLocked = false) }
                        persistGame(next)
                        syncHostStateToAllGuests(next)
                    }

                    GamePhase.PLAYING -> {
                        if (isBtHost && state.currentTurn in remoteSeats) {
                            _uiState.update { it.copy(isActionLocked = true) }
                            startTurnTimer(state.currentTurn)
                            syncHostStateToAllGuests(state)
                            break
                        }
                        if (state.isHumanTurn()) {
                            _uiState.update { it.copy(isActionLocked = false) }
                            startTurnTimer(state.currentTurn)
                            if (isBtHost) syncHostStateToAllGuests(state)
                            break
                        } else {
                            // Only reached when seat is an AI (NEVER in 4P real Bluetooth mode!)
                            stopTurnTimer()
                            _uiState.update { it.copy(isActionLocked = true) }
                            delay(anim.aiThinkBaseMs + Random.nextLong(anim.aiThinkVarianceMs))

                            val hokm = state.hokmSuit ?: break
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
                                hakemSeat = state.hakemSeat
                            )
                            val cutEvent = TrumpCutDetector.detectTrumpCut(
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
                        audioManager.playTrickWin(winnerTeam == Team.TEAM_A)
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
        audioManager.playRoundComplete(summary.winnerTeam == Team.TEAM_A)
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
        if (!TurnAutoPlaySelector.shouldRunTimerForState(state, ui.isBluetoothMatch, ui.btRoomMode)) {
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
        if (!TurnAutoPlaySelector.shouldRunTimerForState(state, ui.isBluetoothMatch, ui.btRoomMode)) {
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
        when {
            result.isHakemKot -> audioManager.playHakemKot()
            result.isKot -> audioManager.playKot()
            else -> audioManager.playRoundComplete(result.winnerTeam == Team.TEAM_A)
        }
    }

    private fun resetTransientEffectState() {
        trumpCutJob?.cancel()
        cooldownTickJob?.cancel()
        reactionClearJobs.values.forEach { it.cancel() }
        reactionClearJobs.clear()
        reactionCooldownTracker.reset()
        seenTrumpCutEventIds.clear()
        seenHandResultEventIds.clear()
        lastHostTrumpCutEvent = null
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
        bannerJob?.cancel()
        toastJob?.cancel()
        trumpCutJob?.cancel()
        cooldownTickJob?.cancel()
        reactionClearJobs.values.forEach { it.cancel() }
        btManager.release()
        audioManager.release()
    }
}
