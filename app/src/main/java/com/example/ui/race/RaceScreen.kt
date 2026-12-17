package com.example.ui.race

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.CarProgressEntity
import com.example.data.repository.RaceFinishSummary
import com.example.engine.RaceInput
import com.example.engine.RacePhase
import com.example.engine.RacePhysicsEngine
import com.example.engine.RaceState
import com.example.engine.formatRaceTime
import com.example.engine.rememberTiltSteerInput
import com.example.model.CarSpec
import com.example.model.ControlMode
import com.example.model.RaceDifficulty
import com.example.model.RacingCatalog
import com.example.model.TrackSpec
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.NitroCyan
import com.example.ui.theme.RacingCrimson
import com.example.ui.theme.TrackEmerald
import com.example.ui.theme.WarningAmber
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun RaceScreen(
    car: CarSpec,
    carProgress: CarProgressEntity,
    track: TrackSpec,
    controlMode: ControlMode,
    difficulty: RaceDifficulty,
    hapticsEnabled: Boolean,
    onToggleControlMode: (ControlMode) -> Unit,
    onRecordRaceFinish: suspend (
        position: Int,
        totalTimeMs: Long,
        bestLapMs: Long,
        topSpeedKmh: Int,
        driftScore: Int,
        takedowns: Int
    ) -> RaceFinishSummary,
    onExitToPaddock: () -> Unit
) {
    val livery = remember(carProgress.liveryId) { RacingCatalog.liveryById(carProgress.liveryId) }
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var raceKey by remember { mutableStateOf(0) }
    var raceState by remember(raceKey, track.id, car.id) {
        mutableStateOf(
            RacePhysicsEngine.createInitialState(
                track = track,
                car = car,
                engineLevel = carProgress.engineLevel,
                weaponLevel = carProgress.weaponLevel,
                difficulty = difficulty
            )
        )
    }
    var finishSummary by remember(raceKey) { mutableStateOf<RaceFinishSummary?>(null) }

    var steerLeftHeld by remember { mutableStateOf(false) }
    var steerRightHeld by remember { mutableStateOf(false) }
    var brakeDriftHeld by remember { mutableStateOf(false) }
    var nitroHeld by remember { mutableStateOf(false) }
    var fireHeld by remember { mutableStateOf(false) }
    var autoThrottle by remember { mutableStateOf(true) }
    var manualThrottleHeld by remember { mutableStateOf(false) }

    val tiltSteer by rememberTiltSteerInput(enabled = controlMode == ControlMode.TILT_STEER)

    BackHandler {
        when (raceState.phase) {
            RacePhase.RACING, RacePhase.COUNTDOWN -> {
                raceState = raceState.copy(phase = RacePhase.PAUSED)
            }
            RacePhase.PAUSED -> {
                raceState = raceState.copy(phase = RacePhase.RACING)
            }
            RacePhase.FINISHED -> onExitToPaddock()
        }
    }

    // 60fps simulation loop
    LaunchedEffect(raceKey, raceState.phase) {
        if (raceState.phase == RacePhase.PAUSED || raceState.phase == RacePhase.FINISHED) {
            return@LaunchedEffect
        }
        var lastNanos = 0L
        while (raceState.phase == RacePhase.COUNTDOWN || raceState.phase == RacePhase.RACING) {
            withFrameNanos { frameNanos ->
                if (lastNanos == 0L) {
                    lastNanos = frameNanos
                    return@withFrameNanos
                }
                val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                lastNanos = frameNanos

                val touchSteer = when {
                    steerLeftHeld && !steerRightHeld -> -1f
                    steerRightHeld && !steerLeftHeld -> 1f
                    else -> 0f
                }
                val combinedSteer = if (controlMode == ControlMode.TILT_STEER) {
                    if (touchSteer != 0f) touchSteer else tiltSteer
                } else {
                    touchSteer
                }

                val input = RaceInput(
                    throttle = if (autoThrottle) !brakeDriftHeld else manualThrottleHeld,
                    brake = brakeDriftHeld,
                    steer = combinedSteer,
                    nitro = nitroHeld,
                    drift = brakeDriftHeld && abs(combinedSteer) > 0.2f,
                    fire = fireHeld
                )

                val nextState = RacePhysicsEngine.step(
                    state = raceState,
                    input = input,
                    track = track,
                    car = car,
                    engineLevel = carProgress.engineLevel,
                    accelLevel = carProgress.accelLevel,
                    tiresLevel = carProgress.tiresLevel,
                    weaponLevel = carProgress.weaponLevel,
                    difficulty = difficulty,
                    dtSeconds = dt
                )
                raceState = nextState

                if (hapticsEnabled) {
                    when {
                        nextState.haptics.rivalTakedown || nextState.haptics.collisionBump || nextState.haptics.lapCompleted ->
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        nextState.haptics.weaponFired || nextState.haptics.rivalHit || nextState.haptics.nitroIgnited || nextState.haptics.boostPadHit || nextState.haptics.curbRumble ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                }

                if (nextState.phase == RacePhase.FINISHED && finishSummary == null) {
                    scope.launch {
                        finishSummary = onRecordRaceFinish(
                            nextState.position,
                            nextState.totalRaceTimeMs,
                            nextState.bestLapTimeMs,
                            nextState.topSpeedReachedKmh,
                            nextState.driftScore,
                            nextState.takedowns
                        )
                    }
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        RaceCanvas(
            state = raceState,
            track = track,
            playerLivery = livery,
            modifier = Modifier.fillMaxSize()
        )

        TopRaceHud(
            state = raceState,
            track = track,
            onPauseClick = {
                if (raceState.phase == RacePhase.RACING || raceState.phase == RacePhase.COUNTDOWN) {
                    raceState = raceState.copy(phase = RacePhase.PAUSED)
                }
            },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 12.dp, vertical = 8.dp)
        )

        CenterRaceOverlay(
            state = raceState,
            modifier = Modifier.align(Alignment.Center)
        )

        if (raceState.phase == RacePhase.COUNTDOWN || raceState.phase == RacePhase.RACING) {
            BottomRaceControlsAndCluster(
                state = raceState,
                controlMode = controlMode,
                autoThrottle = autoThrottle,
                steerLeftHeld = steerLeftHeld,
                steerRightHeld = steerRightHeld,
                brakeDriftHeld = brakeDriftHeld,
                nitroHeld = nitroHeld,
                fireHeld = fireHeld,
                manualThrottleHeld = manualThrottleHeld,
                onSteerLeftChanged = { steerLeftHeld = it },
                onSteerRightChanged = { steerRightHeld = it },
                onBrakeDriftChanged = { brakeDriftHeld = it },
                onNitroChanged = { nitroHeld = it },
                onFireChanged = { fireHeld = it },
                onManualThrottleChanged = { manualThrottleHeld = it },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            )
        }

        AnimatedVisibility(
            visible = raceState.phase == RacePhase.PAUSED,
            enter = fadeIn() + scaleIn(initialScale = 0.94f),
            exit = fadeOut()
        ) {
            PauseOverlay(
                track = track,
                controlMode = controlMode,
                autoThrottle = autoThrottle,
                onResume = { raceState = raceState.copy(phase = RacePhase.RACING) },
                onRestart = {
                    finishSummary = null
                    raceKey += 1
                },
                onToggleControl = {
                    val next = if (controlMode == ControlMode.TOUCH_PADS) {
                        ControlMode.TILT_STEER
                    } else {
                        ControlMode.TOUCH_PADS
                    }
                    onToggleControlMode(next)
                },
                onToggleAutoThrottle = { autoThrottle = !autoThrottle },
                onExit = onExitToPaddock
            )
        }

        AnimatedVisibility(
            visible = raceState.phase == RacePhase.FINISHED,
            enter = fadeIn() + scaleIn(initialScale = 0.94f),
            exit = fadeOut()
        ) {
            PostRaceSummaryOverlay(
                state = raceState,
                track = track,
                summary = finishSummary,
                onRaceAgain = {
                    finishSummary = null
                    raceKey += 1
                },
                onExitToPaddock = onExitToPaddock
            )
        }
    }
}

@Composable
private fun TopRaceHud(
    state: RaceState,
    track: TrackSpec,
    onPauseClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column {
                        Text(
                            text = "POS",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "P${state.position}/6",
                            style = MaterialTheme.typography.titleLarge,
                            color = when (state.position) {
                                1 -> ChampionshipGold
                                2, 3 -> NitroCyan
                                else -> MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(26.dp)
                            .background(MaterialTheme.colorScheme.outline)
                    )
                    Column {
                        Text(
                            text = "LAP",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${state.currentLap}/${state.totalLaps}",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(26.dp)
                            .background(MaterialTheme.colorScheme.outline)
                    )
                    Column {
                        Text(
                            text = "KO",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${state.takedowns}",
                            style = MaterialTheme.typography.titleLarge,
                            color = RacingCrimson
                        )
                    }
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = formatRaceTime(state.currentLapTimeMs),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = MaterialTheme.typography.labelLarge.fontFamily
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "BEST ${formatRaceTime(state.bestLapTimeMs)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TrackEmerald
                    )
                }
            }

            IconButton(
                onClick = onPauseClick,
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                    contentColor = MaterialTheme.colorScheme.onSurface
                ),
                modifier = Modifier.testTag("pause_race_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Pause,
                    contentDescription = stringResource(R.string.cd_pause_race)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val totalTarget = (track.totalLapMeters * track.laps).coerceAtLeast(1f)
            val progress = (state.playerDistanceMeters / totalTarget).coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.75f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .height(6.dp)
                        .background(
                            Brush.horizontalGradient(listOf(NitroCyan, RacingCrimson))
                        )
                )
            }

            val sharpTurn = abs(state.upcomingCurvature) > 0.42f
            if (sharpTurn) {
                val turnRight = state.upcomingCurvature > 0f
                Surface(
                    color = WarningAmber.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (turnRight) {
                                Icons.AutoMirrored.Filled.KeyboardArrowRight
                            } else {
                                Icons.AutoMirrored.Filled.KeyboardArrowLeft
                            },
                            contentDescription = null,
                            tint = Color.Black,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (abs(state.upcomingCurvature) > 0.75f) "HAIRPIN" else "APEX",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.Black,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CenterRaceOverlay(
    state: RaceState,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(bottom = 60.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (state.phase == RacePhase.COUNTDOWN) {
            val number = when {
                state.countdownTimerSec > 2.1f -> "3"
                state.countdownTimerSec > 1.1f -> "2"
                else -> "1"
            }
            Text(
                text = number,
                style = MaterialTheme.typography.displayLarge.copy(fontSize = 76.sp),
                color = if (number == "1") TrackEmerald else ChampionshipGold
            )
            Text(
                text = "WEAPONS ARMED",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        state.lapBannerText?.let { banner ->
            Surface(
                color = if (banner.startsWith("TAKEDOWN")) ChampionshipGold else RacingCrimson.copy(alpha = 0.92f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = banner,
                    style = MaterialTheme.typography.titleLarge,
                    color = if (banner.startsWith("TAKEDOWN")) Color.Black else Color.White,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                )
            }
        }

        if (state.lockedRivalId != null && state.phase == RacePhase.RACING) {
            Surface(
                color = RacingCrimson.copy(alpha = 0.24f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, RacingCrimson)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.GpsFixed,
                        contentDescription = null,
                        tint = RacingCrimson,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "TARGET LOCKED",
                        style = MaterialTheme.typography.labelSmall,
                        color = RacingCrimson
                    )
                }
            }
        }

        if (state.isDrifting && state.activeDriftPoints > 0) {
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, ChampionshipGold)
            ) {
                Text(
                    text = "DRIFT +${state.activeDriftPoints}",
                    style = MaterialTheme.typography.labelLarge,
                    color = ChampionshipGold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }
        }

        if (state.isSlipstreaming) {
            Surface(
                color = NitroCyan.copy(alpha = 0.22f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, NitroCyan)
            ) {
                Text(
                    text = "SLIPSTREAM +SPEED",
                    style = MaterialTheme.typography.labelSmall,
                    color = NitroCyan,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                )
            }
        }

        if (state.isOffTrack) {
            Surface(
                color = RacingCrimson.copy(alpha = 0.25f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, RacingCrimson)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = RacingCrimson,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "OFF TRACK",
                        style = MaterialTheme.typography.labelSmall,
                        color = RacingCrimson
                    )
                }
            }
        }
    }
}

@Composable
private fun BottomRaceControlsAndCluster(
    state: RaceState,
    controlMode: ControlMode,
    autoThrottle: Boolean,
    steerLeftHeld: Boolean,
    steerRightHeld: Boolean,
    brakeDriftHeld: Boolean,
    nitroHeld: Boolean,
    fireHeld: Boolean,
    manualThrottleHeld: Boolean,
    onSteerLeftChanged: (Boolean) -> Unit,
    onSteerRightChanged: (Boolean) -> Unit,
    onBrakeDriftChanged: (Boolean) -> Unit,
    onNitroChanged: (Boolean) -> Unit,
    onFireChanged: (Boolean) -> Unit,
    onManualThrottleChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Digital Telemetry Bar (Speed, Gear, RPM, Nitro, Ammo)
        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "${state.playerSpeedKmh.toInt()}",
                        style = MaterialTheme.typography.displayMedium,
                        color = if (state.isNitroActive) NitroCyan else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "KM/H",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 5.dp)
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // RPM bar
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(state.rpmNormalized.coerceIn(0f, 1f))
                                .height(5.dp)
                                .background(
                                    when {
                                        state.rpmNormalized > 0.85f -> RacingCrimson
                                        state.rpmNormalized > 0.65f -> ChampionshipGold
                                        else -> TrackEmerald
                                    }
                                )
                        )
                    }
                    // Nitro bar
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(state.nitroAmount.coerceIn(0f, 1f))
                                .height(5.dp)
                                .background(NitroCyan)
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Text(
                            text = "${state.ammo}/${state.maxAmmo}",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (state.ammo > 0) WarningAmber else RacingCrimson,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Text(
                            text = "G${state.gear}",
                            style = MaterialTheme.typography.titleMedium,
                            color = ChampionshipGold,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        // Ergonomic Controls Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (controlMode == ControlMode.TOUCH_PADS) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HoldControlPad(
                        label = null,
                        icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = stringResource(R.string.cd_steer_left),
                        isActive = steerLeftHeld,
                        accentColor = MaterialTheme.colorScheme.onSurface,
                        onHoldChanged = onSteerLeftChanged,
                        modifier = Modifier
                            .size(width = 70.dp, height = 66.dp)
                            .testTag("steer_left_pad")
                    )
                    HoldControlPad(
                        label = null,
                        icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = stringResource(R.string.cd_steer_right),
                        isActive = steerRightHeld,
                        accentColor = MaterialTheme.colorScheme.onSurface,
                        onHoldChanged = onSteerRightChanged,
                        modifier = Modifier
                            .size(width = 70.dp, height = 66.dp)
                            .testTag("steer_right_pad")
                    )
                }
            } else {
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, NitroCyan.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = "TILT\nSTEER",
                        style = MaterialTheme.typography.labelMedium,
                        color = NitroCyan,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HoldControlPad(
                    label = "DRIFT",
                    icon = null,
                    contentDescription = stringResource(R.string.cd_brake_drift),
                    isActive = brakeDriftHeld,
                    accentColor = RacingCrimson,
                    onHoldChanged = onBrakeDriftChanged,
                    modifier = Modifier
                        .size(width = 64.dp, height = 66.dp)
                        .testTag("drift_brake_pad")
                )

                val fireAccent = if (state.lockedRivalId != null) RacingCrimson else WarningAmber
                HoldControlPad(
                    label = "FIRE",
                    icon = Icons.Default.GpsFixed,
                    contentDescription = stringResource(R.string.cd_fire_weapon),
                    isActive = fireHeld,
                    accentColor = fireAccent,
                    onHoldChanged = onFireChanged,
                    modifier = Modifier
                        .size(width = 68.dp, height = 66.dp)
                        .testTag("fire_weapon_pad")
                )

                HoldControlPad(
                    label = "NITRO",
                    icon = Icons.Default.Bolt,
                    contentDescription = stringResource(R.string.cd_nitro_boost),
                    isActive = nitroHeld,
                    accentColor = NitroCyan,
                    onHoldChanged = onNitroChanged,
                    modifier = Modifier
                        .size(width = 68.dp, height = 66.dp)
                        .testTag("nitro_pad")
                )

                if (!autoThrottle) {
                    HoldControlPad(
                        label = "GAS",
                        icon = Icons.Default.Speed,
                        contentDescription = stringResource(R.string.cd_throttle),
                        isActive = manualThrottleHeld,
                        accentColor = TrackEmerald,
                        onHoldChanged = onManualThrottleChanged,
                        modifier = Modifier
                            .size(width = 60.dp, height = 66.dp)
                            .testTag("gas_pad")
                    )
                }
            }
        }
    }
}

@Composable
private fun HoldControlPad(
    label: String?,
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
    contentDescription: String,
    isActive: Boolean,
    accentColor: Color,
    onHoldChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = if (isActive) {
        accentColor.copy(alpha = 0.34f)
    } else {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.84f)
    }
    val borderColor = if (isActive) accentColor else MaterialTheme.colorScheme.outline

    Surface(
        color = bg,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(if (isActive) 2.dp else 1.dp, borderColor),
        modifier = modifier.pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                onHoldChanged(true)
                try {
                    while (true) {
                        val event = awaitPointerEvent()
                        if (event.changes.none { it.pressed }) {
                            break
                        }
                    }
                } finally {
                    onHoldChanged(false)
                }
            }
        }
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = if (isActive) accentColor else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(if (label == null) 32.dp else 20.dp)
                )
            }
            if (label != null) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isActive) accentColor else MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun PauseOverlay(
    track: TrackSpec,
    controlMode: ControlMode,
    autoThrottle: Boolean,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onToggleControl: () -> Unit,
    onToggleAutoThrottle: () -> Unit,
    onExit: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f)),
        contentAlignment = Alignment.Center
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth(0.88f)
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "RACE PAUSED",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = track.name.uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = NitroCyan
                )

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = onResume,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("resume_race_button")
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.cta_resume), style = MaterialTheme.typography.titleMedium)
                }

                OutlinedButton(
                    onClick = onToggleControl,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("STEERING: ${controlMode.label.uppercase()}")
                }

                OutlinedButton(
                    onClick = onToggleAutoThrottle,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(if (autoThrottle) "AUTO-GAS: ON" else "AUTO-GAS: OFF (MANUAL)")
                }

                OutlinedButton(
                    onClick = onRestart,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.cta_restart))
                }

                OutlinedButton(
                    onClick = onExit,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = RacingCrimson),
                    border = BorderStroke(1.dp, RacingCrimson.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(stringResource(R.string.cta_exit_paddock))
                }
            }
        }
    }
}

@Composable
private fun PostRaceSummaryOverlay(
    state: RaceState,
    track: TrackSpec,
    summary: RaceFinishSummary?,
    onRaceAgain: () -> Unit,
    onExitToPaddock: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.78f)),
        contentAlignment = Alignment.Center
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.5.dp, if (state.position == 1) ChampionshipGold else MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .widthIn(max = 440.dp)
                .fillMaxWidth(0.90f)
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val placeText = when (state.position) {
                    1 -> "1ST PLACE VICTORY"
                    2 -> "2ND PLACE PODIUM"
                    3 -> "3RD PLACE PODIUM"
                    else -> "${state.position}TH PLACE FINISH"
                }
                Icon(
                    imageVector = Icons.Default.EmojiEvents,
                    contentDescription = null,
                    tint = if (state.position == 1) ChampionshipGold else NitroCyan,
                    modifier = Modifier.size(44.dp)
                )
                Text(
                    text = placeText,
                    style = MaterialTheme.typography.headlineLarge,
                    color = if (state.position == 1) ChampionshipGold else MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = track.name.uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (summary?.isNewTrackRecord == true) {
                    Surface(
                        color = TrackEmerald.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, TrackEmerald)
                    ) {
                        Text(
                            text = "NEW TRACK LAP RECORD!",
                            style = MaterialTheme.typography.labelLarge,
                            color = TrackEmerald,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SummaryStatRow("TOTAL TIME", formatRaceTime(state.totalRaceTimeMs))
                    SummaryStatRow("BEST LAP", formatRaceTime(state.bestLapTimeMs))
                    SummaryStatRow("TOP SPEED", "${state.topSpeedReachedKmh} KM/H")
                    SummaryStatRow("DRIFT SCORE", "${state.driftScore} PTS")
                    SummaryStatRow("TAKEDOWNS", "${state.takedowns} KO", RacingCrimson)
                    SummaryStatRow(
                        label = "CREDITS EARNED",
                        value = summary?.let { "+${it.creditsEarned} CR" } ?: "...",
                        valueColor = ChampionshipGold
                    )
                }

                Spacer(Modifier.height(4.dp))

                Button(
                    onClick = onRaceAgain,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("race_again_button")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("RACE AGAIN", style = MaterialTheme.typography.titleMedium)
                }

                OutlinedButton(
                    onClick = onExitToPaddock,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("finish_paddock_button")
                ) {
                    Text(stringResource(R.string.cta_exit_paddock))
                }
            }
        }
    }
}

@Composable
private fun SummaryStatRow(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = valueColor
        )
    }
}
