package com.example.hokm.engine

/**
 * Complete immutable state of an active Hokm match.
 * Designed for lossless serialization into Room Database for instant resume.
 */
data class GameState(
    val gameMode: GameMode = GameMode.SINGLE_PLAYER,
    val difficulty: Difficulty = Difficulty.MEDIUM,
    val targetMatchPoints: Int = ScoreManager.DEFAULT_TARGET_MATCH_POINTS,
    val phase: GamePhase = GamePhase.DEALING_INITIAL,
    val handNumber: Int = 1,
    val hakemSeat: PlayerSeat = PlayerSeat.SOUTH,
    val hokmSuit: Suit? = null,
    val playMode: HokmPlayMode = HokmPlayMode.NORMAL_HOKM,
    val enabledSpecialModes: Set<HokmPlayMode> = emptySet(),
    val currentTurn: PlayerSeat = PlayerSeat.SOUTH,
    val hands: Map<PlayerSeat, List<Card>> = PlayerSeat.entries.associateWith { emptyList() },
    val pendingEight: Map<PlayerSeat, List<Card>> = PlayerSeat.entries.associateWith { emptyList() },
    val currentTrick: List<PlayedCard> = emptyList(),
    val completedTricks: List<TrickRecord> = emptyList(),
    val tricksTeamA: Int = 0,
    val tricksTeamB: Int = 0,
    val scoreTeamA: Int = 0,
    val scoreTeamB: Int = 0,
    val handHistory: List<HandResult> = emptyList(),
    val lastTrickWinner: PlayerSeat? = null,
    val lastHandResult: HandResult? = null,
    val seatProfiles: Map<PlayerSeat, SeatProfile> = emptyMap(),
    val matchStartTimeMillis: Long = System.currentTimeMillis(),
    val statusMessage: String = ""
) {
    val ledSuit: Suit? get() = currentTrick.firstOrNull()?.card?.suit

    val lastCompletedTrick: TrickRecord? get() = completedTricks.lastOrNull()

    fun isHumanTurn(): Boolean = seatProfiles[currentTurn]?.isHuman ?: (currentTurn == PlayerSeat.SOUTH)

    fun legalMovesForCurrentTurn(): List<Card> {
        return RuleEngine.legalMoves(hands[currentTurn].orEmpty(), ledSuit)
    }

    fun teamTricks(team: Team): Int = if (team == Team.TEAM_A) tricksTeamA else tricksTeamB

    fun teamScore(team: Team): Int = if (team == Team.TEAM_A) scoreTeamA else scoreTeamB

    fun seatName(seat: PlayerSeat): String = seatProfiles[seat]?.name ?: seat.defaultName
}

/**
 * Pure reducer-style Hokm Game Engine.
 * All game rules, transitions, and lossless snapshot serialization live here,
 * completely decoupled from Compose and Android UI.
 */
class GameEngine(
    private val deckManager: DeckManager = DeckManager()
) {
    fun createNewMatch(
        gameMode: GameMode,
        difficulty: Difficulty,
        targetMatchPoints: Int,
        seatProfiles: Map<PlayerSeat, SeatProfile>,
        initialHakem: PlayerSeat? = null,
        nowMillis: Long = System.currentTimeMillis(),
        enabledSpecialModes: Set<HokmPlayMode> = emptySet()
    ): GameState {
        val hakem = initialHakem ?: deckManager.selectInitialHakem()
        val dealt = deckManager.dealForHand(hakem)
        val filteredModes = enabledSpecialModes.filter { it.isNoTrump }.toSet()

        return GameState(
            gameMode = gameMode,
            difficulty = difficulty,
            targetMatchPoints = targetMatchPoints,
            phase = GamePhase.DEALING_INITIAL,
            handNumber = 1,
            hakemSeat = hakem,
            hokmSuit = null,
            playMode = HokmPlayMode.NORMAL_HOKM,
            enabledSpecialModes = filteredModes,
            currentTurn = hakem,
            hands = dealt.initialFive.mapValues { RuleEngine.sortHand(it.value, null) },
            pendingEight = dealt.remainingEight,
            currentTrick = emptyList(),
            completedTricks = emptyList(),
            tricksTeamA = 0,
            tricksTeamB = 0,
            scoreTeamA = 0,
            scoreTeamB = 0,
            handHistory = emptyList(),
            lastTrickWinner = null,
            lastHandResult = null,
            seatProfiles = seatProfiles,
            matchStartTimeMillis = nowMillis,
            statusMessage = "در حال پخش ۵ کارت اولیه..."
        )
    }

    fun finishInitialDeal(state: GameState): GameState {
        if (state.phase != GamePhase.DEALING_INITIAL) return state
        val hakemName = state.seatName(state.hakemSeat)
        val prompt = if (state.enabledSpecialModes.isNotEmpty()) {
            "$hakemName حاکم است — انتخاب خال حکم یا حالت ویژه"
        } else {
            "$hakemName حاکم است — انتخاب خال حکم"
        }
        return state.copy(
            phase = GamePhase.CHOOSING_HOKM,
            currentTurn = state.hakemSeat,
            statusMessage = prompt
        )
    }

    fun selectHokm(state: GameState, suit: Suit): GameState {
        return selectPlayMode(state, HokmPlayMode.NORMAL_HOKM, suit)
    }

    /**
     * Authoritative hand mode selection by the Hakem before the first card is played.
     * - For [HokmPlayMode.NORMAL_HOKM], [suit] is required.
     * - For special no-trump modes (NERS, ACE_NERS, SERS), the mode must be enabled in
     *   [GameState.enabledSpecialModes], and [hokmSuit] is strictly forced to null.
     */
    fun selectPlayMode(state: GameState, mode: HokmPlayMode, suit: Suit? = null): GameState {
        if (state.phase != GamePhase.CHOOSING_HOKM) return state
        return if (mode.isNoTrump) {
            if (mode !in state.enabledSpecialModes) return state
            state.copy(
                playMode = mode,
                hokmSuit = null,
                phase = GamePhase.DEALING_REMAINING,
                statusMessage = "حالت بازی: ${mode.persianName} (بدون حکم)"
            )
        } else {
            val chosenSuit = suit ?: return state
            state.copy(
                playMode = HokmPlayMode.NORMAL_HOKM,
                hokmSuit = chosenSuit,
                phase = GamePhase.DEALING_REMAINING,
                statusMessage = "خال حکم: ${chosenSuit.persianName}"
            )
        }
    }

    fun finishRemainingDeal(state: GameState): GameState {
        if (state.phase != GamePhase.DEALING_REMAINING) return state
        val effectiveTrump = if (state.playMode.isNoTrump) null else state.hokmSuit ?: return state
        val combinedHands = PlayerSeat.entries.associateWith { seat ->
            val all = state.hands[seat].orEmpty() + state.pendingEight[seat].orEmpty()
            RuleEngine.sortHand(all, effectiveTrump, state.playMode)
        }
        check(deckManager.verifyIntegrity(combinedHands)) {
            "Deck integrity check failed after dealing remaining cards"
        }
        val hakemName = state.seatName(state.hakemSeat)
        return state.copy(
            hands = combinedHands,
            pendingEight = PlayerSeat.entries.associateWith { emptyList() },
            phase = GamePhase.PLAYING,
            currentTurn = state.hakemSeat,
            statusMessage = "شروع دست با $hakemName"
        )
    }

    /**
     * Plays a card for [seat]. Returns null if the move is illegal or out of turn.
     */
    fun playCard(state: GameState, seat: PlayerSeat, card: Card): GameState? {
        if (state.phase != GamePhase.PLAYING) return null
        if (state.currentTurn != seat) return null
        val hand = state.hands[seat].orEmpty()
        if (!RuleEngine.isLegalPlay(hand, card, state.ledSuit)) return null

        val updatedHand = hand.toMutableList().apply { remove(card) }
        val updatedHands = state.hands.toMutableMap().apply { put(seat, updatedHand) }
        val updatedTrick = state.currentTrick + PlayedCard(seat, card)

        return if (updatedTrick.size == 4) {
            val effectiveTrump = if (state.playMode.isNoTrump) null else state.hokmSuit ?: return null
            val winningPlay = RuleEngine.determineTrickWinner(updatedTrick, effectiveTrump, state.playMode)
            val winnerName = state.seatName(winningPlay.seat)
            state.copy(
                hands = updatedHands,
                currentTrick = updatedTrick,
                phase = GamePhase.TRICK_COMPLETE,
                lastTrickWinner = winningPlay.seat,
                statusMessage = "$winnerName برنده این دست شد"
            )
        } else {
            val next = seat.nextSeat()
            state.copy(
                hands = updatedHands,
                currentTrick = updatedTrick,
                currentTurn = next,
                statusMessage = "نوبت ${state.seatName(next)}"
            )
        }
    }

    /**
     * Clears the completed 4-card trick, awards it to the winning team, and checks for hand/match win.
     */
    fun collectCompletedTrick(state: GameState): GameState {
        if (state.phase != GamePhase.TRICK_COMPLETE || state.currentTrick.size != 4) return state
        val effectiveTrump = if (state.playMode.isNoTrump) null else state.hokmSuit ?: return state
        val winner = state.lastTrickWinner ?: RuleEngine.determineTrickWinner(state.currentTrick, effectiveTrump, state.playMode).seat
        val leader = state.currentTrick.first().seat
        val newRecord = TrickRecord(
            trickNumber = state.completedTricks.size + 1,
            leader = leader,
            plays = state.currentTrick,
            winner = winner
        )
        val updatedCompleted = state.completedTricks + newRecord
        val newTricksA = state.tricksTeamA + if (winner.team == Team.TEAM_A) 1 else 0
        val newTricksB = state.tricksTeamB + if (winner.team == Team.TEAM_B) 1 else 0

        if (newTricksA >= RuleEngine.TRICKS_TO_WIN_HAND || newTricksB >= RuleEngine.TRICKS_TO_WIN_HAND) {
            val result = RuleEngine.calculateHandResult(
                handNumber = state.handNumber,
                tricksTeamA = newTricksA,
                tricksTeamB = newTricksB,
                hokmSuit = effectiveTrump,
                currentHakem = state.hakemSeat,
                playMode = state.playMode
            )
            val newScoreA = state.scoreTeamA + if (result.winnerTeam == Team.TEAM_A) result.pointsAwarded else 0
            val newScoreB = state.scoreTeamB + if (result.winnerTeam == Team.TEAM_B) result.pointsAwarded else 0
            val matchFinished = newScoreA >= state.targetMatchPoints || newScoreB >= state.targetMatchPoints

            val message = when {
                result.isHakemKot -> "حاکم کت! ${result.winnerTeam.persianName} ۳ امتیاز گرفت"
                result.isKot -> "کت! ${result.winnerTeam.persianName} ۲ امتیاز گرفت"
                result.playMode.isNoTrump -> "پایان دست (${result.playMode.persianName}) — ۱ امتیاز"
                else -> "${result.winnerTeam.persianName} برنده دست شد"
            }

            return state.copy(
                currentTrick = emptyList(),
                completedTricks = updatedCompleted,
                tricksTeamA = newTricksA,
                tricksTeamB = newTricksB,
                scoreTeamA = newScoreA,
                scoreTeamB = newScoreB,
                handHistory = state.handHistory + result,
                lastHandResult = result,
                hakemSeat = result.nextHakem,
                phase = if (matchFinished) GamePhase.MATCH_COMPLETE else GamePhase.HAND_COMPLETE,
                statusMessage = message
            )
        }

        return state.copy(
            currentTrick = emptyList(),
            completedTricks = updatedCompleted,
            tricksTeamA = newTricksA,
            tricksTeamB = newTricksB,
            currentTurn = winner,
            phase = GamePhase.PLAYING,
            statusMessage = "شروع دست بعدی با ${state.seatName(winner)}"
        )
    }

    fun startNextHand(state: GameState): GameState {
        if (state.phase != GamePhase.HAND_COMPLETE) return state
        val dealt = deckManager.dealForHand(state.hakemSeat)
        return state.copy(
            phase = GamePhase.DEALING_INITIAL,
            handNumber = state.handNumber + 1,
            hokmSuit = null,
            playMode = HokmPlayMode.NORMAL_HOKM,
            currentTurn = state.hakemSeat,
            hands = dealt.initialFive.mapValues { RuleEngine.sortHand(it.value, null) },
            pendingEight = dealt.remainingEight,
            currentTrick = emptyList(),
            completedTricks = emptyList(),
            tricksTeamA = 0,
            tricksTeamB = 0,
            lastTrickWinner = null,
            lastHandResult = null,
            statusMessage = "پخش ۵ کارت اولیه دست ${state.handNumber + 1}"
        )
    }

    /**
     * Lossless compact key-value serialization for Room persistence (zero reflection risks).
     */
    fun serializeSnapshot(state: GameState): String {
        val sb = StringBuilder()
        fun put(key: String, value: String) {
            sb.append(key).append('=').append(value).append('\n')
        }
        put("mode", state.gameMode.name)
        put("diff", state.difficulty.name)
        put("target", state.targetMatchPoints.toString())
        put("phase", state.phase.name)
        put("handNo", state.handNumber.toString())
        put("hakem", state.hakemSeat.name)
        put("hokm", state.hokmSuit?.name ?: "")
        put("playMode", state.playMode.name)
        put("specialModes", state.enabledSpecialModes.joinToString(",") { it.name })
        put("turn", state.currentTurn.name)
        put("tricksA", state.tricksTeamA.toString())
        put("tricksB", state.tricksTeamB.toString())
        put("scoreA", state.scoreTeamA.toString())
        put("scoreB", state.scoreTeamB.toString())
        put("lastWinner", state.lastTrickWinner?.name ?: "")
        put("startTime", state.matchStartTimeMillis.toString())

        for (seat in PlayerSeat.entries) {
            put("hand_${seat.name}", state.hands[seat].orEmpty().joinToString(",") { it.id })
            put("pend_${seat.name}", state.pendingEight[seat].orEmpty().joinToString(",") { it.id })
        }
        put("trick", state.currentTrick.joinToString(",") { "${it.seat.name}:${it.card.id}" })
        put(
            "completed",
            state.completedTricks.joinToString(";") { tr ->
                val plays = tr.plays.joinToString(",") { "${it.seat.name}:${it.card.id}" }
                "${tr.trickNumber}|${tr.leader.name}|${tr.winner.name}|$plays"
            }
        )
        put(
            "history",
            state.handHistory.joinToString(";") { h ->
                listOf(
                    h.handNumber,
                    h.winnerTeam.name,
                    h.tricksTeamA,
                    h.tricksTeamB,
                    h.pointsAwarded,
                    h.isKot,
                    h.isHakemKot,
                    h.hokmSuit?.name ?: "",
                    h.previousHakem.name,
                    h.nextHakem.name,
                    h.playMode.name
                ).joinToString(",")
            }
        )
        return sb.toString()
    }

    fun deserializeSnapshot(
        raw: String,
        seatProfiles: Map<PlayerSeat, SeatProfile>
    ): GameState? {
        return runCatching {
            val map = mutableMapOf<String, String>()
            raw.lineSequence().forEach { line ->
                val idx = line.indexOf('=')
                if (idx > 0) {
                    map[line.substring(0, idx)] = line.substring(idx + 1)
                }
            }
            val mode = GameMode.valueOf(map.getValue("mode"))
            val diff = Difficulty.valueOf(map.getValue("diff"))
            val target = map.getValue("target").toInt()
            val phase = GamePhase.valueOf(map.getValue("phase"))
            val handNo = map.getValue("handNo").toInt()
            val hakem = PlayerSeat.valueOf(map.getValue("hakem"))
            val hokmRaw = map["hokm"].orEmpty()
            val hokm = if (hokmRaw.isNotEmpty()) Suit.valueOf(hokmRaw) else null
            val playMode = HokmPlayMode.fromName(map["playMode"])
            val specialRaw = map["specialModes"].orEmpty()
            val enabledSpecialModes = if (specialRaw.isBlank()) emptySet() else specialRaw
                .split(',')
                .mapNotNull { runCatching { HokmPlayMode.valueOf(it) }.getOrNull() }
                .filter { it.isNoTrump }
                .toSet()
            val turn = PlayerSeat.valueOf(map.getValue("turn"))
            val tricksA = map.getValue("tricksA").toInt()
            val tricksB = map.getValue("tricksB").toInt()
            val scoreA = map.getValue("scoreA").toInt()
            val scoreB = map.getValue("scoreB").toInt()
            val lastWinRaw = map["lastWinner"].orEmpty()
            val lastWinner = if (lastWinRaw.isNotEmpty()) PlayerSeat.valueOf(lastWinRaw) else null
            val startTime = map["startTime"]?.toLongOrNull() ?: System.currentTimeMillis()

            val hands = PlayerSeat.entries.associateWith { seat ->
                val csv = map["hand_${seat.name}"].orEmpty()
                if (csv.isEmpty()) emptyList() else csv.split(',').map { Card.fromId(it) }
            }
            val pend = PlayerSeat.entries.associateWith { seat ->
                val csv = map["pend_${seat.name}"].orEmpty()
                if (csv.isEmpty()) emptyList() else csv.split(',').map { Card.fromId(it) }
            }
            val trickCsv = map["trick"].orEmpty()
            val currentTrick = if (trickCsv.isEmpty()) emptyList() else trickCsv.split(',').map {
                val (s, c) = it.split(':')
                PlayedCard(PlayerSeat.valueOf(s), Card.fromId(c))
            }
            val completedRaw = map["completed"].orEmpty()
            val completed = if (completedRaw.isEmpty()) emptyList() else completedRaw.split(';').map { entry ->
                val parts = entry.split('|')
                val plays = if (parts[3].isEmpty()) emptyList() else parts[3].split(',').map {
                    val (s, c) = it.split(':')
                    PlayedCard(PlayerSeat.valueOf(s), Card.fromId(c))
                }
                TrickRecord(
                    trickNumber = parts[0].toInt(),
                    leader = PlayerSeat.valueOf(parts[1]),
                    winner = PlayerSeat.valueOf(parts[2]),
                    plays = plays
                )
            }
            val histRaw = map["history"].orEmpty()
            val history = if (histRaw.isEmpty()) emptyList() else histRaw.split(';').map { entry ->
                val p = entry.split(',')
                HandResult(
                    handNumber = p[0].toInt(),
                    winnerTeam = Team.valueOf(p[1]),
                    tricksTeamA = p[2].toInt(),
                    tricksTeamB = p[3].toInt(),
                    pointsAwarded = p[4].toInt(),
                    isKot = p[5].toBoolean(),
                    isHakemKot = p[6].toBoolean(),
                    hokmSuit = p[7].takeIf { it.isNotEmpty() }?.let { Suit.valueOf(it) },
                    previousHakem = PlayerSeat.valueOf(p[8]),
                    nextHakem = PlayerSeat.valueOf(p[9]),
                    playMode = HokmPlayMode.fromName(p.getOrNull(10))
                )
            }

            // Normalize transient animation phases cleanly upon resume
            val resumedPhase = when (phase) {
                GamePhase.DEALING_INITIAL -> GamePhase.CHOOSING_HOKM
                GamePhase.DEALING_REMAINING -> GamePhase.PLAYING
                else -> phase
            }

            val base = GameState(
                gameMode = mode,
                difficulty = diff,
                targetMatchPoints = target,
                phase = resumedPhase,
                handNumber = handNo,
                hakemSeat = hakem,
                hokmSuit = if (playMode.isNoTrump) null else hokm,
                playMode = playMode,
                enabledSpecialModes = enabledSpecialModes,
                currentTurn = turn,
                hands = hands,
                pendingEight = pend,
                currentTrick = currentTrick,
                completedTricks = completed,
                tricksTeamA = tricksA,
                tricksTeamB = tricksB,
                scoreTeamA = scoreA,
                scoreTeamB = scoreB,
                handHistory = history,
                lastTrickWinner = lastWinner,
                lastHandResult = history.lastOrNull().takeIf { resumedPhase == GamePhase.HAND_COMPLETE },
                seatProfiles = seatProfiles,
                matchStartTimeMillis = startTime,
                statusMessage = "بازی بازیابی شد"
            )
            // If resuming from DEALING_REMAINING, finish combining the 8 pending cards
            if (phase == GamePhase.DEALING_REMAINING && pend.values.any { it.isNotEmpty() }) {
                finishRemainingDeal(base.copy(phase = GamePhase.DEALING_REMAINING))
            } else {
                base
            }
        }.getOrNull()
    }
}
