package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.BluetoothSearching
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.CastConnected
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speaker
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.engine.BluetoothControllerDevice
import com.example.engine.BluetoothControllerHelper
import com.example.engine.BluetoothDeviceRole
import com.example.engine.ControllerInputManager
import com.example.engine.TvMirrorManager
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.NitroCyan
import com.example.ui.theme.RacingCrimson
import com.example.ui.theme.TrackEmerald

private enum class BtFilterTab(val label: String) {
    ALL("All Devices"),
    TV_AUDIO("TV & Audio"),
    CONTROLLERS("Controllers")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TvMirrorScreen(
    tvMirrorCleanHud: Boolean,
    tvPresentationEnabled: Boolean,
    onUpdateTvMirrorSettings: (cleanHud: Boolean, presentationEnabled: Boolean) -> Unit,
    onOpenControllerSettings: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val displayStatus by TvMirrorManager.displayStatus.collectAsStateWithLifecycle()
    val dualBt by BluetoothControllerHelper.dualStatus.collectAsStateWithLifecycle()

    var hasBtPerms by remember { mutableStateOf(BluetoothControllerHelper.hasBluetoothPermissions(context)) }
    var pairedDevices by remember { mutableStateOf<List<BluetoothControllerDevice>>(emptyList()) }
    val discoveredDevices = remember { mutableStateListOf<BluetoothControllerDevice>() }
    var isScanning by remember { mutableStateOf(false) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var activeFilter by remember { mutableStateOf(BtFilterTab.ALL) }

    fun refreshAll() {
        TvMirrorManager.refreshDisplays()
        ControllerInputManager.refreshConnectedGamepads()
        BluetoothControllerHelper.initializeProfileMonitors(context)
        hasBtPerms = BluetoothControllerHelper.hasBluetoothPermissions(context)
        if (hasBtPerms) {
            pairedDevices = BluetoothControllerHelper.getPairedDevices(context)
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasBtPerms = results.values.all { it } || BluetoothControllerHelper.hasBluetoothPermissions(context)
        if (hasBtPerms) {
            refreshAll()
            statusBanner = "Bluetooth access granted — ready to connect TV & Controller."
        } else {
            statusBanner = "Bluetooth permission is required to scan and pair TV & controller devices."
        }
    }

    LaunchedEffect(Unit) {
        refreshAll()
    }

    DisposableEffect(context, hasBtPerms) {
        val receiver = if (hasBtPerms) {
            BluetoothControllerHelper.registerDiscoveryReceiver(
                context = context,
                onDeviceFound = { dev ->
                    if (discoveredDevices.none { it.address == dev.address }) {
                        discoveredDevices.add(dev)
                    }
                },
                onDiscoveryFinished = { isScanning = false },
                onConnectionChanged = { refreshAll() }
            )
        } else null

        onDispose {
            if (receiver != null) {
                runCatching { context.unregisterReceiver(receiver) }
            }
            BluetoothControllerHelper.stopDiscovery(context)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Header
            item {
                Row(
                    modifier = Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("tv_mirror_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "TV MIRROR & DUAL BT",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Cast phone screen to TV & pair 2 Bluetooth devices",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = { refreshAll() },
                        modifier = Modifier.testTag("tv_refresh_status_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh TV and Bluetooth status",
                            tint = NitroCyan
                        )
                    }
                }
            }

            // 1. Screen Mirror to TV Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        1.dp,
                        if (displayStatus.isTvConnected) TrackEmerald else MaterialTheme.colorScheme.outline
                    ),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (displayStatus.isTvConnected) {
                                        Icons.Default.CastConnected
                                    } else {
                                        Icons.Default.Cast
                                    },
                                    contentDescription = null,
                                    tint = if (displayStatus.isTvConnected) TrackEmerald else NitroCyan
                                )
                                Text(
                                    text = if (displayStatus.isTvConnected) {
                                        "TV DISPLAY CONNECTED"
                                    } else {
                                        "MIRROR PHONE TO TV"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (displayStatus.isTvConnected) TrackEmerald else NitroCyan
                                )
                            }

                            Surface(
                                color = (if (displayStatus.isTvConnected) TrackEmerald else NitroCyan).copy(alpha = 0.16f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = if (displayStatus.isTvConnected) "MIRRORING" else "CAST READY",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (displayStatus.isTvConnected) TrackEmerald else NitroCyan,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        if (displayStatus.externalDisplays.isNotEmpty()) {
                            displayStatus.externalDisplays.forEach { disp ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = MaterialTheme.shapes.medium,
                                    border = BorderStroke(1.dp, TrackEmerald.copy(alpha = 0.6f))
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Tv,
                                            contentDescription = null,
                                            tint = TrackEmerald
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(disp.name, style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                text = disp.resolutionLabel + if (disp.isPresentationCapable) " • Presentation Mode" else "",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = "Connected TV display",
                                            tint = TrackEmerald,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        } else if (displayStatus.activeMediaRouteName != null) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = MaterialTheme.shapes.medium,
                                border = BorderStroke(1.dp, TrackEmerald.copy(alpha = 0.6f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Default.CastConnected, contentDescription = null, tint = TrackEmerald)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = displayStatus.activeMediaRouteName ?: "Wireless TV",
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            text = "Active Wireless Display / Cast Route",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TrackEmerald
                                        )
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = {
                                val launched = TvMirrorManager.openCastScreenMirroring(context)
                                statusBanner = if (launched) {
                                    "Select your Smart TV in Cast / Wireless Display to mirror."
                                } else {
                                    "Open Android Quick Settings > Cast or Smart View to pick your TV."
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = RacingCrimson,
                                contentColor = Color.White
                            ),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("cast_to_tv_button")
                        ) {
                            Icon(Icons.Default.Cast, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("MIRROR PHONE TO TV (CAST)", style = MaterialTheme.typography.titleMedium)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Dual-Screen TV Presentation", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Broadcast full-screen race feed to extended TV displays",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = tvPresentationEnabled,
                                onCheckedChange = { enabled ->
                                    onUpdateTvMirrorSettings(tvMirrorCleanHud, enabled)
                                }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Clean TV Mirror HUD", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Hide touch pads during races when controller is active",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = tvMirrorCleanHud,
                                onCheckedChange = { cleanHud ->
                                    onUpdateTvMirrorSettings(cleanHud, tvPresentationEnabled)
                                }
                            )
                        }
                    }
                }
            }

            // 2. Dual Bluetooth Status Card (2 Simultaneous Connections)
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        1.dp,
                        if (dualBt.isDualBluetoothActive) TrackEmerald else MaterialTheme.colorScheme.outline
                    ),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "2× BLUETOOTH CONNECTIONS",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (dualBt.isDualBluetoothActive) TrackEmerald else ChampionshipGold
                            )
                            Surface(
                                color = (if (dualBt.isDualBluetoothActive) TrackEmerald else ChampionshipGold).copy(alpha = 0.16f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "${dualBt.activeSimultaneousCount}/2 ACTIVE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (dualBt.isDualBluetoothActive) TrackEmerald else ChampionshipGold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        // Slot 1: Game Controller (HID)
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(
                                1.dp,
                                if (dualBt.hasControllerConnected) TrackEmerald.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outline
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Gamepad,
                                    contentDescription = null,
                                    tint = if (dualBt.hasControllerConnected) TrackEmerald else ChampionshipGold
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("BT SLOT 1 • GAME CONTROLLER", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        text = dualBt.connectedControllerNames.firstOrNull() ?: "Not Connected",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (dualBt.hasControllerConnected) TrackEmerald else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                TextButton(
                                    onClick = onOpenControllerSettings,
                                    modifier = Modifier.testTag("tv_hub_open_controller_mapping")
                                ) {
                                    Text("MAP", color = NitroCyan)
                                }
                            }
                        }

                        // Slot 2: TV / Soundbar Bluetooth (A2DP / LE Audio)
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(
                                1.dp,
                                if (dualBt.hasTvOrAudioBtConnected) TrackEmerald.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outline
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Speaker,
                                    contentDescription = null,
                                    tint = if (dualBt.hasTvOrAudioBtConnected) TrackEmerald else NitroCyan
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("BT SLOT 2 • TV / AUDIO LINK", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    val tvBt = dualBt.connectedTvAudioDevices.firstOrNull()
                                    Text(
                                        text = tvBt?.name ?: "Not Connected",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (tvBt != null) TrackEmerald else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Active Audio Route: ${dualBt.audioOutputRouteLabel}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (dualBt.isHdmiOrTvAudioActive) NitroCyan else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Surface(
                            color = NitroCyan.copy(alpha = 0.10f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, NitroCyan.copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = "Android supports 2 simultaneous Bluetooth connections (Game Controller via HID + TV/Soundbar Audio via A2DP), while live TV screen video mirrors over Wi-Fi Cast / Wireless Display or HDMI.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            }

            // 3. Pair & Manage Both Bluetooth Devices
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (dualBt.isDualBluetoothActive) {
                                    Icons.Default.BluetoothConnected
                                } else {
                                    Icons.Default.Bluetooth
                                },
                                contentDescription = null,
                                tint = NitroCyan
                            )
                            Text(
                                text = "PAIR TV & CONTROLLER DEVICES",
                                style = MaterialTheme.typography.labelLarge,
                                color = NitroCyan
                            )
                        }

                        if (!hasBtPerms) {
                            Button(
                                onClick = {
                                    permLauncher.launch(BluetoothControllerHelper.requiredPermissions())
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = NitroCyan,
                                    contentColor = Color.Black
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("tv_grant_bluetooth_button")
                            ) {
                                Icon(Icons.Default.Bluetooth, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("ENABLE BLUETOOTH ACCESS")
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = {
                                        discoveredDevices.clear()
                                        refreshAll()
                                        if (!BluetoothControllerHelper.isBluetoothAvailable(context)) {
                                            statusBanner = "Bluetooth hardware is unavailable on this device."
                                        } else if (!BluetoothControllerHelper.isBluetoothEnabled(context)) {
                                            statusBanner = "Turn on Bluetooth in settings to discover devices."
                                        } else {
                                            isScanning = BluetoothControllerHelper.startDiscovery(context)
                                            statusBanner = if (isScanning) {
                                                "Scanning for nearby Smart TVs and game controllers..."
                                            } else {
                                                "Could not start Bluetooth discovery."
                                            }
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = RacingCrimson,
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("tv_scan_bluetooth_button")
                                ) {
                                    if (isScanning) {
                                        CircularProgressIndicator(
                                            color = Color.White,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("SCANNING")
                                    } else {
                                        Icon(Icons.Default.BluetoothSearching, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("SCAN BOTH")
                                    }
                                }

                                OutlinedButton(
                                    onClick = { BluetoothControllerHelper.openBluetoothSettings(context) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("tv_open_bt_settings_button")
                                ) {
                                    Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("BT SETTINGS")
                                }
                            }
                        }

                        statusBanner?.let { msg ->
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BtFilterTab.entries.forEach { tab ->
                                FilterChip(
                                    selected = activeFilter == tab,
                                    onClick = { activeFilter = tab },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.height(48.dp)
                                )
                            }
                        }

                        val allDevices = (pairedDevices + discoveredDevices)
                            .distinctBy { it.address }
                            .filter { dev ->
                                when (activeFilter) {
                                    BtFilterTab.ALL -> true
                                    BtFilterTab.TV_AUDIO -> dev.role == BluetoothDeviceRole.TV_OR_AUDIO
                                    BtFilterTab.CONTROLLERS -> dev.role == BluetoothDeviceRole.GAME_CONTROLLER
                                }
                            }
                            .take(10)

                        if (allDevices.isEmpty()) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = MaterialTheme.shapes.small,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Text(
                                    text = if (hasBtPerms) {
                                        "No matching devices yet. Put your TV/Soundbar and Game Controller into pairing mode and tap SCAN BOTH."
                                    } else {
                                        "Enable Bluetooth access above to list paired TVs and game controllers."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp)
                                )
                            }
                        } else {
                            allDevices.forEach { dev ->
                                val roleColor = when (dev.role) {
                                    BluetoothDeviceRole.GAME_CONTROLLER -> ChampionshipGold
                                    BluetoothDeviceRole.TV_OR_AUDIO -> NitroCyan
                                    BluetoothDeviceRole.OTHER -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = MaterialTheme.shapes.small,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(dev.name, style = MaterialTheme.typography.titleMedium)
                                            }
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Surface(
                                                    color = roleColor.copy(alpha = 0.16f),
                                                    shape = RoundedCornerShape(6.dp)
                                                ) {
                                                    Text(
                                                        text = dev.role.badgeLabel,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = roleColor,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                                Text(
                                                    text = if (dev.isBonded) "Paired" else dev.address,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        if (!dev.isBonded) {
                                            OutlinedButton(
                                                onClick = {
                                                    val ok = BluetoothControllerHelper.requestBond(context, dev.address)
                                                    statusBanner = if (ok) {
                                                        "Pairing requested with ${dev.name}..."
                                                    } else {
                                                        "Open BT Settings to complete pairing with ${dev.name}."
                                                    }
                                                },
                                                modifier = Modifier.height(48.dp)
                                            ) {
                                                Text("PAIR")
                                            }
                                        } else {
                                            OutlinedButton(
                                                onClick = { BluetoothControllerHelper.openBluetoothSettings(context) },
                                                modifier = Modifier.height(48.dp)
                                            ) {
                                                Text("CONNECT", color = TrackEmerald)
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
    }
}
