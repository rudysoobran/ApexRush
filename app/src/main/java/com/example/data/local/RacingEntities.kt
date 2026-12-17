package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.model.ControlMode
import com.example.model.RaceDifficulty

@Entity(tableName = "player_profile")
data class PlayerProfileEntity(
    @PrimaryKey val id: Int = 1,
    val credits: Int = 600,
    val selectedCarId: String = "valkyrie_rs",
    val selectedTrackId: String = "neon_tokyo",
    val controlMode: String = ControlMode.TOUCH_PADS.name,
    val difficulty: String = RaceDifficulty.PRO.name,
    val hapticsEnabled: Boolean = true,
    val totalRaces: Int = 0,
    val totalWins: Int = 0,
    val totalDriftPoints: Int = 0,
    val totalTakedowns: Int = 0,
    val highestSpeedKmh: Int = 0,
    val githubRepoInput: String = "",
    val apkDownloadUrl: String = "",
    val controllerConfigJson: String = "",
    val tvMirrorCleanHud: Boolean = true,
    val tvPresentationEnabled: Boolean = true
)

@Entity(tableName = "car_progress")
data class CarProgressEntity(
    @PrimaryKey val carId: String,
    val unlocked: Boolean,
    val engineLevel: Int = 1,   // Top Speed level (1..5)
    val accelLevel: Int = 1,    // Acceleration level (1..5)
    val tiresLevel: Int = 1,    // Handling level (1..5)
    val weaponLevel: Int = 1,   // Weapon system level (1..5)
    val nitroLevel: Int = 1,
    val liveryId: String = "crimson"
)

@Entity(tableName = "race_records")
data class RaceRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val trackId: String,
    val carId: String,
    val difficulty: String,
    val position: Int,
    val totalTimeMs: Long,
    val bestLapMs: Long,
    val topSpeedKmh: Int,
    val driftScore: Int,
    val takedowns: Int = 0,
    val creditsEarned: Int,
    val timestampMs: Long = System.currentTimeMillis()
)
