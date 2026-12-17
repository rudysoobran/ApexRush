package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        PlayerProfileEntity::class,
        CarProgressEntity::class,
        RaceRecordEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class ApexDatabase : RoomDatabase() {
    abstract fun racingDao(): RacingDao

    companion object {
        @Volatile
        private var INSTANCE: ApexDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE player_profile ADD COLUMN totalTakedowns INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE car_progress ADD COLUMN accelLevel INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE car_progress ADD COLUMN weaponLevel INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE race_records ADD COLUMN takedowns INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE player_profile ADD COLUMN githubRepoInput TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE player_profile ADD COLUMN apkDownloadUrl TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE player_profile ADD COLUMN controllerConfigJson TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE player_profile ADD COLUMN tvMirrorCleanHud INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE player_profile ADD COLUMN tvPresentationEnabled INTEGER NOT NULL DEFAULT 1")
            }
        }

        fun getInstance(context: Context): ApexDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ApexDatabase::class.java,
                    "apex_rush_db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
