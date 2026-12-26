package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface CapitalDao {
    @Query("SELECT * FROM capital_profile WHERE id = 1")
    fun observeProfile(): Flow<CapitalProfile?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: CapitalProfile)
}

@Dao
interface TradeDao {
    @Query("SELECT * FROM trade_entries ORDER BY createdAtMs DESC")
    fun observeAllTrades(): Flow<List<TradeEntry>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrade(trade: TradeEntry): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrades(trades: List<TradeEntry>)

    @Update
    suspend fun updateTrade(trade: TradeEntry)

    @Query("DELETE FROM trade_entries WHERE id = :id")
    suspend fun deleteTradeById(id: Long)

    @Query("DELETE FROM trade_entries")
    suspend fun clearAllTrades()
}

@Database(
    entities = [CapitalProfile::class, TradeEntry::class],
    version = 3,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun capitalDao(): CapitalDao
    abstract fun tradeDao(): TradeDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE capital_profile ADD COLUMN dailyLossLimitPercent REAL NOT NULL DEFAULT 3.0")
                db.execSQL("ALTER TABLE capital_profile ADD COLUMN weeklyLossLimitPercent REAL NOT NULL DEFAULT 6.0")
                db.execSQL("ALTER TABLE capital_profile ADD COLUMN pinLockEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE capital_profile ADD COLUMN pinSaltHex TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE capital_profile ADD COLUMN pinHashHex TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE capital_profile ADD COLUMN onboardingCompleted INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE capital_profile ADD COLUMN strictModeEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE capital_profile ADD COLUMN biometricLockEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE capital_profile ADD COLUMN activePortfolio TEXT NOT NULL DEFAULT 'همه'")
                db.execSQL("ALTER TABLE capital_profile ADD COLUMN portfoliosCsv TEXT NOT NULL DEFAULT 'اصلی,کریپتو,طلا,تمرینی'")
                db.execSQL("ALTER TABLE trade_entries ADD COLUMN portfolioName TEXT NOT NULL DEFAULT 'اصلی'")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "capital_shield.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
