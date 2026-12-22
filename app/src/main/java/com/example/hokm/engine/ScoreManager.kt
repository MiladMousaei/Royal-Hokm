package com.example.hokm.engine

data class MatchSummary(
    val winnerTeam: Team,
    val teamAScore: Int,
    val teamBScore: Int,
    val handsPlayed: Int,
    val handsWonByTeamA: Int,
    val kotsByTeamA: Int,
    val hakemKotsByTeamA: Int,
    val durationSeconds: Long,
    val handsWonByTeamB: Int = 0,
    val kotsByTeamB: Int = 0,
    val hakemKotsByTeamB: Int = 0
)

/**
 * Tracks match scores, Kot / Hakem-Kot bonuses, and player statistics summaries.
 */
object ScoreManager {
    const val DEFAULT_TARGET_MATCH_POINTS = 7

    fun buildMatchSummary(
        teamAScore: Int,
        teamBScore: Int,
        handHistory: List<HandResult>,
        matchStartTimeMillis: Long,
        nowMillis: Long = System.currentTimeMillis()
    ): MatchSummary {
        val winner = if (teamAScore > teamBScore) Team.TEAM_A else Team.TEAM_B
        val durationSec = ((nowMillis - matchStartTimeMillis) / 1000L).coerceAtLeast(1L)
        return MatchSummary(
            winnerTeam = winner,
            teamAScore = teamAScore,
            teamBScore = teamBScore,
            handsPlayed = handHistory.size,
            handsWonByTeamA = handHistory.count { it.winnerTeam == Team.TEAM_A },
            kotsByTeamA = handHistory.count { it.winnerTeam == Team.TEAM_A && it.isKot },
            hakemKotsByTeamA = handHistory.count { it.winnerTeam == Team.TEAM_A && it.isHakemKot },
            durationSeconds = durationSec,
            handsWonByTeamB = handHistory.count { it.winnerTeam == Team.TEAM_B },
            kotsByTeamB = handHistory.count { it.winnerTeam == Team.TEAM_B && it.isKot },
            hakemKotsByTeamB = handHistory.count { it.winnerTeam == Team.TEAM_B && it.isHakemKot }
        )
    }

    fun formatDurationPersian(totalSeconds: Long): String {
        val mins = totalSeconds / 60
        val secs = totalSeconds % 60
        return "${mins.toInt().toPersianDigits()}:${secs.toInt().toString().padStart(2, '0').map {
            if (it in '0'..'9') "۰۱۲۳۴۵۶۷۸۹"[it - '0'] else it
        }.joinToString("")}"
    }
}
