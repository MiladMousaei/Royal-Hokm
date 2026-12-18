package com.example.hokm.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface HokmDao {
    @Query("SELECT * FROM player_profile WHERE id = 1")
    fun observeProfile(): Flow<PlayerProfileEntity?>

    @Query("SELECT * FROM player_profile WHERE id = 1")
    suspend fun getProfileOnce(): PlayerProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: PlayerProfileEntity)

    @Query("SELECT * FROM game_snapshot WHERE id = 1")
    fun observeSavedSnapshot(): Flow<GameSnapshotEntity?>

    @Query("SELECT * FROM game_snapshot WHERE id = 1")
    suspend fun getSavedSnapshotOnce(): GameSnapshotEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSnapshot(snapshot: GameSnapshotEntity)

    @Query("DELETE FROM game_snapshot WHERE id = 1")
    suspend fun clearSavedSnapshot()

    @Query("SELECT * FROM match_records ORDER BY timestampMillis DESC LIMIT 50")
    fun observeMatchRecords(): Flow<List<MatchRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMatchRecord(record: MatchRecordEntity)

    @Query("DELETE FROM match_records")
    suspend fun clearAllMatchRecords()
}
