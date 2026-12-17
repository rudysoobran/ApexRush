package com.example

import com.example.engine.RaceInput
import com.example.engine.RacePhase
import com.example.engine.RacePhysicsEngine
import com.example.engine.formatRaceTime
import com.example.model.RaceDifficulty
import com.example.model.RacingCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RacePhysicsTest {

    @Test
    fun countdownTransitionsToRacingAfterTimerElapses() {
        val track = RacingCatalog.trackById("neon_tokyo")
        val car = RacingCatalog.carById("valkyrie_rs")
        var state = RacePhysicsEngine.createInitialState(track, car, 1, 1, RaceDifficulty.PRO)

        assertEquals(RacePhase.COUNTDOWN, state.phase)
        repeat(80) {
            state = RacePhysicsEngine.step(
                state = state,
                input = RaceInput(),
                track = track,
                car = car,
                engineLevel = 1,
                accelLevel = 1,
                tiresLevel = 1,
                weaponLevel = 1,
                difficulty = RaceDifficulty.PRO,
                dtSeconds = 0.05f
            )
        }
        assertEquals(RacePhase.RACING, state.phase)
        assertTrue(state.playerSpeedKmh > 50f)
    }

    @Test
    fun nitroIncreasesSpeedAndConsumesBoost() {
        val track = RacingCatalog.trackById("neon_tokyo")
        val car = RacingCatalog.carById("solaris_v10")
        var state = RacePhysicsEngine.createInitialState(track, car, 2, 1, RaceDifficulty.ROOKIE)
            .copy(phase = RacePhase.RACING, countdownTimerSec = 0f, playerSpeedKmh = 180f, nitroAmount = 0.8f)

        val initialNitro = state.nitroAmount
        repeat(15) {
            state = RacePhysicsEngine.step(
                state = state,
                input = RaceInput(throttle = true, nitro = true),
                track = track,
                car = car,
                engineLevel = 2,
                accelLevel = 2,
                tiresLevel = 1,
                weaponLevel = 1,
                difficulty = RaceDifficulty.ROOKIE,
                dtSeconds = 0.04f
            )
        }
        assertTrue(state.isNitroActive)
        assertTrue(state.playerSpeedKmh > 180f)
        assertTrue(state.nitroAmount < initialNitro)
    }

    @Test
    fun driftingEarnsDriftScoreAndRechargesNitro() {
        val track = RacingCatalog.trackById("alpine_pass")
        val car = RacingCatalog.carById("kuro_gtr")
        var state = RacePhysicsEngine.createInitialState(track, car, 1, 1, RaceDifficulty.PRO)
            .copy(phase = RacePhase.RACING, countdownTimerSec = 0f, playerSpeedKmh = 165f, nitroAmount = 0.25f)

        repeat(20) {
            state = RacePhysicsEngine.step(
                state = state,
                input = RaceInput(throttle = true, steer = -0.8f, drift = true),
                track = track,
                car = car,
                engineLevel = 1,
                accelLevel = 1,
                tiresLevel = 2,
                weaponLevel = 1,
                difficulty = RaceDifficulty.PRO,
                dtSeconds = 0.04f
            )
        }
        assertTrue(state.driftScore > 0)
        assertTrue(state.nitroAmount > 0.25f)
    }

    @Test
    fun firingWeaponsDamagesAndTakesDownRivalAhead() {
        val track = RacingCatalog.trackById("neon_tokyo")
        val car = RacingCatalog.carById("valkyrie_rs")
        var state = RacePhysicsEngine.createInitialState(track, car, 1, 5, RaceDifficulty.ROOKIE)
            .copy(phase = RacePhase.RACING, countdownTimerSec = 0f, playerSpeedKmh = 210f)

        // Align player directly behind first rival
        val target = state.rivals.first().copy(progressMeters = state.playerDistanceMeters + 16f, laneOffset = 0f)
        state = state.copy(
            playerLaneOffset = 0f,
            rivals = listOf(target) + state.rivals.drop(1)
        )

        repeat(35) {
            state = RacePhysicsEngine.step(
                state = state,
                input = RaceInput(throttle = true, fire = true),
                track = track,
                car = car,
                engineLevel = 1,
                accelLevel = 1,
                tiresLevel = 1,
                weaponLevel = 5,
                difficulty = RaceDifficulty.ROOKIE,
                dtSeconds = 0.03f
            )
        }

        assertTrue(state.ammo < state.maxAmmo || state.takedowns > 0)
        assertTrue(state.takedowns >= 1)
    }

    @Test
    fun accelerationUpgradeImprovesLaunchSpeed() {
        val track = RacingCatalog.trackById("desert_canyon")
        val car = RacingCatalog.carById("valkyrie_rs")

        var baseState = RacePhysicsEngine.createInitialState(track, car, 1, 1, RaceDifficulty.PRO)
            .copy(phase = RacePhase.RACING, countdownTimerSec = 0f, playerSpeedKmh = 0f)
        var tunedState = RacePhysicsEngine.createInitialState(track, car, 1, 1, RaceDifficulty.PRO)
            .copy(phase = RacePhase.RACING, countdownTimerSec = 0f, playerSpeedKmh = 0f)

        repeat(25) {
            baseState = RacePhysicsEngine.step(
                baseState, RaceInput(throttle = true), track, car,
                engineLevel = 1, accelLevel = 1, tiresLevel = 1, weaponLevel = 1,
                difficulty = RaceDifficulty.PRO, dtSeconds = 0.04f
            )
            tunedState = RacePhysicsEngine.step(
                tunedState, RaceInput(throttle = true), track, car,
                engineLevel = 1, accelLevel = 5, tiresLevel = 1, weaponLevel = 1,
                difficulty = RaceDifficulty.PRO, dtSeconds = 0.04f
            )
        }
        assertTrue(tunedState.playerSpeedKmh > baseState.playerSpeedKmh)
    }

    @Test
    fun formatRaceTimeFormatsMinutesSecondsHundredths() {
        assertEquals("--:--.--", formatRaceTime(0L))
        assertEquals("01:05.42", formatRaceTime(65_420L))
    }
}
