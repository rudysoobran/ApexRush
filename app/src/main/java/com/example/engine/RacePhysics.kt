package com.example.engine

import androidx.compose.ui.graphics.Color
import com.example.model.CarSpec
import com.example.model.RaceDifficulty
import com.example.model.RacingCatalog
import com.example.model.TrackSegment
import com.example.model.TrackSpec
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.NitroCyan
import com.example.ui.theme.RacingCrimson
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

enum class RacePhase {
    COUNTDOWN,
    RACING,
    PAUSED,
    FINISHED
}

data class RivalCar(
    val id: Int,
    val name: String,
    val primaryColor: Color,
    val progressMeters: Float,
    val laneOffset: Float,
    val targetLaneOffset: Float,
    val baseSpeedKmh: Float,
    val currentSpeedKmh: Float,
    val laneTimerSec: Float,
    val hp: Int = 100,
    val maxHp: Int = 100,
    val hitFlashTimerSec: Float = 0f,
    val stunTimerSec: Float = 0f
)

data class Projectile(
    val id: Int,
    val distanceMeters: Float,
    val laneOffset: Float,
    val lateralVel: Float,
    val speedMetersPerSec: Float,
    val damage: Int,
    val homingStrength: Float,
    val color: Color,
    val lifeRemainingSec: Float = 0.85f
)

data class ImpactBurst(
    val distanceMeters: Float,
    val laneOffset: Float,
    val lifeRemainingSec: Float,
    val isTakedown: Boolean
)

data class RaceInput(
    val throttle: Boolean = true,
    val brake: Boolean = false,
    val steer: Float = 0f, // -1f (left) .. +1f (right)
    val nitro: Boolean = false,
    val drift: Boolean = false,
    val fire: Boolean = false
)

data class RaceHapticPulse(
    val curbRumble: Boolean = false,
    val collisionBump: Boolean = false,
    val nitroIgnited: Boolean = false,
    val lapCompleted: Boolean = false,
    val boostPadHit: Boolean = false,
    val weaponFired: Boolean = false,
    val rivalHit: Boolean = false,
    val rivalTakedown: Boolean = false
)

data class RaceState(
    val phase: RacePhase = RacePhase.COUNTDOWN,
    val countdownTimerSec: Float = 3.2f,
    val playerDistanceMeters: Float = 0f,
    val playerLaneOffset: Float = 0f,
    val playerSpeedKmh: Float = 0f,
    val playerVisualYaw: Float = 0f,
    val gear: Int = 1,
    val rpmNormalized: Float = 0.18f,
    val nitroAmount: Float = 0.70f,
    val isNitroActive: Boolean = false,
    val isDrifting: Boolean = false,
    val isSlipstreaming: Boolean = false,
    val isOffTrack: Boolean = false,
    val isOnCurb: Boolean = false,
    val boostPadTimerSec: Float = 0f,
    val currentLap: Int = 1,
    val totalLaps: Int = 3,
    val currentLapTimeMs: Long = 0L,
    val bestLapTimeMs: Long = 0L,
    val totalRaceTimeMs: Long = 0L,
    val topSpeedReachedKmh: Int = 0,
    val driftScore: Int = 0,
    val activeDriftPoints: Int = 0,
    val takedowns: Int = 0,
    val ammo: Int = 12,
    val maxAmmo: Int = 12,
    val ammoRechargeTimerSec: Float = 0f,
    val weaponCooldownSec: Float = 0f,
    val weaponLevel: Int = 1,
    val muzzleFlashTimerSec: Float = 0f,
    val lockedRivalId: Int? = null,
    val projectiles: List<Projectile> = emptyList(),
    val impacts: List<ImpactBurst> = emptyList(),
    val nextProjectileId: Int = 1,
    val position: Int = 6,
    val currentCurvature: Float = 0f,
    val upcomingCurvature: Float = 0f,
    val horizonScrollX: Float = 0f,
    val cameraShake: Float = 0f,
    val lapBannerText: String? = null,
    val lapBannerTimerSec: Float = 0f,
    val rivals: List<RivalCar> = emptyList(),
    val haptics: RaceHapticPulse = RaceHapticPulse()
)

data class TrackSample(
    val segmentIndex: Int,
    val segment: TrackSegment,
    val segmentProgress: Float, // 0f..1f
    val smoothCurvature: Float,
    val slope: Float
)

object RacePhysicsEngine {

    private val rivalNames = listOf("VEX", "KAI", "NOVA", "BLITZ", "APEX")
    private val rivalColors = listOf(
        Color(0xFF00E5FF),
        Color(0xFFFFB800),
        Color(0xFFAA44FF),
        Color(0xFF00E676),
        Color(0xFFFF6D00)
    )

    fun createInitialState(
        track: TrackSpec,
        car: CarSpec,
        engineLevel: Int,
        weaponLevel: Int = 1,
        difficulty: RaceDifficulty
    ): RaceState {
        val playerMax = car.effectiveTopSpeedKmh(engineLevel).toFloat()
        val weapon = RacingCatalog.weaponForLevel(weaponLevel)
        val rivals = rivalNames.indices.map { idx ->
            val startGap = 24f + idx * 20f
            val lane = if (idx % 2 == 0) -0.38f else 0.38f
            val speedRatio = (0.85f + idx * 0.032f) * difficulty.aiSpeedFactor
            val rivalMaxHp = when (difficulty) {
                RaceDifficulty.ROOKIE -> 80
                RaceDifficulty.PRO -> 100
                RaceDifficulty.APEX -> 125
            }
            RivalCar(
                id = idx,
                name = rivalNames[idx],
                primaryColor = rivalColors[idx],
                progressMeters = startGap,
                laneOffset = lane,
                targetLaneOffset = lane,
                baseSpeedKmh = playerMax * speedRatio,
                currentSpeedKmh = 0f,
                laneTimerSec = 1.2f + idx * 0.5f,
                hp = rivalMaxHp,
                maxHp = rivalMaxHp
            )
        }
        return RaceState(
            phase = RacePhase.COUNTDOWN,
            countdownTimerSec = 3.2f,
            totalLaps = track.laps,
            ammo = weapon.maxAmmo,
            maxAmmo = weapon.maxAmmo,
            weaponLevel = weaponLevel,
            rivals = rivals
        )
    }

    fun sampleTrack(track: TrackSpec, distanceMeters: Float): TrackSample {
        val lapLen = track.totalLapMeters
        val wrapped = ((distanceMeters % lapLen) + lapLen) % lapLen
        var accum = 0f
        val segments = track.segments
        for (i in segments.indices) {
            val seg = segments[i]
            if (wrapped <= accum + seg.lengthMeters || i == segments.lastIndex) {
                val localProgress = ((wrapped - accum) / seg.lengthMeters).coerceIn(0f, 1f)
                val nextSeg = segments[(i + 1) % segments.size]
                val prevSeg = segments[(i - 1 + segments.size) % segments.size]
                val smoothCurvature = when {
                    localProgress < 0.18f -> {
                        val t = localProgress / 0.18f
                        lerp(prevSeg.curvature, seg.curvature, 0.5f + 0.5f * t)
                    }
                    localProgress > 0.82f -> {
                        val t = (localProgress - 0.82f) / 0.18f
                        lerp(seg.curvature, nextSeg.curvature, 0.5f * t)
                    }
                    else -> seg.curvature
                }
                return TrackSample(
                    segmentIndex = i,
                    segment = seg,
                    segmentProgress = localProgress,
                    smoothCurvature = smoothCurvature,
                    slope = seg.slope
                )
            }
            accum += seg.lengthMeters
        }
        return TrackSample(0, segments.first(), 0f, segments.first().curvature, segments.first().slope)
    }

    fun step(
        state: RaceState,
        input: RaceInput,
        track: TrackSpec,
        car: CarSpec,
        engineLevel: Int,
        accelLevel: Int = 1,
        tiresLevel: Int,
        weaponLevel: Int = 1,
        difficulty: RaceDifficulty,
        dtSeconds: Float
    ): RaceState {
        val dt = dtSeconds.coerceIn(0.001f, 0.05f)

        if (state.phase == RacePhase.PAUSED || state.phase == RacePhase.FINISHED) {
            return state.copy(haptics = RaceHapticPulse())
        }

        if (state.phase == RacePhase.COUNTDOWN) {
            val nextTimer = state.countdownTimerSec - dt
            return if (nextTimer <= 0f) {
                state.copy(
                    phase = RacePhase.RACING,
                    countdownTimerSec = 0f,
                    lapBannerText = "GO!",
                    lapBannerTimerSec = 1.0f,
                    haptics = RaceHapticPulse(nitroIgnited = true)
                )
            } else {
                state.copy(
                    countdownTimerSec = nextTimer,
                    rpmNormalized = if (input.throttle) 0.72f + 0.12f * sin(nextTimer * 18f) else 0.2f,
                    haptics = RaceHapticPulse()
                )
            }
        }

        val dtMs = (dt * 1000f).toLong()
        val maxSpeedKmh = car.effectiveTopSpeedKmh(engineLevel).toFloat()
        val effectiveAccel = car.effectiveAcceleration(accelLevel)
        val handling = car.effectiveHandling(tiresLevel)
        val nitroPower = car.effectiveNitro(weaponLevel)
        val weaponSpec = RacingCatalog.weaponForLevel(weaponLevel)

        val currentSample = sampleTrack(track, state.playerDistanceMeters)
        val lookAheadSample = sampleTrack(track, state.playerDistanceMeters + 145f)

        // Nitro activation
        val canNitro = input.nitro && state.nitroAmount > 0.03f && !input.brake
        val newlyIgnitedNitro = canNitro && !state.isNitroActive
        var nextNitroAmount = if (canNitro) {
            (state.nitroAmount - dt * (0.28f - nitroPower * 0.06f)).coerceAtLeast(0f)
        } else {
            (state.nitroAmount + dt * 0.035f).coerceAtMost(1f)
        }

        // Boost pad detection near midpoint of boost segments
        val hitBoostPad = currentSample.segment.hasBoostPad &&
            currentSample.segmentProgress in 0.44f..0.54f &&
            abs(state.playerLaneOffset) < 0.36f &&
            state.boostPadTimerSec <= 0.1f

        val nextBoostPadTimer = if (hitBoostPad) 1.35f else max(0f, state.boostPadTimerSec - dt)
        val nitroBoosted = canNitro || nextBoostPadTimer > 0f

        // Slipstream detection
        val slipstreamTarget = state.rivals.any { rival ->
            val gap = rival.progressMeters - state.playerDistanceMeters
            gap in 8f..42f && abs(rival.laneOffset - state.playerLaneOffset) < 0.38f && rival.stunTimerSec <= 0f
        }

        // Target top speed calculation
        var speedCap = maxSpeedKmh
        if (canNitro) speedCap *= (1.22f + nitroPower * 0.14f)
        if (nextBoostPadTimer > 0f) speedCap = max(speedCap, maxSpeedKmh * 1.34f)
        if (slipstreamTarget) speedCap *= 1.09f

        val onCurb = abs(state.playerLaneOffset) in 0.92f..1.14f
        val offTrack = abs(state.playerLaneOffset) > 1.14f
        if (offTrack) speedCap *= 0.62f

        // Drift detection
        val steerMag = abs(input.steer)
        val isDrifting = input.drift && steerMag > 0.22f && state.playerSpeedKmh > 105f && !offTrack

        // Longitudinal acceleration / braking
        var speed = state.playerSpeedKmh
        val accelRate = (70f + effectiveAccel * 66f) *
            (if (canNitro) 1.95f else 1f) *
            (if (nextBoostPadTimer > 0f) 1.7f else 1f)

        speed = when {
            input.brake && !isDrifting -> (speed - 210f * dt).coerceAtLeast(35f)
            input.brake && isDrifting -> (speed - 45f * dt).coerceAtLeast(85f)
            input.throttle -> {
                if (speed < speedCap) {
                    min(speedCap, speed + accelRate * (1f - (speed / (speedCap * 1.18f)) * 0.48f) * dt)
                } else {
                    max(speedCap, speed - 75f * dt)
                }
            }
            else -> (speed - 65f * dt).coerceAtLeast(0f)
        }
        if (offTrack && speed > speedCap) {
            speed = max(speedCap, speed - 135f * dt)
        }
        if (hitBoostPad) {
            speed = min(speedCap, speed + 42f)
        }

        // Lateral steering & centrifugal physics
        val speedRatio = (speed / maxSpeedKmh).coerceIn(0f, 1.35f)
        val steerAuthority = (1.55f + handling * 0.95f) * (if (isDrifting) 1.38f else 1f)
        val centrifugal = currentSample.smoothCurvature * (speedRatio * speedRatio) * (1.28f - handling * 0.34f)
        var laneOffset = state.playerLaneOffset + (input.steer * steerAuthority - centrifugal) * dt
        laneOffset = laneOffset.coerceIn(-1.42f, 1.42f)

        // Drift score & nitro recharge
        var driftScore = state.driftScore
        var activeDrift = state.activeDriftPoints
        if (isDrifting) {
            val earned = (steerMag * speedRatio * 240f * dt).toInt().coerceAtLeast(1)
            activeDrift += earned
            driftScore += earned
            nextNitroAmount = (nextNitroAmount + dt * 0.24f).coerceAtMost(1f)
        } else {
            activeDrift = 0
        }

        // Advance distance (km/h -> m/s)
        val metersPerSec = speed / 3.6f
        val nextDistance = state.playerDistanceMeters + metersPerSec * dt

        // Weapon ammo recharge & firing
        var ammo = state.ammo.coerceAtMost(weaponSpec.maxAmmo)
        if (hitBoostPad) {
            ammo = min(weaponSpec.maxAmmo, ammo + 3)
        }
        var rechargeTimer = state.ammoRechargeTimerSec + dt
        if (ammo < weaponSpec.maxAmmo) {
            if (rechargeTimer >= weaponSpec.rechargeIntervalSec) {
                ammo += 1
                rechargeTimer = 0f
            }
        } else {
            rechargeTimer = 0f
        }

        var cooldown = max(0f, state.weaponCooldownSec - dt)
        var muzzleFlash = max(0f, state.muzzleFlashTimerSec - dt)
        var nextProjectileId = state.nextProjectileId
        val activeProjectiles = state.projectiles.toMutableList()
        var weaponFired = false

        if (input.fire && cooldown <= 0f && ammo > 0) {
            ammo -= 1
            cooldown = weaponSpec.fireCooldownSec
            muzzleFlash = 0.08f
            weaponFired = true

            val projColor = when (weaponSpec.level) {
                1 -> NitroCyan
                2 -> Color(0xFF44FF88)
                3 -> ChampionshipGold
                4 -> Color(0xFFFF6D00)
                else -> RacingCrimson
            }
            val projSpeed = metersPerSec + 235f
            val spawnOffsets = when (weaponSpec.projectilesPerShot) {
                1 -> listOf(0f to 0f)
                2 -> listOf(-0.11f to -0.05f, 0.11f to 0.05f)
                else -> listOf(-0.14f to -0.14f, 0f to 0f, 0.14f to 0.14f)
            }
            for ((laneDelta, lateralV) in spawnOffsets) {
                activeProjectiles.add(
                    Projectile(
                        id = nextProjectileId++,
                        distanceMeters = nextDistance + 3.2f,
                        laneOffset = (laneOffset + laneDelta).coerceIn(-1.25f, 1.25f),
                        lateralVel = lateralV,
                        speedMetersPerSec = projSpeed,
                        damage = weaponSpec.damage,
                        homingStrength = weaponSpec.homingStrength,
                        color = projColor
                    )
                )
            }
        }

        // Update AI rivals (speed, stun recovery, collisions)
        var collisionOccurred = false
        val workingRivals = state.rivals.map { rival ->
            val nextStun = max(0f, rival.stunTimerSec - dt)
            val nextFlash = max(0f, rival.hitFlashTimerSec - dt)
            val recoveredHp = if (rival.stunTimerSec > 0f && nextStun <= 0f) rival.maxHp else rival.hp

            val rivalSample = sampleTrack(track, rival.progressMeters)
            val deltaToPlayer = rival.progressMeters - nextDistance
            val rubberBand = when {
                deltaToPlayer > 140f -> 0.91f
                deltaToPlayer < -90f -> 1.09f
                else -> 1.0f
            }
            val cornerDrag = 1f - abs(rivalSample.smoothCurvature) * 0.12f
            val stunFactor = if (nextStun > 0f) 0.38f else 1.0f
            val targetSpd = rival.baseSpeedKmh * rubberBand * cornerDrag * stunFactor
            val nextSpd = if (rival.currentSpeedKmh < targetSpd) {
                min(targetSpd, rival.currentSpeedKmh + 115f * dt)
            } else {
                max(targetSpd, rival.currentSpeedKmh - 140f * dt)
            }
            var nextTimer = rival.laneTimerSec - dt
            var targetLane = rival.targetLaneOffset
            if (nextTimer <= 0f) {
                nextTimer = 2.0f + (rival.id % 3) * 0.7f
                targetLane = ((-rivalSample.smoothCurvature * 0.45f) +
                    ((rival.id - 2) * 0.24f)).coerceIn(-0.75f, 0.75f)
            }
            val nextLane = lerp(rival.laneOffset, targetLane, dt * 1.8f)
            val nextProg = rival.progressMeters + (nextSpd / 3.6f) * dt

            if (abs(nextProg - nextDistance) < 6.4f && abs(nextLane - laneOffset) < 0.34f) {
                collisionOccurred = true
                val pushDir = if (laneOffset >= nextLane) 1f else -1f
                laneOffset = (laneOffset + pushDir * 0.16f).coerceIn(-1.35f, 1.35f)
                speed = max(55f, speed * 0.87f)
            }

            rival.copy(
                progressMeters = nextProg,
                laneOffset = nextLane,
                targetLaneOffset = targetLane,
                currentSpeedKmh = nextSpd,
                laneTimerSec = nextTimer,
                hp = recoveredHp,
                hitFlashTimerSec = nextFlash,
                stunTimerSec = nextStun
            )
        }.toMutableList()

        // Step projectiles & check hits against rivals
        val nextImpacts = state.impacts
            .mapNotNull { burst ->
                val rem = burst.lifeRemainingSec - dt
                if (rem > 0f) burst.copy(lifeRemainingSec = rem) else null
            }
            .toMutableList()

        var rivalHit = false
        var rivalTakedown = false
        var takedowns = state.takedowns
        var nextBannerText = state.lapBannerText
        var nextBannerTimer = max(0f, state.lapBannerTimerSec - dt)

        val survivingProjectiles = mutableListOf<Projectile>()
        for (proj in activeProjectiles) {
            val remLife = proj.lifeRemainingSec - dt
            if (remLife <= 0f) continue

            // Optional homing toward nearest active rival ahead
            var latVel = proj.lateralVel
            if (proj.homingStrength > 0f) {
                val target = workingRivals
                    .filter { it.stunTimerSec <= 0f && it.progressMeters > proj.distanceMeters && (it.progressMeters - proj.distanceMeters) < 120f }
                    .minByOrNull { abs(it.laneOffset - proj.laneOffset) + (it.progressMeters - proj.distanceMeters) * 0.006f }
                if (target != null) {
                    val diff = target.laneOffset - proj.laneOffset
                    latVel += diff.coerceIn(-1f, 1f) * proj.homingStrength * dt * 2.5f
                }
            }

            val movedDist = proj.distanceMeters + proj.speedMetersPerSec * dt
            val movedLane = (proj.laneOffset + latVel * dt).coerceIn(-1.45f, 1.45f)

            // Hit detection
            val hitIndex = workingRivals.indexOfFirst { rival ->
                rival.stunTimerSec <= 0f &&
                    abs(movedDist - rival.progressMeters) < 7.8f &&
                    abs(movedLane - rival.laneOffset) < 0.36f
            }

            if (hitIndex >= 0) {
                val hitRival = workingRivals[hitIndex]
                val nextHp = hitRival.hp - proj.damage
                rivalHit = true
                if (nextHp <= 0) {
                    rivalTakedown = true
                    takedowns += 1
                    nextNitroAmount = (nextNitroAmount + 0.24f).coerceAtMost(1f)
                    ammo = min(weaponSpec.maxAmmo, ammo + 2)
                    nextBannerText = "TAKEDOWN ${hitRival.name}! +45 CR"
                    nextBannerTimer = 1.6f
                    workingRivals[hitIndex] = hitRival.copy(
                        hp = 0,
                        hitFlashTimerSec = 0.25f,
                        stunTimerSec = 2.6f,
                        currentSpeedKmh = hitRival.currentSpeedKmh * 0.34f
                    )
                    nextImpacts.add(
                        ImpactBurst(
                            distanceMeters = hitRival.progressMeters,
                            laneOffset = hitRival.laneOffset,
                            lifeRemainingSec = 0.55f,
                            isTakedown = true
                        )
                    )
                } else {
                    workingRivals[hitIndex] = hitRival.copy(
                        hp = nextHp,
                        hitFlashTimerSec = 0.14f,
                        currentSpeedKmh = hitRival.currentSpeedKmh * 0.94f
                    )
                    nextImpacts.add(
                        ImpactBurst(
                            distanceMeters = movedDist,
                            laneOffset = movedLane,
                            lifeRemainingSec = 0.24f,
                            isTakedown = false
                        )
                    )
                }
            } else {
                survivingProjectiles.add(
                    proj.copy(
                        distanceMeters = movedDist,
                        laneOffset = movedLane,
                        lateralVel = latVel,
                        lifeRemainingSec = remLife
                    )
                )
            }
        }

        // Determine target lock rival ahead
        val lockedRivalId = workingRivals
            .filter {
                it.stunTimerSec <= 0f &&
                    (it.progressMeters - nextDistance) in 5f..145f &&
                    abs(it.laneOffset - laneOffset) < 0.44f
            }
            .minByOrNull { it.progressMeters - nextDistance }
            ?.id

        // Lap & finish detection
        val totalDistanceTarget = track.totalLapMeters * track.laps
        val prevLap = state.currentLap
        val rawLap = (nextDistance / track.totalLapMeters).toInt() + 1
        val lapChanged = rawLap > prevLap && prevLap < track.laps

        val nextTotalTimeMs = state.totalRaceTimeMs + dtMs
        var nextLapTimeMs = state.currentLapTimeMs + dtMs
        var nextBestLapMs = state.bestLapTimeMs

        if (lapChanged) {
            if (nextBestLapMs == 0L || nextLapTimeMs < nextBestLapMs) {
                nextBestLapMs = nextLapTimeMs
            }
            nextLapTimeMs = 0L
            nextBannerText = if (rawLap == track.laps) "FINAL LAP!" else "LAP $rawLap / ${track.laps}"
            nextBannerTimer = 2.1f
        }

        val finished = nextDistance >= totalDistanceTarget
        if (finished) {
            if (nextBestLapMs == 0L || nextLapTimeMs < nextBestLapMs) {
                nextBestLapMs = nextLapTimeMs
            }
        }

        val rivalsAhead = workingRivals.count { it.progressMeters > nextDistance }
        val position = rivalsAhead + 1

        val speedNorm = (speed / (maxSpeedKmh * 1.15f)).coerceIn(0f, 1f)
        val gear = ((speedNorm * 5.8f).toInt() + 1).coerceIn(1, 6)
        val gearLow = (gear - 1) / 6f
        val gearHigh = gear / 6f
        val rpm = (((speedNorm - gearLow) / (gearHigh - gearLow)) * 0.72f + 0.28f).coerceIn(0.22f, 0.99f)

        val visualYawTarget = (input.steer * (if (isDrifting) 1.0f else 0.55f)).coerceIn(-1f, 1f)
        val visualYaw = lerp(state.playerVisualYaw, visualYawTarget, dt * 10f)
        val horizonScroll = state.horizonScrollX - currentSample.smoothCurvature * speedRatio * dt * 0.42f

        val shake = when {
            rivalTakedown -> 0.85f
            collisionOccurred -> 1.0f
            offTrack -> 0.45f
            nitroBoosted -> 0.22f
            else -> max(0f, state.cameraShake - dt * 4f)
        }

        return state.copy(
            phase = if (finished) RacePhase.FINISHED else RacePhase.RACING,
            playerDistanceMeters = nextDistance,
            playerLaneOffset = laneOffset,
            playerSpeedKmh = speed,
            playerVisualYaw = visualYaw,
            gear = gear,
            rpmNormalized = rpm,
            nitroAmount = nextNitroAmount,
            isNitroActive = canNitro,
            isDrifting = isDrifting,
            isSlipstreaming = slipstreamTarget,
            isOffTrack = offTrack,
            isOnCurb = onCurb,
            boostPadTimerSec = nextBoostPadTimer,
            currentLap = rawLap.coerceAtMost(track.laps),
            currentLapTimeMs = nextLapTimeMs,
            bestLapTimeMs = nextBestLapMs,
            totalRaceTimeMs = nextTotalTimeMs,
            topSpeedReachedKmh = max(state.topSpeedReachedKmh, speed.toInt()),
            driftScore = driftScore,
            activeDriftPoints = activeDrift,
            takedowns = takedowns,
            ammo = ammo,
            maxAmmo = weaponSpec.maxAmmo,
            ammoRechargeTimerSec = rechargeTimer,
            weaponCooldownSec = cooldown,
            weaponLevel = weaponSpec.level,
            muzzleFlashTimerSec = muzzleFlash,
            lockedRivalId = lockedRivalId,
            projectiles = survivingProjectiles,
            impacts = nextImpacts,
            nextProjectileId = nextProjectileId,
            position = position,
            currentCurvature = currentSample.smoothCurvature,
            upcomingCurvature = lookAheadSample.smoothCurvature,
            horizonScrollX = horizonScroll,
            cameraShake = shake,
            lapBannerText = if (nextBannerTimer > 0f) nextBannerText else null,
            lapBannerTimerSec = nextBannerTimer,
            rivals = workingRivals,
            haptics = RaceHapticPulse(
                curbRumble = onCurb && !state.isOnCurb,
                collisionBump = collisionOccurred,
                nitroIgnited = newlyIgnitedNitro,
                lapCompleted = lapChanged || finished,
                boostPadHit = hitBoostPad,
                weaponFired = weaponFired,
                rivalHit = rivalHit,
                rivalTakedown = rivalTakedown
            )
        )
    }

    private fun lerp(a: Float, b: Float, t: Float): Float =
        a + (b - a) * t.coerceIn(0f, 1f)
}

fun formatRaceTime(ms: Long): String {
    if (ms <= 0L) return "--:--.--"
    val totalHundredths = ms / 10L
    val hundredths = totalHundredths % 100L
    val totalSeconds = totalHundredths / 100L
    val seconds = totalSeconds % 60L
    val minutes = totalSeconds / 60L
    return "%02d:%02d.%02d".format(minutes, seconds, hundredths)
}
