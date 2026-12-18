package com.example.hokm.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        PlayerProfileEntity::class,
        GameSnapshotEntity::class,
        MatchRecordEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class HokmDatabase : RoomDatabase() {
    abstract fun hokmDao(): HokmDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE player_profile ADD COLUMN tableThemeId TEXT NOT NULL DEFAULT 'EMERALD_VELVET'")
                db.execSQL("ALTER TABLE player_profile ADD COLUMN cardThemeId TEXT NOT NULL DEFAULT 'CLASSIC_STANDARD'")
            }
        }

        @Volatile
        private var instance: HokmDatabase? = null

        fun getInstance(context: Context): HokmDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    HokmDatabase::class.java,
                    "hokm_royale_db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
