package com.example.hokm.bluetooth

import com.example.hokm.engine.Card
import com.example.hokm.engine.Difficulty
import com.example.hokm.engine.GamePhase
import com.example.hokm.engine.GameState
import com.example.hokm.engine.HandResult
import com.example.hokm.engine.HokmPlayMode
import com.example.hokm.engine.PlayedCard
import com.example.hokm.engine.PlayerSeat
import com.example.hokm.engine.ReactionType
import com.example.hokm.engine.RuleEngine
import com.example.hokm.engine.Suit
import com.example.hokm.engine.Team
import com.example.hokm.engine.TrickRecord
import com.example.hokm.engine.TrumpCutEvent
import java.util.UUID

/**
 * Standard extensible message types for HOKM ROYALE Bluetooth Classic RFCOMM protocol.
 */
enum class BtMessageType {
    CREATE_GAME,
    JOIN_GAME,
    GAME_READY,
    ROOM_STATE,
    START_GAME,
    CARD_PLAYED,
    CHOOSE_HOKM,
    TURN_CHANGED,
    ROUND_FINISHED,
    SCORE_UPDATED,
    GAME_FINISHED,
    RECONNECT,
    GAME_STATE_SYNC,
    PLAYER_REACTION,
    HEARTBEAT,
    ERROR_REJECT,
    ROOM_INFO_REQUEST,
    ROOM_INFO_RESPONSE,
    LEAVE_ROOM,
    ROOM_CLOSED,
    PLAYER_DISCONNECTED,
    PLAYER_RECONNECTED,
    AI_REPLACED
}

enum class BtConnectionStatus(val persianLabel: String) {
    IDLE("آماده اتصال"),
    CHECKING_PERMISSIONS("در حال بررسی مجوزها"),
    PREPARING_BLUETOOTH("در حال آماده‌سازی بلوتوث"),
    SEARCHING("در حال جست‌وجوی اتاق‌ها"),
    DEVICE_FOUND("دستگاه پیدا شد"),
    CHECKING_SERVICE("در حال بررسی سرویس بازی"),
    ROOM_FOUND("اتاق پیدا شد"),
    CONNECTING("در حال اتصال به میزبان"),
    WAITING_CONFIRMATION("در انتظار تأیید اتصال"),
    CONNECTED("اتصال موفق"),
    WAITING_START("منتظر تکمیل بازیکنان"),
    IN_GAME("بازی در حال اجرا"),
    DISCONNECTED("ارتباط قطع شد"),
    SEARCH_FAILED("جست‌وجو ناموفق"),
    RECONNECTING("تلاش برای اتصال مجدد")
}

/**
 * Two Bluetooth multiplayer modes supported by HOKM ROYALE:
 * - TWO_PLAYER_AI: 2 real phones (SOUTH Host + EAST Guest) with 2 AI teammates (NORTH & WEST)
 * - FOUR_PLAYER_REAL: 4 real phones with ZERO AI players:
 *     Player 1 (Host) = SOUTH (bottom, Team A)
 *     Player 2 = WEST (left, Team B)
 *     Player 3 = NORTH (top, Team A — Host's partner)
 *     Player 4 = EAST (right, Team B)
 */
enum class BtRoomMode(
    val persianName: String,
    val englishBadge: String,
    val subtitle: String,
    val capacity: Int,
    val remoteSeats: List<PlayerSeat>
) {
    TWO_PLAYER_AI(
        persianName = "بازی دونفره با هوش مصنوعی",
        englishBadge = "2 PLAYERS + 2 AI",
        subtitle = "دو گوشی واقعی در تیم‌های مخالف، هر کدام با یک هم‌تیمی هوش مصنوعی",
        capacity = 2,
        remoteSeats = listOf(PlayerSeat.EAST)
    ),
    FOUR_PLAYER_REAL(
        persianName = "بازی چندنفره",
        englishBadge = "2 TO 4 PLAYERS",
        subtitle = "۲، ۳ یا ۴ گوشی واقعی؛ جایگاه‌های خالی به‌صورت خودکار با هوش مصنوعی پر می‌شوند",
        capacity = 4,
        remoteSeats = listOf(PlayerSeat.WEST, PlayerSeat.NORTH, PlayerSeat.EAST)
    );

    val maxRemoteClients: Int get() = remoteSeats.size

    fun seatLabel(seat: PlayerSeat): String = when (this) {
        TWO_PLAYER_AI -> when (seat) {
            PlayerSeat.SOUTH -> "بازیکن ۱ (میزبان)"
            PlayerSeat.NORTH -> "هوش مصنوعی ۱"
            PlayerSeat.EAST -> "بازیکن ۲ (بلوتوث)"
            PlayerSeat.WEST -> "هوش مصنوعی ۲"
        }
        FOUR_PLAYER_REAL -> when (seat) {
            PlayerSeat.SOUTH -> "بازیکن ۱ (میزبان)"
            PlayerSeat.WEST -> "بازیکن ۲ (چپ)"
            PlayerSeat.NORTH -> "بازیکن ۳ (یار میزبان)"
            PlayerSeat.EAST -> "بازیکن ۴ (راست)"
        }
    }
}

enum class BtMatchPairing(
    val persianName: String,
    val subtitle: String
) {
    COMPETITIVE(
        "رقابتی (مخالف هم)",
        "بازیکن اول + هوش مصنوعی در برابر بازیکن دوم + هوش مصنوعی"
    )
}

/**
 * Snapshot of a player slot in the Bluetooth room lobby or active match.
 */
data class BtRoomPlayer(
    val seat: PlayerSeat,
    val name: String,
    val avatarId: Int,
    val connected: Boolean,
    val isHost: Boolean = false,
    val isAi: Boolean = false,
    val clientId: String? = null,
    val playerId: String = "",
    val disconnectedAtMs: Long? = null,
    val replacedByAi: Boolean = false,
    val reconnectRemainingSec: Int = 0
)

/**
 * Lightweight room advertisement returned by a Host when probed over RFCOMM/SDP
 * (`ROOM_INFO_REQUEST` -> `ROOM_INFO_RESPONSE`). Allows Guest devices to show the
 * real room name, host, player count, target hand count, and status instead of
 * raw Bluetooth device names.
 */
data class RoomInfoSnapshot(
    val roomId: String,
    val roomName: String,
    val hostName: String,
    val deviceAddress: String,
    val deviceName: String,
    val playerCount: Int,
    val capacity: Int,
    val targetMatchPoints: Int = BtRoomState.DEFAULT_HAND_COUNT,
    val roomMode: BtRoomMode = BtRoomMode.TWO_PLAYER_AI,
    val isMatchStarted: Boolean = false,
    val isBonded: Boolean = false,
    val hasReconnectableSeat: Boolean = false
) {
    val isFull: Boolean get() = playerCount >= capacity

    val canJoin: Boolean get() = !isFull && !isMatchStarted

    val canReconnect: Boolean get() = isMatchStarted && hasReconnectableSeat

    val statusPersian: String
        get() = when {
            isMatchStarted && hasReconnectableSeat -> "در حال بازی (قابل بازگشت)"
            isMatchStarted -> "در حال بازی"
            isFull -> "تکمیل"
            else -> "در انتظار بازیکن"
        }

    fun toPayload(): Map<String, String> = mapOf(
        "roomId" to roomId,
        "roomName" to roomName,
        "hostName" to hostName,
        "playerCount" to playerCount.toString(),
        "capacity" to capacity.toString(),
        "targetHands" to targetMatchPoints.toString(),
        "roomMode" to roomMode.name,
        "matchStarted" to isMatchStarted.toString(),
        "hasReconnectable" to hasReconnectableSeat.toString()
    )

    companion object {
        fun fromPayload(
            map: Map<String, String>,
            deviceAddress: String,
            deviceName: String,
            isBonded: Boolean
        ): RoomInfoSnapshot? {
            return runCatching {
                val roomId = map["roomId"].orEmpty().trim()
                if (roomId.isBlank()) return null
                val mode = runCatching {
                    BtRoomMode.valueOf(map["roomMode"] ?: BtRoomMode.TWO_PLAYER_AI.name)
                }.getOrDefault(BtRoomMode.TWO_PLAYER_AI)
                val capacity = (map["capacity"]?.toIntOrNull() ?: mode.capacity).coerceIn(2, 4)
                val count = (map["playerCount"]?.toIntOrNull() ?: 1).coerceIn(0, capacity)
                val hands = map["targetHands"]?.toIntOrNull()
                    ?.takeIf { it in BtRoomState.VALID_HAND_COUNTS }
                    ?: BtRoomState.DEFAULT_HAND_COUNT
                RoomInfoSnapshot(
                    roomId = roomId,
                    roomName = map["roomName"].orEmpty().ifBlank { "اتاق حکم رویال" },
                    hostName = map["hostName"].orEmpty().ifBlank { deviceName.ifBlank { "میزبان" } },
                    deviceAddress = deviceAddress,
                    deviceName = deviceName,
                    playerCount = count,
                    capacity = capacity,
                    targetMatchPoints = hands,
                    roomMode = mode,
                    isMatchStarted = map["matchStarted"]?.toBoolean() ?: false,
                    isBonded = isBonded,
                    hasReconnectableSeat = map["hasReconnectable"]?.toBoolean() ?: false
                )
            }.getOrNull()
        }
    }
}

/**
 * Full lobby snapshot broadcast by the Host to every connected phone in both 2P+2AI and 4P modes.
 */
data class BtRoomState(
    val roomMode: BtRoomMode,
    val roomName: String,
    val hostName: String,
    val difficulty: Difficulty,
    val players: List<BtRoomPlayer>,
    val roomId: String = "",
    val targetMatchPoints: Int = DEFAULT_HAND_COUNT,
    val isMatchStarted: Boolean = false,
    val enabledSpecialModes: Set<HokmPlayMode> = emptySet()
) {
    val capacity: Int get() = roomMode.capacity

    val connectedHumanCount: Int
        get() = players.count { !it.isAi && it.connected }

    val humanSeatCount: Int
        get() = connectedHumanCount

    val aiFillCount: Int
        get() = when (roomMode) {
            BtRoomMode.TWO_PLAYER_AI -> 2
            BtRoomMode.FOUR_PLAYER_REAL -> (capacity - connectedHumanCount).coerceAtLeast(0)
        }

    val canStartMatch: Boolean
        get() = connectedHumanCount >= 2

    fun toPayload(): Map<String, String> {
        val map = mutableMapOf<String, String>()
        map["roomId"] = roomId
        map["roomMode"] = roomMode.name
        map["roomName"] = roomName
        map["hostName"] = hostName
        map["diff"] = difficulty.name
        map["capacity"] = capacity.toString()
        map["targetHands"] = targetMatchPoints.toString()
        map["matchStarted"] = isMatchStarted.toString()
        map["specialModes"] = enabledSpecialModes
            .filter { it.isNoTrump }
            .joinToString(",") { it.name }
        map["players"] = players.joinToString(";") { p ->
            val safeName = p.name.replace(";", " ").replace(",", " ")
            val safePlayerId = p.playerId.replace(";", "").replace(",", "")
            listOf(
                p.seat.name,
                safeName,
                p.avatarId,
                p.connected,
                p.isHost,
                p.isAi,
                safePlayerId,
                p.replacedByAi,
                p.reconnectRemainingSec
            ).joinToString(",")
        }
        return map
    }

    companion object {
        val VALID_HAND_COUNTS: List<Int> = listOf(3, 5, 7)
        const val DEFAULT_HAND_COUNT: Int = 7

        fun fromPayload(map: Map<String, String>): BtRoomState? {
            return runCatching {
                val mode = BtRoomMode.valueOf(map["roomMode"] ?: BtRoomMode.TWO_PLAYER_AI.name)
                val roomId = map["roomId"].orEmpty()
                val roomName = map["roomName"].orEmpty().ifBlank { "اتاق حکم رویال" }
                val hostName = map["hostName"].orEmpty().ifBlank { "میزبان" }
                val diff = runCatching { Difficulty.valueOf(map["diff"].orEmpty()) }.getOrDefault(Difficulty.MEDIUM)
                val targetHands = map["targetHands"]?.toIntOrNull()
                    ?.takeIf { it in VALID_HAND_COUNTS }
                    ?: DEFAULT_HAND_COUNT
                val matchStarted = map["matchStarted"]?.toBoolean() ?: false
                val specialModes = map["specialModes"].orEmpty()
                    .split(',')
                    .mapNotNull { raw ->
                        raw.trim().takeIf { it.isNotEmpty() }?.let { HokmPlayMode.fromName(it) }
                    }
                    .filter { it.isNoTrump }
                    .toSet()
                val rawPlayers = map["players"].orEmpty()
                val players = if (rawPlayers.isBlank()) emptyList() else rawPlayers.split(';').mapNotNull { entry ->
                    val cols = entry.split(',')
                    if (cols.size < 6) return@mapNotNull null
                    BtRoomPlayer(
                        seat = PlayerSeat.valueOf(cols[0]),
                        name = cols[1],
                        avatarId = cols[2].toIntOrNull() ?: 0,
                        connected = cols[3].toBoolean(),
                        isHost = cols[4].toBoolean(),
                        isAi = cols[5].toBoolean(),
                        playerId = cols.getOrNull(6).orEmpty(),
                        replacedByAi = cols.getOrNull(7)?.toBoolean() ?: false,
                        reconnectRemainingSec = cols.getOrNull(8)?.toIntOrNull() ?: 0
                    )
                }
                BtRoomState(
                    roomMode = mode,
                    roomName = roomName,
                    hostName = hostName,
                    difficulty = diff,
                    players = players,
                    roomId = roomId,
                    targetMatchPoints = targetHands,
                    isMatchStarted = matchStarted,
                    enabledSpecialModes = specialModes
                )
            }.getOrNull()
        }
    }
}

/**
 * Runtime wrapper pairing a decoded [BtEnvelope] with the transport [clientId] that sent it.
 * Host uses [clientId] to bind every message to a specific verified seat (prevents spoofing).
 */
data class IncomingBtMessage(
    val clientId: String,
    val envelope: BtEnvelope
)

/**
 * Every Bluetooth frame carries a unique message ID and strictly monotonic sequence number
 * to guarantee idempotent processing and block replayed moves.
 */
data class BtEnvelope(
    val msgId: String = UUID.randomUUID().toString(),
    val seq: Long,
    val type: BtMessageType,
    val senderRole: String,
    val payload: Map<String, String> = emptyMap()
) {
    fun encode(): String {
        val sb = StringBuilder()
        sb.append(escape(msgId)).append('|')
            .append(seq).append('|')
            .append(type.name).append('|')
            .append(escape(senderRole)).append('|')
        var first = true
        for ((k, v) in payload) {
            if (!first) sb.append('&')
            first = false
            sb.append(escape(k)).append('=').append(escape(v))
        }
        return sb.toString()
    }

    companion object {
        private fun escape(s: String): String = s
            .replace("\\", "\\\\")
            .replace("|", "\\p")
            .replace("&", "\\a")
            .replace("=", "\\e")
            .replace("\n", "\\n")
            .replace("\r", "\\r")

        private fun unescape(s: String): String {
            val out = StringBuilder(s.length)
            var i = 0
            while (i < s.length) {
                val c = s[i]
                if (c == '\\' && i + 1 < s.length) {
                    when (s[i + 1]) {
                        '\\' -> out.append('\\')
                        'p' -> out.append('|')
                        'a' -> out.append('&')
                        'e' -> out.append('=')
                        'n' -> out.append('\n')
                        'r' -> out.append('\r')
                        else -> out.append(s[i + 1])
                    }
                    i += 2
                } else {
                    out.append(c)
                    i++
                }
            }
            return out.toString()
        }

        private fun splitUnescaped(input: String, delimiter: Char): List<String> {
            val parts = mutableListOf<String>()
            val current = StringBuilder()
            var i = 0
            while (i < input.length) {
                val c = input[i]
                if (c == '\\' && i + 1 < input.length) {
                    current.append(c).append(input[i + 1])
                    i += 2
                } else if (c == delimiter) {
                    parts.add(current.toString())
                    current.clear()
                    i++
                } else {
                    current.append(c)
                    i++
                }
            }
            parts.add(current.toString())
            return parts
        }

        fun decode(line: String): BtEnvelope? {
            return runCatching {
                val top = splitUnescaped(line.trim(), '|')
                if (top.size < 5) return null
                val msgId = unescape(top[0])
                val seq = top[1].toLong()
                val type = BtMessageType.valueOf(top[2])
                val role = unescape(top[3])
                val payload = mutableMapOf<String, String>()
                if (top[4].isNotEmpty()) {
                    for (entry in splitUnescaped(top[4], '&')) {
                        val kv = splitUnescaped(entry, '=')
                        if (kv.size == 2) {
                            payload[unescape(kv[0])] = unescape(kv[1])
                        }
                    }
                }
                BtEnvelope(
                    msgId = msgId,
                    seq = seq,
                    type = type,
                    senderRole = role,
                    payload = payload
                )
            }.getOrNull()
        }
    }
}

/**
 * Prevents duplicate message execution and out-of-order replay attacks per sender socket.
 */
class MessageDeduplicator(private val maxHistory: Int = 512) {
    private val seenIds = LinkedHashSet<String>()
    private val lastSeqBySender = mutableMapOf<String, Long>()

    @Synchronized
    fun shouldAccept(envelope: BtEnvelope, senderKey: String = envelope.senderRole): Boolean {
        if (envelope.msgId.isBlank()) return false
        if (envelope.msgId in seenIds) return false
        val lastSeq = lastSeqBySender[senderKey]
        if (
            envelope.type != BtMessageType.HEARTBEAT &&
            envelope.type != BtMessageType.RECONNECT &&
            envelope.type != BtMessageType.PLAYER_REACTION &&
            envelope.type != BtMessageType.ROOM_INFO_REQUEST &&
            envelope.type != BtMessageType.LEAVE_ROOM
        ) {
            if (lastSeq != null && envelope.seq <= lastSeq) return false
            lastSeqBySender[senderKey] = envelope.seq
        }
        seenIds.add(envelope.msgId)
        while (seenIds.size > maxHistory) {
            val first = seenIds.iterator().next()
            seenIds.remove(first)
        }
        return true
    }

    @Synchronized
    fun reset() {
        seenIds.clear()
        lastSeqBySender.clear()
    }
}

/**
 * Privacy-preserving projection of the Host's authoritative [GameState].
 * CRITICAL SECURITY GUARANTEE:
 * Only the recipient's own hand card IDs are ever serialized.
 * All other 3 seats' hands are strictly converted to integer card counts.
 */
data class ProjectedGameSnapshot(
    val viewerSeat: PlayerSeat,
    val myHand: List<Card>,
    val handCounts: Map<PlayerSeat, Int>,
    val phase: GamePhase,
    val handNumber: Int,
    val hakemSeat: PlayerSeat,
    val hokmSuit: Suit?,
    val currentTurn: PlayerSeat,
    val currentTrick: List<PlayedCard>,
    val lastCompletedTrick: TrickRecord?,
    val tricksTeamA: Int,
    val tricksTeamB: Int,
    val scoreTeamA: Int,
    val scoreTeamB: Int,
    val lastTrickWinner: PlayerSeat?,
    val lastHandResult: HandResult?,
    val seatNames: Map<PlayerSeat, String>,
    val seatAvatars: Map<PlayerSeat, Int>,
    val difficulty: Difficulty,
    val targetMatchPoints: Int,
    val pairing: BtMatchPairing,
    val roomMode: BtRoomMode = BtRoomMode.TWO_PLAYER_AI,
    val onlineSeats: Set<PlayerSeat> = emptySet(),
    val matchStartTimeMillis: Long,
    val statusMessage: String,
    val lastTrumpCutEvent: TrumpCutEvent? = null,
    val turnRemainingMs: Long? = null,
    val serverTimestampMs: Long = 0L,
    val hakemEventId: String? = null,
    val aiReplacedSeats: Set<PlayerSeat> = emptySet(),
    val disconnectedNotice: String? = null,
    val disconnectedCountdownSec: Int = 0,
    val playMode: HokmPlayMode = HokmPlayMode.NORMAL_HOKM,
    val enabledSpecialModes: Set<HokmPlayMode> = emptySet(),
    val staticAiSeats: Set<PlayerSeat> = emptySet()
) {
    fun toPayload(): Map<String, String> {
        val map = mutableMapOf<String, String>()
        map["viewerSeat"] = viewerSeat.name
        map["myHand"] = myHand.joinToString(",") { it.id }
        for (seat in PlayerSeat.entries) {
            map["cnt_${seat.name}"] = (handCounts[seat] ?: 0).toString()
            map["name_${seat.name}"] = seatNames[seat] ?: seat.defaultName
            map["av_${seat.name}"] = (seatAvatars[seat] ?: 0).toString()
        }
        map["phase"] = phase.name
        map["handNo"] = handNumber.toString()
        map["hakem"] = hakemSeat.name
        map["hokm"] = hokmSuit?.name ?: ""
        map["playMode"] = playMode.name
        map["specialModes"] = enabledSpecialModes
            .filter { it.isNoTrump }
            .joinToString(",") { it.name }
        map["turn"] = currentTurn.name
        map["trick"] = currentTrick.joinToString(",") { "${it.seat.name}:${it.card.id}" }
        map["lastTrick"] = lastCompletedTrick?.let { tr ->
            val plays = tr.plays.joinToString(",") { "${it.seat.name}:${it.card.id}" }
            "${tr.trickNumber};${tr.leader.name};${tr.winner.name};$plays"
        } ?: ""
        map["tricksA"] = tricksTeamA.toString()
        map["tricksB"] = tricksTeamB.toString()
        map["scoreA"] = scoreTeamA.toString()
        map["scoreB"] = scoreTeamB.toString()
        map["lastWin"] = lastTrickWinner?.name ?: ""
        map["lastHand"] = lastHandResult?.let { h ->
            listOf(
                h.handNumber, h.winnerTeam.name, h.tricksTeamA, h.tricksTeamB,
                h.pointsAwarded, h.isKot, h.isHakemKot, h.hokmSuit?.name ?: "",
                h.previousHakem.name, h.nextHakem.name, h.playMode.name
            ).joinToString(",")
        } ?: ""
        map["diff"] = difficulty.name
        map["target"] = targetMatchPoints.toString()
        map["pairing"] = pairing.name
        map["roomMode"] = roomMode.name
        map["onlineSeats"] = onlineSeats.joinToString(",") { it.name }
        map["startTime"] = matchStartTimeMillis.toString()
        map["status"] = statusMessage
        lastTrumpCutEvent?.let { cut ->
            map["cutEvent"] = listOf(
                cut.eventId,
                cut.seat.name,
                cut.card.id,
                cut.previousWinnerSeat.name,
                cut.previousWinnerCard.id,
                cut.timestampMs.toString()
            ).joinToString(",")
        }
        turnRemainingMs?.let { map["turnRemMs"] = it.coerceAtLeast(0L).toString() }
        if (serverTimestampMs > 0L) map["srvTs"] = serverTimestampMs.toString()
        hakemEventId?.takeIf { it.isNotBlank() }?.let { map["hakemEvt"] = it }
        if (aiReplacedSeats.isNotEmpty()) {
            map["aiSeats"] = aiReplacedSeats.joinToString(",") { it.name }
        }
        if (staticAiSeats.isNotEmpty()) {
            map["staticAiSeats"] = staticAiSeats.joinToString(",") { it.name }
        }
        disconnectedNotice?.takeIf { it.isNotBlank() }?.let { map["discNotice"] = it }
        if (disconnectedCountdownSec > 0) map["discSec"] = disconnectedCountdownSec.toString()
        return map
    }

    companion object {
        fun fromHostState(
            state: GameState,
            recipientSeat: PlayerSeat,
            pairing: BtMatchPairing,
            roomMode: BtRoomMode = BtRoomMode.TWO_PLAYER_AI,
            onlineSeats: Set<PlayerSeat> = emptySet(),
            lastTrumpCutEvent: TrumpCutEvent? = null,
            turnRemainingMs: Long? = null,
            serverTimestampMs: Long = System.currentTimeMillis(),
            hakemEventId: String? = null,
            aiReplacedSeats: Set<PlayerSeat> = emptySet(),
            disconnectedNotice: String? = null,
            disconnectedCountdownSec: Int = 0,
            staticAiSeats: Set<PlayerSeat> = emptySet()
        ): ProjectedGameSnapshot {
            return ProjectedGameSnapshot(
                viewerSeat = recipientSeat,
                myHand = state.hands[recipientSeat].orEmpty(),
                handCounts = PlayerSeat.entries.associateWith { state.hands[it]?.size ?: 0 },
                phase = state.phase,
                handNumber = state.handNumber,
                hakemSeat = state.hakemSeat,
                hokmSuit = state.hokmSuit,
                currentTurn = state.currentTurn,
                currentTrick = state.currentTrick,
                lastCompletedTrick = state.lastCompletedTrick,
                tricksTeamA = state.tricksTeamA,
                tricksTeamB = state.tricksTeamB,
                scoreTeamA = state.scoreTeamA,
                scoreTeamB = state.scoreTeamB,
                lastTrickWinner = state.lastTrickWinner,
                lastHandResult = state.lastHandResult,
                seatNames = PlayerSeat.entries.associateWith { state.seatName(it) },
                seatAvatars = PlayerSeat.entries.associateWith { state.seatProfiles[it]?.avatarId ?: (it.ordinal % 5) },
                difficulty = state.difficulty,
                targetMatchPoints = state.targetMatchPoints,
                pairing = pairing,
                roomMode = roomMode,
                onlineSeats = onlineSeats,
                matchStartTimeMillis = state.matchStartTimeMillis,
                statusMessage = state.statusMessage,
                lastTrumpCutEvent = lastTrumpCutEvent,
                turnRemainingMs = turnRemainingMs,
                serverTimestampMs = serverTimestampMs,
                hakemEventId = hakemEventId,
                aiReplacedSeats = aiReplacedSeats,
                disconnectedNotice = disconnectedNotice,
                disconnectedCountdownSec = disconnectedCountdownSec,
                playMode = state.playMode,
                enabledSpecialModes = state.enabledSpecialModes,
                staticAiSeats = staticAiSeats
            )
        }

        fun fromPayload(map: Map<String, String>): ProjectedGameSnapshot? {
            return runCatching {
                val viewerSeat = PlayerSeat.valueOf(map.getValue("viewerSeat"))
                val myHandRaw = map["myHand"].orEmpty()
                val myHand = if (myHandRaw.isEmpty()) emptyList() else myHandRaw.split(',').map { Card.fromId(it) }
                val counts = PlayerSeat.entries.associateWith { map["cnt_${it.name}"]?.toIntOrNull() ?: 0 }
                val names = PlayerSeat.entries.associateWith { map["name_${it.name}"] ?: it.defaultName }
                val avatars = PlayerSeat.entries.associateWith { map["av_${it.name}"]?.toIntOrNull() ?: (it.ordinal % 5) }
                val trickRaw = map["trick"].orEmpty()
                val currentTrick = if (trickRaw.isEmpty()) emptyList() else trickRaw.split(',').map {
                    val (s, c) = it.split(':')
                    PlayedCard(PlayerSeat.valueOf(s), Card.fromId(c))
                }
                val lastTrickRaw = map["lastTrick"].orEmpty()
                val lastTrick = if (lastTrickRaw.isEmpty()) null else {
                    val p = lastTrickRaw.split(';')
                    val plays = if (p[3].isEmpty()) emptyList() else p[3].split(',').map {
                        val (s, c) = it.split(':')
                        PlayedCard(PlayerSeat.valueOf(s), Card.fromId(c))
                    }
                    TrickRecord(p[0].toInt(), PlayerSeat.valueOf(p[1]), plays, PlayerSeat.valueOf(p[2]))
                }
                val lastHandRaw = map["lastHand"].orEmpty()
                val lastHand = if (lastHandRaw.isEmpty()) null else {
                    val h = lastHandRaw.split(',')
                    val suitParsed = h[7].takeIf { it.isNotEmpty() }?.let { Suit.valueOf(it) }
                    val modeParsed = HokmPlayMode.fromName(h.getOrNull(10))
                    HandResult(
                        h[0].toInt(), Team.valueOf(h[1]), h[2].toInt(), h[3].toInt(),
                        h[4].toInt(), h[5].toBoolean(), h[6].toBoolean(), suitParsed,
                        PlayerSeat.valueOf(h[8]), PlayerSeat.valueOf(h[9]), modeParsed
                    )
                }
                val hokmRaw = map["hokm"].orEmpty()
                val playMode = HokmPlayMode.fromName(map["playMode"])
                val specialModes = map["specialModes"].orEmpty()
                    .split(',')
                    .mapNotNull { raw ->
                        raw.trim().takeIf { it.isNotEmpty() }?.let { HokmPlayMode.fromName(it) }
                    }
                    .filter { it.isNoTrump }
                    .toSet()
                val lastWinRaw = map["lastWin"].orEmpty()
                val roomMode = runCatching {
                    BtRoomMode.valueOf(map["roomMode"] ?: BtRoomMode.TWO_PLAYER_AI.name)
                }.getOrDefault(BtRoomMode.TWO_PLAYER_AI)
                val onlineRaw = map["onlineSeats"].orEmpty()
                val onlineSeats = if (onlineRaw.isBlank()) setOf(PlayerSeat.SOUTH, viewerSeat)
                else onlineRaw.split(',').mapNotNull { runCatching { PlayerSeat.valueOf(it) }.getOrNull() }.toSet()

                ProjectedGameSnapshot(
                    viewerSeat = viewerSeat,
                    myHand = myHand,
                    handCounts = counts,
                    phase = GamePhase.valueOf(map.getValue("phase")),
                    handNumber = map.getValue("handNo").toInt(),
                    hakemSeat = PlayerSeat.valueOf(map.getValue("hakem")),
                    hokmSuit = if (hokmRaw.isNotEmpty()) Suit.valueOf(hokmRaw) else null,
                    currentTurn = PlayerSeat.valueOf(map.getValue("turn")),
                    currentTrick = currentTrick,
                    lastCompletedTrick = lastTrick,
                    tricksTeamA = map.getValue("tricksA").toInt(),
                    tricksTeamB = map.getValue("tricksB").toInt(),
                    scoreTeamA = map.getValue("scoreA").toInt(),
                    scoreTeamB = map.getValue("scoreB").toInt(),
                    lastTrickWinner = if (lastWinRaw.isNotEmpty()) PlayerSeat.valueOf(lastWinRaw) else null,
                    lastHandResult = lastHand,
                    seatNames = names,
                    seatAvatars = avatars,
                    difficulty = Difficulty.valueOf(map.getValue("diff")),
                    targetMatchPoints = map.getValue("target").toInt(),
                    pairing = BtMatchPairing.valueOf(map.getValue("pairing")),
                    roomMode = roomMode,
                    onlineSeats = onlineSeats,
                    matchStartTimeMillis = map["startTime"]?.toLongOrNull() ?: System.currentTimeMillis(),
                    statusMessage = map["status"].orEmpty(),
                    lastTrumpCutEvent = map["cutEvent"]?.takeIf { it.isNotBlank() }?.let { raw ->
                        runCatching {
                            val parts = raw.split(',')
                            if (parts.size < 6) return@runCatching null
                            TrumpCutEvent(
                                eventId = parts[0],
                                seat = PlayerSeat.valueOf(parts[1]),
                                card = Card.fromId(parts[2]),
                                previousWinnerSeat = PlayerSeat.valueOf(parts[3]),
                                previousWinnerCard = Card.fromId(parts[4]),
                                timestampMs = parts[5].toLong()
                            )
                        }.getOrNull()
                    },
                    turnRemainingMs = map["turnRemMs"]?.toLongOrNull()?.coerceAtLeast(0L),
                    serverTimestampMs = map["srvTs"]?.toLongOrNull() ?: 0L,
                    hakemEventId = map["hakemEvt"]?.takeIf { it.isNotBlank() },
                    aiReplacedSeats = map["aiSeats"].orEmpty()
                        .split(',')
                        .mapNotNull { runCatching { PlayerSeat.valueOf(it) }.getOrNull() }
                        .toSet(),
                    disconnectedNotice = map["discNotice"]?.takeIf { it.isNotBlank() },
                    disconnectedCountdownSec = map["discSec"]?.toIntOrNull()?.coerceAtLeast(0) ?: 0,
                    playMode = playMode,
                    enabledSpecialModes = specialModes,
                    staticAiSeats = map["staticAiSeats"].orEmpty()
                        .split(',')
                        .mapNotNull { runCatching { PlayerSeat.valueOf(it) }.getOrNull() }
                        .toSet()
                )
            }.getOrNull()
        }
    }
}

/**
 * Validated payload for [BtMessageType.PLAYER_REACTION].
 * Purely cosmetic — never modifies game state, score, or turn order.
 */
data class PlayerReactionPayload(
    val playerId: String,
    val seat: PlayerSeat,
    val reactionId: String,
    val timestamp: Long,
    val eventId: String
) {
    fun toPayload(): Map<String, String> = mapOf(
        "playerId" to playerId,
        "seat" to seat.name,
        "reactionId" to reactionId,
        "timestamp" to timestamp.toString(),
        "eventId" to eventId
    )

    companion object {
        fun fromPayload(map: Map<String, String>): PlayerReactionPayload? {
            return runCatching {
                val playerId = map["playerId"].orEmpty().trim()
                val seat = PlayerSeat.valueOf(map.getValue("seat"))
                val reactionId = map.getValue("reactionId").trim()
                if (ReactionType.fromId(reactionId) == null) return null
                val timestamp = map["timestamp"]?.toLongOrNull() ?: return null
                val eventId = map["eventId"].orEmpty().trim()
                if (eventId.isBlank() || playerId.isBlank()) return null
                PlayerReactionPayload(
                    playerId = playerId,
                    seat = seat,
                    reactionId = reactionId,
                    timestamp = timestamp,
                    eventId = eventId
                )
            }.getOrNull()
        }
    }
}

/**
 * Authoritative Host-side anti-cheat validator for remote client moves in BOTH 2P and 4P modes.
 */
object HostMoveValidator {
    fun validateGuestHokmChoice(state: GameState, guestSeat: PlayerSeat): Boolean {
        return state.phase == GamePhase.CHOOSING_HOKM &&
            state.hakemSeat == guestSeat &&
            state.currentTurn == guestSeat
    }

    fun validateGuestPlayMode(
        state: GameState,
        guestSeat: PlayerSeat,
        mode: HokmPlayMode,
        suit: Suit?
    ): Boolean {
        if (!validateGuestHokmChoice(state, guestSeat)) return false
        return if (mode.isNoTrump) {
            mode in state.enabledSpecialModes
        } else {
            suit != null
        }
    }

    fun validateGuestCardPlay(state: GameState, guestSeat: PlayerSeat, card: Card): Boolean {
        if (state.phase != GamePhase.PLAYING) return false
        if (state.currentTurn != guestSeat) return false
        val guestHand = state.hands[guestSeat].orEmpty()
        return RuleEngine.isLegalPlay(guestHand, card, state.ledSuit)
    }

    fun validateSenderSeat(assignedSeat: PlayerSeat?, claimedSeat: PlayerSeat?): Boolean {
        if (assignedSeat == null) return false
        return claimedSeat == null || claimedSeat == assignedSeat
    }
}
