package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.CastConnected
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.CarProgressEntity
import com.example.engine.BluetoothControllerHelper
import com.example.engine.ControllerInputManager
import com.example.engine.TvMirrorManager
import com.example.engine.formatRaceTime
import com.example.model.ControlMode
import com.example.model.RaceDifficulty
import com.example.model.RacingCatalog
import com.example.ui.components.CarVectorPreview
import com.example.ui.components.CircuitMiniMap
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.NitroCyan
import com.example.ui.theme.RacingCrimson
import com.example.ui.theme.TrackEmerald
import com.example.ui.viewmodel.ApexUiState

@Composable
fun PaddockScreen(
    uiState: ApexUiState,
    onLaunchRace: () -> Unit,
    onOpenGarage: () -> Unit,
    onOpenCircuits: () -> Unit,
    onOpenApkQr: () -> Unit,
    onOpenControllerSettings: () -> Unit,
    onOpenTvMirror: () -> Unit,
    onSetControlMode: (ControlMode) -> Unit,
    onSetDifficulty: (RaceDifficulty) -> Unit,
    onSetHapticsEnabled: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val profile = uiState.profile
    val selectedCar = RacingCatalog.carById(profile.selectedCarId)
    val carProgress = uiState.carProgress[selectedCar.id]
        ?: CarProgressEntity(carId = selectedCar.id, unlocked = true, liveryId = selectedCar.defaultLiveryId)
    val livery = RacingCatalog.liveryById(carProgress.liveryId)
    val selectedTrack = RacingCatalog.trackById(profile.selectedTrackId)
    val bestTrackLap = uiState.records
        .filter { it.trackId == selectedTrack.id && it.bestLapMs > 0L }
        .minOfOrNull { it.bestLapMs } ?: 0L

    val activeControl = ControlMode.entries.firstOrNull { it.name == profile.controlMode } ?: ControlMode.TOUCH_PADS
    val activeDifficulty = RaceDifficulty.entries.firstOrNull { it.name == profile.difficulty } ?: RaceDifficulty.PRO
    val connectedGamepads by ControllerInputManager.connectedGamepads.collectAsStateWithLifecycle()
    val dualBt by BluetoothControllerHelper.dualStatus.collectAsStateWithLifecycle()
    val displayStatus by TvMirrorManager.displayStatus.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 1. Hero Motorsport Banner
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .height(210.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_hero_paddock),
                        contentDescription = stringResource(R.string.cd_hero_banner),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.25f),
                                        MaterialTheme.colorScheme.background.copy(alpha = 0.94f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = RacingCrimson.copy(alpha = 0.92f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "SEASON SERIES",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                IconButton(
                                    onClick = onOpenTvMirror,
                                    colors = IconButtonDefaults.iconButtonColors(
                                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                                        contentColor = if (displayStatus.isTvConnected) TrackEmerald else NitroCyan
                                    ),
                                    modifier = Modifier.testTag("open_tv_mirror_hero_button")
                                ) {
                                    Icon(
                                        imageVector = if (displayStatus.isTvConnected) Icons.Default.CastConnected else Icons.Default.Cast,
                                        contentDescription = stringResource(R.string.cd_tv_mirror)
                                    )
                                }
                                IconButton(
                                    onClick = onOpenApkQr,
                                    colors = IconButtonDefaults.iconButtonColors(
                                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                                        contentColor = NitroCyan
                                    ),
                                    modifier = Modifier.testTag("open_apk_qr_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.QrCode2,
                                        contentDescription = "Open full-screen GitHub APK QR code"
                                    )
                                }
                                CreditsBadge(credits = profile.credits)
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "APEX RUSH",
                                style = MaterialTheme.typography.displayLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                MiniHeroStat(Icons.Default.EmojiEvents, "${profile.totalWins} WINS", ChampionshipGold)
                                MiniHeroStat(Icons.Default.Speed, "${profile.highestSpeedKmh} KM/H MAX", NitroCyan)
                            }
                        }
                    }
                }
            }
        }

        // 2. Active Loadout & Race Launch Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = selectedCar.className,
                                style = MaterialTheme.typography.labelSmall,
                                color = NitroCyan
                            )
                            Text(
                                text = selectedCar.name,
                                style = MaterialTheme.typography.headlineLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${selectedCar.effectiveTopSpeedKmh(carProgress.engineLevel)} KM/H TOP  •  ${livery.name}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Surface(
                            onClick = onOpenGarage,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.testTag("paddock_garage_shortcut")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Build,
                                    contentDescription = null,
                                    tint = NitroCyan,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text("TUNE", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }

                    CarVectorPreview(
                        car = selectedCar,
                        livery = livery,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(110.dp)
                    )

                    // Car Performance Bars
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val speedRatio = (selectedCar.effectiveTopSpeedKmh(carProgress.engineLevel) / 382f).coerceIn(0f, 1f)
                        val accelRatio = (selectedCar.effectiveAcceleration(carProgress.accelLevel) / 1.15f).coerceIn(0f, 1f)
                        val gripRatio = (selectedCar.effectiveHandling(carProgress.tiresLevel) / 1.08f).coerceIn(0f, 1f)
                        val weaponRatio = (carProgress.weaponLevel / 5f).coerceIn(0f, 1f)
                        StatMeterBar("SPEED", speedRatio, RacingCrimson, Modifier.weight(1f))
                        StatMeterBar("ACCEL", accelRatio, ChampionshipGold, Modifier.weight(1f))
                        StatMeterBar("GRIP", gripRatio, TrackEmerald, Modifier.weight(1f))
                        StatMeterBar("WEAPONS", weaponRatio, NitroCyan, Modifier.weight(1f))
                    }

                    // Active Track Strip (clickable to change track)
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenCircuits)
                            .testTag("paddock_circuit_selector")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircuitMiniMap(
                                track = selectedTrack,
                                accentColor = NitroCyan,
                                modifier = Modifier.size(48.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "CIRCUIT  •  ${selectedTrack.laps} LAPS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = selectedTrack.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "BEST LAP: ${formatRaceTime(bestTrackLap)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TrackEmerald
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Change circuit",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Primary Race Launch CTA
                    Button(
                        onClick = onLaunchRace,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = RacingCrimson,
                            contentColor = Color.White
                        ),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .testTag("race_now_button")
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(26.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.cta_race_now),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // 3. Controls & Difficulty Configuration Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = stringResource(R.string.label_controls),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ControlMode.entries.forEach { mode ->
                            val selected = mode == activeControl
                            val modeIcon = when (mode) {
                                ControlMode.TOUCH_PADS -> Icons.Default.TouchApp
                                ControlMode.TILT_STEER -> Icons.Default.ScreenRotation
                                ControlMode.GAMEPAD -> Icons.Default.Gamepad
                            }
                            Surface(
                                onClick = { onSetControlMode(mode) },
                                color = if (selected) {
                                    NitroCyan.copy(alpha = 0.18f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                shape = MaterialTheme.shapes.medium,
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) NitroCyan else MaterialTheme.colorScheme.outline
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("control_mode_${mode.name.lowercase()}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = modeIcon,
                                        contentDescription = null,
                                        tint = if (selected) NitroCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) NitroCyan else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    // Bluetooth Controller Pairing & Custom Mapping Entry
                    val hasGamepad = connectedGamepads.isNotEmpty()
                    Surface(
                        onClick = onOpenControllerSettings,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(
                            1.dp,
                            if (hasGamepad) TrackEmerald.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("open_controller_settings_button")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = if (hasGamepad) Icons.Default.BluetoothConnected else Icons.Default.Bluetooth,
                                contentDescription = stringResource(R.string.cd_controller_settings),
                                tint = if (hasGamepad) TrackEmerald else NitroCyan,
                                modifier = Modifier.size(22.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Bluetooth Controller & Mapping",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (hasGamepad) {
                                        "Connected: ${connectedGamepads.first().name} • Tap to remap"
                                    } else {
                                        "Pair gamepad & customize throttle, drift, nitro, fire"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (hasGamepad) TrackEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(
                                color = (if (hasGamepad) TrackEmerald else NitroCyan).copy(alpha = 0.16f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = if (hasGamepad) "READY" else "SETUP",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (hasGamepad) TrackEmerald else NitroCyan,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // TV Screen Mirroring & Dual Bluetooth Entry
                    val tvReady = displayStatus.isTvConnected || dualBt.isDualBluetoothActive
                    Surface(
                        onClick = onOpenTvMirror,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(
                            1.dp,
                            if (tvReady) TrackEmerald.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("open_tv_mirror_button")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = if (displayStatus.isTvConnected) Icons.Default.CastConnected else Icons.Default.Cast,
                                contentDescription = stringResource(R.string.cd_tv_mirror),
                                tint = if (tvReady) TrackEmerald else NitroCyan,
                                modifier = Modifier.size(22.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Mirror to TV & 2× Bluetooth",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = when {
                                        displayStatus.isTvConnected ->
                                            "TV: ${displayStatus.primaryTvName ?: "Connected"} • ${dualBt.activeSimultaneousCount} BT"
                                        dualBt.isDualBluetoothActive ->
                                            "2× BT Active (Controller + ${dualBt.audioOutputRouteLabel})"
                                        else ->
                                            "Cast screen to TV & pair TV + Controller Bluetooth"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (tvReady) TrackEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(
                                color = (if (tvReady) TrackEmerald else ChampionshipGold).copy(alpha = 0.16f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = if (displayStatus.isTvConnected) "TV ON" else "${dualBt.activeSimultaneousCount}/2 BT",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (tvReady) TrackEmerald else ChampionshipGold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Text(
                        text = stringResource(R.string.label_difficulty),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RaceDifficulty.entries.forEach { diff ->
                            val selected = diff == activeDifficulty
                            Surface(
                                onClick = { onSetDifficulty(diff) },
                                color = if (selected) {
                                    ChampionshipGold.copy(alpha = 0.2f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                shape = MaterialTheme.shapes.small,
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) ChampionshipGold else MaterialTheme.colorScheme.outline
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("difficulty_${diff.name.lowercase()}")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "${diff.label.uppercase()} ${diff.rewardMultiplier}x",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) ChampionshipGold else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    // Haptics toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Vibration,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Column {
                                Text(
                                    text = "Tactile Curb & Nitro Haptics",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Vibrate on apex curbs, boosts, and bumps",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = profile.hapticsEnabled,
                            onCheckedChange = onSetHapticsEnabled,
                            modifier = Modifier.testTag("haptics_switch")
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CreditsBadge(credits: Int, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
        shape = CircleShape,
        border = BorderStroke(1.dp, ChampionshipGold.copy(alpha = 0.65f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Flag,
                contentDescription = null,
                tint = ChampionshipGold,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = "$credits CR",
                style = MaterialTheme.typography.labelLarge,
                color = ChampionshipGold
            )
        }
    }
}

@Composable
private fun MiniHeroStat(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    color: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(15.dp))
        Text(text = text, style = MaterialTheme.typography.labelMedium, color = color)
    }
}

@Composable
fun StatMeterBar(
    label: String,
    fraction: Float,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "${(fraction * 100).toInt()}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction.coerceIn(0f, 1f))
                    .height(6.dp)
                    .background(color)
            )
        }
    }
}
