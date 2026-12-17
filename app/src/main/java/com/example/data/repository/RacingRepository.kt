package com.example.data.repository

import com.example.data.local.CarProgressEntity
import com.example.data.local.PlayerProfileEntity
import com.example.data.local.RacingDao
import com.example.data.local.RaceRecordEntity
import com.example.model.ControlMode
import com.example.model.ControllerMappingConfig
import com.example.model.RaceDifficulty
import com.example.model.RacingCatalog
import com.example.model.UpgradePart
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class RacingRepository(private val dao: RacingDao) {

    private val seedMutex = Mutex()

    val profileFlow: Flow<PlayerProfileEntity> = dao.observeProfile()
        .map { it ?: PlayerProfileEntity() }

    val carProgressFlow: Flow<Map<String, CarProgressEntity>> = dao.observeCarProgress()
        .map { list -> list.associateBy { it.carId } }

    val raceRecordsFlow: Flow<List<RaceRecordEntity>> = dao.observeAllRecords()

    suspend fun ensureSeeded() {
        seedMutex.withLock {
            if (dao.getProfileOnce() == null) {
                dao.upsertProfile(PlayerProfileEntity())
            }
            val defaults = RacingCatalog.cars.map { car ->
                CarProgressEntity(
                    carId = car.id,
                    unlocked = car.unlockCost == 0,
                    engineLevel = 1,
                    accelLevel = 1,
                    tiresLevel = 1,
                    weaponLevel = 1,
                    nitroLevel = 1,
                    liveryId = car.defaultLiveryId
                )
            }
            dao.insertCarProgressIgnore(defaults)
        }
    }

    suspend fun selectCar(carId: String) {
        ensureSeeded()
        val progress = dao.getCarProgressOnce(carId) ?: return
        if (!progress.unlocked) return
        val profile = dao.getProfileOnce() ?: PlayerProfileEntity()
        dao.upsertProfile(profile.copy(selectedCarId = carId))
    }

    suspend fun selectTrack(trackId: String) {
        ensureSeeded()
        val profile = dao.getProfileOnce() ?: PlayerProfileEntity()
        dao.upsertProfile(profile.copy(selectedTrackId = trackId))
    }

    suspend fun setControlMode(mode: ControlMode) {
        ensureSeeded()
        val profile = dao.getProfileOnce() ?: PlayerProfileEntity()
        dao.upsertProfile(profile.copy(controlMode = mode.name))
    }

    suspend fun setDifficulty(difficulty: RaceDifficulty) {
        ensureSeeded()
        val profile = dao.getProfileOnce() ?: PlayerProfileEntity()
        dao.upsertProfile(profile.copy(difficulty = difficulty.name))
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        ensureSeeded()
        val profile = dao.getProfileOnce() ?: PlayerProfileEntity()
        dao.upsertProfile(profile.copy(hapticsEnabled = enabled))
    }

    suspend fun saveApkDownloadTarget(repoInput: String, downloadUrl: String) {
        ensureSeeded()
        val profile = dao.getProfileOnce() ?: PlayerProfileEntity()
        dao.upsertProfile(
            profile.copy(
                githubRepoInput = repoInput,
                apkDownloadUrl = downloadUrl
            )
        )
    }

    suspend fun saveControllerConfig(config: ControllerMappingConfig) {
        ensureSeeded()
        val profile = dao.getProfileOnce() ?: PlayerProfileEntity()
        dao.upsertProfile(profile.copy(controllerConfigJson = config.toJsonString()))
    }

    suspend fun saveTvMirrorSettings(cleanHud: Boolean, presentationEnabled: Boolean) {
        ensureSeeded()
        val profile = dao.getProfileOnce() ?: PlayerProfileEntity()
        dao.upsertProfile(
            profile.copy(
                tvMirrorCleanHud = cleanHud,
                tvPresentationEnabled = presentationEnabled
            )
        )
    }

    suspend fun unlockCar(carId: String): Boolean {
        ensureSeeded()
        val car = RacingCatalog.carById(carId)
        val profile = dao.getProfileOnce() ?: PlayerProfileEntity()
        val progress = dao.getCarProgressOnce(carId) ?: return false
        if (progress.unlocked) return true
        if (profile.credits < car.unlockCost) return false

        dao.upsertProfile(
            profile.copy(
                credits = profile.credits - car.unlockCost,
                selectedCarId = carId
            )
        )
        dao.upsertCarProgress(progress.copy(unlocked = true))
        return true
    }

    suspend fun upgradeCarPart(carId: String, part: UpgradePart): Boolean {
        ensureSeeded()
        val profile = dao.getProfileOnce() ?: PlayerProfileEntity()
        val progress = dao.getCarProgressOnce(carId) ?: return false
        if (!progress.unlocked) return false

        val currentLevel = when (part) {
            UpgradePart.TOP_SPEED -> progress.engineLevel
            UpgradePart.ACCELERATION -> progress.accelLevel
            UpgradePart.HANDLING -> progress.tiresLevel
            UpgradePart.WEAPON -> progress.weaponLevel
        }
        if (currentLevel >= part.maxLevel) return false

        val cost = part.upgradeCost(currentLevel)
        if (profile.credits < cost) return false

        val updated = when (part) {
            UpgradePart.TOP_SPEED -> progress.copy(engineLevel = currentLevel + 1)
            UpgradePart.ACCELERATION -> progress.copy(accelLevel = currentLevel + 1)
            UpgradePart.HANDLING -> progress.copy(tiresLevel = currentLevel + 1)
            UpgradePart.WEAPON -> progress.copy(weaponLevel = currentLevel + 1)
        }
        dao.upsertProfile(profile.copy(credits = profile.credits - cost))
        dao.upsertCarProgress(updated)
        return true
    }

    suspend fun setCarLivery(carId: String, liveryId: String) {
        ensureSeeded()
        val progress = dao.getCarProgressOnce(carId) ?: return
        dao.upsertCarProgress(progress.copy(liveryId = liveryId))
    }

    suspend fun recordRaceFinish(
        trackId: String,
        carId: String,
        difficulty: RaceDifficulty,
        position: Int,
        totalTimeMs: Long,
        bestLapMs: Long,
        topSpeedKmh: Int,
        driftScore: Int,
        takedowns: Int
    ): RaceFinishSummary {
        ensureSeeded()
        val track = RacingCatalog.trackById(trackId)
        val previousBest = dao.getBestLapForTrack(trackId)
        val isNewTrackRecord = bestLapMs > 0 && (previousBest == null || bestLapMs < previousBest)

        val positionBonus = when (position) {
            1 -> 1.0f
            2 -> 0.72f
            3 -> 0.55f
            4 -> 0.38f
            5 -> 0.25f
            else -> 0.18f
        }
        val driftBonus = (driftScore / 15).coerceAtMost(250)
        val takedownBonus = takedowns * 45
        val recordBonus = if (isNewTrackRecord) 120 else 0
        val creditsEarned = ((track.baseRewardCredits * positionBonus * difficulty.rewardMultiplier).toInt() +
            driftBonus + takedownBonus + recordBonus).coerceAtLeast(60)

        dao.insertRaceRecord(
            RaceRecordEntity(
                trackId = trackId,
                carId = carId,
                difficulty = difficulty.name,
                position = position,
                totalTimeMs = totalTimeMs,
                bestLapMs = bestLapMs,
                topSpeedKmh = topSpeedKmh,
                driftScore = driftScore,
                takedowns = takedowns,
                creditsEarned = creditsEarned
            )
        )

        val profile = dao.getProfileOnce() ?: PlayerProfileEntity()
        dao.upsertProfile(
            profile.copy(
                credits = profile.credits + creditsEarned,
                totalRaces = profile.totalRaces + 1,
                totalWins = profile.totalWins + if (position == 1) 1 else 0,
                totalDriftPoints = profile.totalDriftPoints + driftScore,
                totalTakedowns = profile.totalTakedowns + takedowns,
                highestSpeedKmh = maxOf(profile.highestSpeedKmh, topSpeedKmh)
            )
        )

        return RaceFinishSummary(
            creditsEarned = creditsEarned,
            isNewTrackRecord = isNewTrackRecord,
            previousBestLapMs = previousBest
        )
    }
}

data class RaceFinishSummary(
    val creditsEarned: Int,
    val isNewTrackRecord: Boolean,
    val previousBestLapMs: Long?
)
