package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Upgrade
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.CarProgressEntity
import com.example.model.RacingCatalog
import com.example.model.UpgradePart
import com.example.ui.components.CarVectorPreview
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.NitroCyan
import com.example.ui.theme.RacingCrimson
import com.example.ui.theme.TrackEmerald
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.ApexUiState

@Composable
fun GarageScreen(
    uiState: ApexUiState,
    onSelectCar: (String) -> Unit,
    onUnlockCar: (String) -> Unit,
    onUpgradePart: (String, UpgradePart) -> Unit,
    onSetLivery: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    var inspectedCarId by remember(uiState.profile.selectedCarId) {
        mutableStateOf(uiState.profile.selectedCarId)
    }
    val inspectedCar = RacingCatalog.carById(inspectedCarId)
    val progress = uiState.carProgress[inspectedCar.id] ?: CarProgressEntity(
        carId = inspectedCar.id,
        unlocked = inspectedCar.unlockCost == 0,
        liveryId = inspectedCar.defaultLiveryId
    )
    val livery = RacingCatalog.liveryById(progress.liveryId)
    val weaponSpec = RacingCatalog.weaponForLevel(progress.weaponLevel)
    val isEquipped = uiState.profile.selectedCarId == inspectedCar.id

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Row(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "GARAGE & ARMORY",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Upgrade speed, acceleration, handling & weapons",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                CreditsBadge(credits = uiState.profile.credits)
            }
        }

        // Car Selector Carousel
        item {
            LazyRow(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(RacingCatalog.cars, key = { it.id }) { car ->
                    val prog = uiState.carProgress[car.id]
                    val unlocked = prog?.unlocked ?: (car.unlockCost == 0)
                    val selected = car.id == inspectedCarId
                    val equipped = car.id == uiState.profile.selectedCarId
                    val carLivery = RacingCatalog.liveryById(prog?.liveryId ?: car.defaultLiveryId)

                    Card(
                        onClick = { inspectedCarId = car.id },
                        colors = CardDefaults.cardColors(
                            containerColor = if (selected) {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            } else {
                                MaterialTheme.colorScheme.surface
                            }
                        ),
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) NitroCyan else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .size(width = 165.dp, height = 132.dp)
                            .testTag("garage_car_tab_${car.id}")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(10.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = car.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (!unlocked) {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = "Locked",
                                        tint = ChampionshipGold,
                                        modifier = Modifier.size(14.dp)
                                    )
                                } else if (equipped) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Equipped",
                                        tint = TrackEmerald,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }

                            CarVectorPreview(
                                car = car,
                                livery = carLivery,
                                locked = !unlocked,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(62.dp)
                            )

                            Text(
                                text = when {
                                    equipped -> "EQUIPPED"
                                    unlocked -> "OWNED"
                                    else -> "${car.unlockCost} CR"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = when {
                                    equipped -> TrackEmerald
                                    unlocked -> NitroCyan
                                    else -> ChampionshipGold
                                }
                            )
                        }
                    }
                }
            }
        }

        // Inspected Car Showcase Card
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
                    Column {
                        Text(
                            text = inspectedCar.className,
                            style = MaterialTheme.typography.labelSmall,
                            color = NitroCyan
                        )
                        Text(
                            text = inspectedCar.name,
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = inspectedCar.tagline,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    CarVectorPreview(
                        car = inspectedCar,
                        livery = livery,
                        locked = !progress.unlocked,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val topSpeed = inspectedCar.effectiveTopSpeedKmh(progress.engineLevel)
                        val accelFrac = (inspectedCar.effectiveAcceleration(progress.accelLevel) / 1.15f).coerceIn(0f, 1f)
                        val gripFrac = (inspectedCar.effectiveHandling(progress.tiresLevel) / 1.08f).coerceIn(0f, 1f)
                        val weaponFrac = (progress.weaponLevel / 5f).coerceIn(0f, 1f)
                        StatMeterBar("SPEED ($topSpeed)", (topSpeed / 382f).coerceIn(0f, 1f), RacingCrimson, Modifier.weight(1f))
                        StatMeterBar("ACCEL", accelFrac, ChampionshipGold, Modifier.weight(1f))
                        StatMeterBar("HANDLING", gripFrac, TrackEmerald, Modifier.weight(1f))
                        StatMeterBar("WEAPONS", weaponFrac, NitroCyan, Modifier.weight(1f))
                    }

                    if (!progress.unlocked) {
                        val canAfford = uiState.profile.credits >= inspectedCar.unlockCost
                        Button(
                            onClick = { onUnlockCar(inspectedCar.id) },
                            enabled = canAfford,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ChampionshipGold,
                                contentColor = Color.Black
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("unlock_car_button")
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (canAfford) {
                                    "UNLOCK FOR ${inspectedCar.unlockCost} CR"
                                } else {
                                    "NEED ${inspectedCar.unlockCost} CR"
                                },
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    } else {
                        Button(
                            onClick = { onSelectCar(inspectedCar.id) },
                            enabled = !isEquipped,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isEquipped) TrackEmerald else RacingCrimson,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("equip_car_button")
                        ) {
                            Text(
                                text = if (isEquipped) "EQUIPPED FOR RACE" else "EQUIP THIS CAR",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                }
            }
        }

        // Livery Paint, Weapon Loadout & Performance Upgrades
        if (progress.unlocked) {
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
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "LIVERY PAINT  •  ${livery.name.uppercase()}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            RacingCatalog.liveries.forEach { swatch ->
                                val active = swatch.id == progress.liveryId
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(swatch.bodyColor)
                                        .border(
                                            width = if (active) 3.dp else 1.dp,
                                            color = if (active) Color.White else MaterialTheme.colorScheme.outline,
                                            shape = CircleShape
                                        )
                                        .clickable { onSetLivery(inspectedCar.id, swatch.id) }
                                        .testTag("livery_swatch_${swatch.id}")
                                ) {
                                    if (active) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = "Selected ${swatch.name}",
                                            tint = if (swatch.id == "pearl") Color.Black else Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Mounted Weapon Specs Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.55f)),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Surface(
                            color = WarningAmber.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, WarningAmber)
                        ) {
                            Icon(
                                imageVector = Icons.Default.GpsFixed,
                                contentDescription = null,
                                tint = WarningAmber,
                                modifier = Modifier
                                    .padding(12.dp)
                                    .size(26.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "ARMED: ${weaponSpec.name.uppercase()}",
                                style = MaterialTheme.typography.titleMedium,
                                color = WarningAmber
                            )
                            Text(
                                text = weaponSpec.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${weaponSpec.projectilesPerShot}x BOLT  •  ${weaponSpec.damage * weaponSpec.projectilesPerShot} DMG/SHOT  •  ${weaponSpec.maxAmmo} AMMO",
                                style = MaterialTheme.typography.labelSmall,
                                color = NitroCyan
                            )
                        }
                    }
                }
            }

            // Performance & Weapon Upgrades Card (5 levels each)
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
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "PERFORMANCE & WEAPON UPGRADES",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        UpgradePart.entries.forEach { part ->
                            val currentLevel = when (part) {
                                UpgradePart.TOP_SPEED -> progress.engineLevel
                                UpgradePart.ACCELERATION -> progress.accelLevel
                                UpgradePart.HANDLING -> progress.tiresLevel
                                UpgradePart.WEAPON -> progress.weaponLevel
                            }
                            val maxed = currentLevel >= part.maxLevel
                            val cost = part.upgradeCost(currentLevel)
                            val canAfford = uiState.profile.credits >= cost
                            val accent = if (part == UpgradePart.WEAPON) WarningAmber else NitroCyan

                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = MaterialTheme.shapes.medium,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Text(
                                            text = part.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = "${part.statLabel} LV.$currentLevel/${part.maxLevel}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = accent
                                            )
                                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                                for (lvl in 1..part.maxLevel) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(width = 12.dp, height = 5.dp)
                                                            .clip(CircleShape)
                                                            .background(
                                                                if (lvl <= currentLevel) TrackEmerald
                                                                else MaterialTheme.colorScheme.outline
                                                            )
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Spacer(Modifier.width(8.dp))

                                    Button(
                                        onClick = { onUpgradePart(inspectedCar.id, part) },
                                        enabled = !maxed && canAfford,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (maxed) TrackEmerald else accent,
                                            contentColor = Color.Black
                                        ),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("upgrade_${part.name.lowercase()}")
                                    ) {
                                        if (!maxed) {
                                            Icon(
                                                imageVector = Icons.Default.Upgrade,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                        }
                                        Text(
                                            text = if (maxed) "MAXED" else "$cost CR",
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
