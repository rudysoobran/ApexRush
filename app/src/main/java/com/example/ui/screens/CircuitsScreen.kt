package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.engine.formatRaceTime
import com.example.model.RacingCatalog
import com.example.ui.components.CircuitMiniMap
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.NitroCyan
import com.example.ui.theme.RacingCrimson
import com.example.ui.theme.TrackEmerald
import com.example.ui.viewmodel.ApexUiState

@Composable
fun CircuitsScreen(
    uiState: ApexUiState,
    onSelectTrack: (String) -> Unit,
    onRaceTrack: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val selectedTrackId = uiState.profile.selectedTrackId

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
                        text = "WORLD CIRCUITS",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Select a track and beat the lap benchmark",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                CreditsBadge(credits = uiState.profile.credits)
            }
        }

        items(RacingCatalog.tracks, key = { it.id }) { track ->
            val isSelected = track.id == selectedTrackId
            val trackRecords = uiState.records.filter { it.trackId == track.id }
            val bestLap = trackRecords.filter { it.bestLapMs > 0L }.minOfOrNull { it.bestLapMs } ?: 0L
            val bestPosition = trackRecords.minOfOrNull { it.position }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(
                    width = if (isSelected) 1.5.dp else 1.dp,
                    color = if (isSelected) NitroCyan else MaterialTheme.colorScheme.outline
                ),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .testTag("circuit_card_${track.id}")
            ) {
                Column {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                    ) {
                        Image(
                            painter = painterResource(id = track.imageRes),
                            contentDescription = "${track.name} ${stringResource(R.string.cd_track_preview)}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Black.copy(alpha = 0.15f),
                                            MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
                                        )
                                    )
                                )
                        )

                        // Circuit Silhouette Mini-map
                        Surface(
                            color = MaterialTheme.colorScheme.background.copy(alpha = 0.78f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(12.dp)
                        ) {
                            CircuitMiniMap(
                                track = track,
                                accentColor = if (isSelected) NitroCyan else RacingCrimson,
                                modifier = Modifier
                                    .size(64.dp)
                                    .padding(6.dp)
                            )
                        }

                        if (isSelected) {
                            Surface(
                                color = NitroCyan,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = Color.Black,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "ACTIVE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.Black
                                    )
                                }
                            }
                        }

                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(14.dp)
                        ) {
                            Text(
                                text = "${track.location}  •  ${track.difficultyLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = NitroCyan
                            )
                            Text(
                                text = track.name,
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            CircuitStatPill("LENGTH", "%.2f KM".format(track.lengthKm))
                            CircuitStatPill("LAPS", "${track.laps}")
                            CircuitStatPill(
                                label = "BEST LAP",
                                value = formatRaceTime(bestLap),
                                color = TrackEmerald
                            )
                            CircuitStatPill(
                                label = "REWARD",
                                value = "${track.baseRewardCredits} CR",
                                color = ChampionshipGold
                            )
                        }

                        if (bestPosition != null) {
                            Text(
                                text = "Best Finish: P$bestPosition  •  Races Logged: ${trackRecords.size}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onSelectTrack(track.id) },
                                enabled = !isSelected,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("select_circuit_${track.id}")
                            ) {
                                Text(if (isSelected) "SELECTED" else "SELECT")
                            }
                            Button(
                                onClick = { onRaceTrack(track.id) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = RacingCrimson,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("race_circuit_${track.id}")
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("RACE")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CircuitStatPill(
    label: String,
    value: String,
    color: Color = MaterialTheme.colorScheme.onSurface
) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = color
        )
    }
}
