package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface RacingDao {

    @Query("SELECT * FROM player_profile WHERE id = 1")
    fun observeProfile(): Flow<PlayerProfileEntity?>

    @Query("SELECT * FROM player_profile WHERE id = 1")
    suspend fun getProfileOnce(): PlayerProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: PlayerProfileEntity)

    @Query("SELECT * FROM car_progress")
    fun observeCarProgress(): Flow<List<CarProgressEntity>>

    @Query("SELECT * FROM car_progress WHERE carId = :carId")
    suspend fun getCarProgressOnce(carId: String): CarProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCarProgress(progress: CarProgressEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCarProgressIgnore(progressList: List<CarProgressEntity>)

    @Query("SELECT * FROM race_records ORDER BY timestampMs DESC")
    fun observeAllRecords(): Flow<List<RaceRecordEntity>>

    @Query("SELECT MIN(bestLapMs) FROM race_records WHERE trackId = :trackId AND bestLapMs > 0")
    suspend fun getBestLapForTrack(trackId: String): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRaceRecord(record: RaceRecordEntity)
}
