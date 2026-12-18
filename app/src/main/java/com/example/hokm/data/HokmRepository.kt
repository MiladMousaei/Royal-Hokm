package com.example.hokm.data

import com.example.hokm.engine.GameState
import com.example.hokm.engine.MatchSummary
import com.example.hokm.engine.Team
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class HokmRepository(
    private val dao: HokmDao
) {
    val profileFlow: Flow<PlayerProfileEntity> = dao.observeProfile().map { it ?: PlayerProfileEntity() }

    val savedSnapshotFlow: Flow<GameSnapshotEntity?> = dao.observeSavedSnapshot()

    val matchRecordsFlow: Flow<List<MatchRecordEntity>> = dao.observeMatchRecords()

    suspend fun getProfileOnce(): PlayerProfileEntity {
        return dao.getProfileOnce() ?: PlayerProfileEntity().also { dao.upsertProfile(it) }
    }

    suspend fun updateProfile(transform: (PlayerProfileEntity) -> PlayerProfileEntity) {
        val current = getProfileOnce()
        dao.upsertProfile(transform(current))
    }

    suspend fun saveGameSnapshot(state: GameState, serialized: String) {
        dao.saveSnapshot(
            GameSnapshotEntity(
                id = 1,
                serializedState = serialized,
                gameModeName = state.gameMode.name,
                difficultyName = state.difficulty.name,
                scoreTeamA = state.scoreTeamA,
                scoreTeamB = state.scoreTeamB,
                handNumber = state.handNumber,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun getSavedSnapshotOnce(): GameSnapshotEntity? = dao.getSavedSnapshotOnce()

    suspend fun clearSavedSnapshot() = dao.clearSavedSnapshot()

    suspend fun recordCompletedMatch(
        state: GameState,
        summary: MatchSummary
    ) {
        val didWin = summary.winnerTeam == Team.TEAM_A
        dao.insertMatchRecord(
            MatchRecordEntity(
                timestampMillis = System.currentTimeMillis(),
                gameModeName = state.gameMode.name,
                difficultyName = state.difficulty.name,
                teamAScore = summary.teamAScore,
                teamBScore = summary.teamBScore,
                didWin = didWin,
                handsWon = summary.handsWonByTeamA,
                handsPlayed = summary.handsPlayed,
                kotsAchieved = summary.kotsByTeamA,
                durationSeconds = summary.durationSeconds
            )
        )
        updateProfile { profile ->
            val newStreak = if (didWin) profile.currentStreak + 1 else 0
            profile.copy(
                gamesPlayed = profile.gamesPlayed + 1,
                gamesWon = profile.gamesWon + if (didWin) 1 else 0,
                gamesLost = profile.gamesLost + if (!didWin) 1 else 0,
                totalHandsWon = profile.totalHandsWon + summary.handsWonByTeamA,
                kotsWon = profile.kotsWon + summary.kotsByTeamA,
                hakemKotsWon = profile.hakemKotsWon + summary.hakemKotsByTeamA,
                currentStreak = newStreak,
                bestStreak = maxOf(profile.bestStreak, newStreak)
            )
        }
        dao.clearSavedSnapshot()
    }

    suspend fun resetStats() {
        dao.clearAllMatchRecords()
        updateProfile { profile ->
            profile.copy(
                gamesPlayed = 0,
                gamesWon = 0,
                gamesLost = 0,
                totalHandsWon = 0,
                kotsWon = 0,
                hakemKotsWon = 0,
                currentStreak = 0,
                bestStreak = 0
            )
        }
    }
}
