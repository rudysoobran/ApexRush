package com.example.ui.race

import android.app.Presentation
import android.content.Context
import android.os.Bundle
import android.view.Display
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.engine.BluetoothControllerHelper
import com.example.engine.RacePhase
import com.example.engine.RaceState
import com.example.engine.TvMirrorManager
import com.example.engine.TvMirrorSnapshot
import com.example.engine.formatRaceTime
import com.example.ui.components.CarVectorPreview
import com.example.ui.components.CircuitMiniMap
import com.example.ui.theme.ApexRushTheme
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.NitroCyan
import com.example.ui.theme.RacingCrimson
import com.example.ui.theme.TrackEmerald

class TvMirrorPresentation(
    outerContext: Context,
    display: Display,
    private val lifecycleOwner: LifecycleOwner,
    private val viewModelStoreOwner: ViewModelStoreOwner,
    private val savedStateRegistryOwner: SavedStateRegistryOwner
) : Presentation(outerContext, display) {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val composeView = ComposeView(context).apply {
            setContent {
                ApexRushTheme {
                    val snapshot by TvMirrorManager.mirrorSnapshot.collectAsStateWithLifecycle()
                    TvMirrorPresentationContent(snapshot = snapshot)
                }
            }
        }

        window?.decorView?.let { decor ->
            decor.setViewTreeLifecycleOwner(lifecycleOwner)
            decor.setViewTreeViewModelStoreOwner(viewModelStoreOwner)
            decor.setViewTreeSavedStateRegistryOwner(savedStateRegistryOwner)
        }

        setContentView(composeView)
    }
}

@Composable
private fun TvMirrorPresentationContent(snapshot: TvMirrorSnapshot) {
    val activeRace = snapshot.raceState
    if (snapshot.isRaceActive && activeRace != null) {
        TvBroadcastRaceView(snapshot = snapshot, state = activeRace)
    } else {
        TvStandbyShowcaseView(snapshot = snapshot)
    }
}

@Composable
private fun TvBroadcastRaceView(
    snapshot: TvMirrorSnapshot,
    state: RaceState
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        RaceCanvas(
            state = state,
            track = snapshot.track,
            playerLivery = snapshot.livery,
            modifier = Modifier.fillMaxSize()
        )

        // Clean Big-Screen Broadcast Top Strip (no touch controls)
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "P${state.position}/6",
                        style = MaterialTheme.typography.headlineMedium,
                        color = if (state.position == 1) ChampionshipGold else NitroCyan
                    )
                    Text(
                        text = "LAP ${state.currentLap}/${state.totalLaps}",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "KO ${state.takedowns}",
                        style = MaterialTheme.typography.titleLarge,
                        color = RacingCrimson
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${state.playerSpeedKmh.toInt()} KM/H",
                        style = MaterialTheme.typography.headlineMedium,
                        color = if (state.isNitroActive) NitroCyan else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = formatRaceTime(state.currentLapTimeMs),
                        style = MaterialTheme.typography.titleLarge,
                        color = TrackEmerald
                    )
                }
            }
        }

        if (state.phase == RacePhase.COUNTDOWN) {
            val number = when {
                state.countdownTimerSec > 2.1f -> "3"
                state.countdownTimerSec > 1.1f -> "2"
                else -> "1"
            }
            Text(
                text = number,
                style = MaterialTheme.typography.displayLarge.copy(fontSize = 96.sp),
                color = if (number == "1") TrackEmerald else ChampionshipGold,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        state.lapBannerText?.let { banner ->
            Surface(
                color = if (banner.startsWith("TAKEDOWN")) ChampionshipGold else RacingCrimson,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(bottom = 110.dp)
            ) {
                Text(
                    text = banner,
                    style = MaterialTheme.typography.headlineMedium,
                    color = if (banner.startsWith("TAKEDOWN")) Color.Black else Color.White,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 10.dp)
                )
            }
        }
    }
}

@Composable
private fun TvStandbyShowcaseView(snapshot: TvMirrorSnapshot) {
    val dualBt by BluetoothControllerHelper.dualStatus.collectAsStateWithLifecycle()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.5.dp, NitroCyan.copy(alpha = 0.7f)),
            modifier = Modifier.fillMaxWidth(0.82f)
        ) {
            Column(
                modifier = Modifier.padding(28.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Tv,
                        contentDescription = null,
                        tint = NitroCyan,
                        modifier = Modifier.size(30.dp)
                    )
                    Text(
                        text = "APEX RUSH • TV BIG-SCREEN MODE",
                        style = MaterialTheme.typography.headlineMedium,
                        color = NitroCyan
                    )
                }

                CarVectorPreview(
                    car = snapshot.car,
                    livery = snapshot.livery,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = snapshot.car.name,
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "NEXT CIRCUIT: ${snapshot.track.name}",
                            style = MaterialTheme.typography.titleMedium,
                            color = ChampionshipGold
                        )
                    }
                    CircuitMiniMap(
                        track = snapshot.track,
                        accentColor = NitroCyan,
                        modifier = Modifier.size(56.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.BluetoothConnected,
                                contentDescription = null,
                                tint = if (dualBt.hasControllerConnected) TrackEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = dualBt.connectedControllerNames.firstOrNull() ?: "No Controller Connected",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (dualBt.hasControllerConnected) TrackEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tv,
                                contentDescription = null,
                                tint = if (dualBt.hasTvOrAudioBtConnected) TrackEmerald else NitroCyan
                            )
                            Text(
                                text = "AUDIO: ${dualBt.audioOutputRouteLabel}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (dualBt.hasTvOrAudioBtConnected) TrackEmerald else NitroCyan
                            )
                        }
                    }
                }
            }
        }
    }
}
