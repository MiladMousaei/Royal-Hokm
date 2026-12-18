package com.example.hokm.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.hokm.engine.Difficulty
import com.example.hokm.engine.GameMode
import com.example.hokm.engine.ScoreManager

@Entity(tableName = "player_profile")
data class PlayerProfileEntity(
    @PrimaryKey val id: Int = 1,
    val playerName: String = "بازیکن",
    val avatarId: Int = 0,
    val difficultyName: String = Difficulty.MEDIUM.name,
    val gameModeName: String = GameMode.SINGLE_PLAYER.name,
    val targetMatchPoints: Int = ScoreManager.DEFAULT_TARGET_MATCH_POINTS,
    val soundEnabled: Boolean = true,
    val musicEnabled: Boolean = true,
    val singleTapPlay: Boolean = false,
    val animationSpeed: Float = 1.0f,
    val gamesPlayed: Int = 0,
    val gamesWon: Int = 0,
    val gamesLost: Int = 0,
    val totalHandsWon: Int = 0,
    val kotsWon: Int = 0,
    val hakemKotsWon: Int = 0,
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
    val tableThemeId: String = "EMERALD_VELVET",
    val cardThemeId: String = "CLASSIC_STANDARD"
)

@Entity(tableName = "game_snapshot")
data class GameSnapshotEntity(
    @PrimaryKey val id: Int = 1,
    val serializedState: String,
    val gameModeName: String,
    val difficultyName: String,
    val scoreTeamA: Int,
    val scoreTeamB: Int,
    val handNumber: Int,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "match_records")
data class MatchRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMillis: Long = System.currentTimeMillis(),
    val gameModeName: String,
    val difficultyName: String,
    val teamAScore: Int,
    val teamBScore: Int,
    val didWin: Boolean,
    val handsWon: Int,
    val handsPlayed: Int,
    val kotsAchieved: Int,
    val durationSeconds: Long
)
