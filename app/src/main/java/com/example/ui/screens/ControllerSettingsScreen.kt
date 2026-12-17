package com.example.ui.screens

import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.BluetoothSearching
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.Slider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.engine.BluetoothControllerDevice
import com.example.engine.BluetoothControllerHelper
import com.example.engine.ControllerInputManager
import com.example.model.BindingType
import com.example.model.ControlMode
import com.example.model.ControllerBinding
import com.example.model.ControllerMappingConfig
import com.example.model.GameControlAction
import com.example.model.SteeringAxisOption
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.NitroCyan
import com.example.ui.theme.RacingCrimson
import com.example.ui.theme.TrackEmerald
import com.example.ui.theme.WarningAmber

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ControllerSettingsScreen(
    config: ControllerMappingConfig,
    activeControlMode: ControlMode,
    onUpdateConfig: (ControllerMappingConfig) -> Unit,
    onSelectControllerMode: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val connectedGamepads by ControllerInputManager.connectedGamepads.collectAsStateWithLifecycle()
    val liveState by ControllerInputManager.liveState.collectAsStateWithLifecycle()

    var hasBtPerms by remember { mutableStateOf(BluetoothControllerHelper.hasBluetoothPermissions(context)) }
    var pairedDevices by remember { mutableStateOf<List<BluetoothControllerDevice>>(emptyList()) }
    val discoveredDevices = remember { mutableStateListOf<BluetoothControllerDevice>() }
    var isScanning by remember { mutableStateOf(false) }
    var btStatusMsg by remember { mutableStateOf<String?>(null) }

    var remappingAction by remember { mutableStateOf<GameControlAction?>(null) }
    var remapArmedAtMs by remember { mutableStateOf(0L) }

    fun refreshPaired() {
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
            refreshPaired()
            btStatusMsg = "Bluetooth permissions granted."
        } else {
            btStatusMsg = "Bluetooth permission is required to list and scan nearby controllers."
        }
    }

    LaunchedEffect(Unit) {
        ControllerInputManager.refreshConnectedGamepads()
        refreshPaired()
    }

    // Register Bluetooth discovery receiver while screen is active
    DisposableEffect(context, hasBtPerms) {
        val receiver = if (hasBtPerms) {
            BluetoothControllerHelper.registerDiscoveryReceiver(
                context = context,
                onDeviceFound = { dev ->
                    if (discoveredDevices.none { it.address == dev.address }) {
                        discoveredDevices.add(dev)
                    }
                },
                onDiscoveryFinished = {
                    isScanning = false
                }
            )
        } else null

        onDispose {
            ControllerInputManager.isRemappingCaptureActive = false
            if (receiver != null) {
                runCatching { context.unregisterReceiver(receiver) }
            }
            BluetoothControllerHelper.stopDiscovery(context)
        }
    }

    // Listen for live hardware button/trigger press when remapping an action
    LaunchedEffect(remappingAction) {
        ControllerInputManager.isRemappingCaptureActive = remappingAction != null
    }

    LaunchedEffect(liveState.lastCapturedTimestampMs, remappingAction) {
        val target = remappingAction ?: return@LaunchedEffect
        val captured = liveState.lastCapturedBinding ?: return@LaunchedEffect
        if (liveState.lastCapturedTimestampMs > remapArmedAtMs) {
            val updatedBindings = config.bindings.toMutableMap().apply {
                put(target, captured)
            }
            onUpdateConfig(config.copy(bindings = updatedBindings))
            remappingAction = null
        }
    }

    val quickBindChoices = remember {
        listOf(
            ControllerBinding(BindingType.AXIS_POSITIVE, MotionEvent.AXIS_RTRIGGER),
            ControllerBinding(BindingType.AXIS_POSITIVE, MotionEvent.AXIS_LTRIGGER),
            ControllerBinding(BindingType.KEY_CODE, KeyEvent.KEYCODE_BUTTON_A),
            ControllerBinding(BindingType.KEY_CODE, KeyEvent.KEYCODE_BUTTON_B),
            ControllerBinding(BindingType.KEY_CODE, KeyEvent.KEYCODE_BUTTON_X),
            ControllerBinding(BindingType.KEY_CODE, KeyEvent.KEYCODE_BUTTON_Y),
            ControllerBinding(BindingType.KEY_CODE, KeyEvent.KEYCODE_BUTTON_L1),
            ControllerBinding(BindingType.KEY_CODE, KeyEvent.KEYCODE_BUTTON_R1),
            ControllerBinding(BindingType.KEY_CODE, KeyEvent.KEYCODE_DPAD_LEFT),
            ControllerBinding(BindingType.KEY_CODE, KeyEvent.KEYCODE_DPAD_RIGHT),
            ControllerBinding(BindingType.KEY_CODE, KeyEvent.KEYCODE_BUTTON_START)
        )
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
                        modifier = Modifier.testTag("controller_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "BLUETOOTH CONTROLLER",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Connect a gamepad & customize every control function",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 1. Connected Gamepads + Bluetooth Pairing Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        1.dp,
                        if (connectedGamepads.isNotEmpty()) TrackEmerald else MaterialTheme.colorScheme.outline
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
                                    imageVector = if (connectedGamepads.isNotEmpty()) {
                                        Icons.Default.BluetoothConnected
                                    } else {
                                        Icons.Default.Bluetooth
                                    },
                                    contentDescription = null,
                                    tint = if (connectedGamepads.isNotEmpty()) TrackEmerald else NitroCyan
                                )
                                Text(
                                    text = if (connectedGamepads.isNotEmpty()) {
                                        "${connectedGamepads.size} CONTROLLER CONNECTED"
                                    } else {
                                        "NO CONTROLLER CONNECTED"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (connectedGamepads.isNotEmpty()) TrackEmerald else NitroCyan
                                )
                            }

                            if (activeControlMode != ControlMode.GAMEPAD) {
                                TextButton(
                                    onClick = onSelectControllerMode,
                                    modifier = Modifier.testTag("activate_controller_mode_button")
                                ) {
                                    Text("USE CONTROLLER", color = ChampionshipGold)
                                }
                            } else {
                                Surface(
                                    color = TrackEmerald.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "ACTIVE MODE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TrackEmerald,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        connectedGamepads.forEach { pad ->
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
                                        imageVector = Icons.Default.Gamepad,
                                        contentDescription = null,
                                        tint = TrackEmerald
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(pad.name, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            text = "ID ${pad.deviceId}  •  VID:${pad.vendorId} PID:${pad.productId}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = "Connected",
                                        tint = TrackEmerald,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        // Live Input Diagnostic Strip
                        val steerLive = ControllerInputManager.computeSteering(config, liveState)
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "LIVE STEER AXIS: ${"%.2f".format(steerLive)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NitroCyan
                                    )
                                    val pressedLabel = liveState.pressedKeyCodes.firstOrNull()?.let {
                                        ControllerBinding.keyCodeLabel(it)
                                    } ?: "IDLE"
                                    Text(
                                        text = "INPUT: $pressedLabel",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ChampionshipGold
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.background)
                                ) {
                                    val norm = ((steerLive + 1f) * 0.5f).coerceIn(0.04f, 0.96f)
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(norm)
                                            .height(6.dp)
                                            .background(NitroCyan)
                                    )
                                }
                            }
                        }

                        // Bluetooth Scan / Pair Controls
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
                                    .testTag("grant_bluetooth_button")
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
                                        refreshPaired()
                                        if (!BluetoothControllerHelper.isBluetoothAvailable(context)) {
                                            btStatusMsg = "Bluetooth hardware is unavailable on this device."
                                        } else if (!BluetoothControllerHelper.isBluetoothEnabled(context)) {
                                            btStatusMsg = "Turn on Bluetooth in system settings to scan for controllers."
                                        } else {
                                            isScanning = BluetoothControllerHelper.startDiscovery(context)
                                            btStatusMsg = if (isScanning) {
                                                "Scanning for nearby Bluetooth controllers..."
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
                                        .testTag("scan_bluetooth_button")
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
                                        Text("SCAN BT")
                                    }
                                }

                                OutlinedButton(
                                    onClick = { BluetoothControllerHelper.openBluetoothSettings(context) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("open_bt_settings_button")
                                ) {
                                    Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("BT SETTINGS")
                                }
                            }
                        }

                        btStatusMsg?.let { msg ->
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        // Paired & Discovered Bluetooth Devices
                        val combinedBt = (pairedDevices + discoveredDevices)
                            .distinctBy { it.address }
                            .take(6)
                        if (combinedBt.isNotEmpty()) {
                            Text(
                                text = "BLUETOOTH DEVICES",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            combinedBt.forEach { dev ->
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
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(dev.name, style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                text = if (dev.isBonded) {
                                                    if (dev.isLikelyGamepad) "Paired Controller" else "Paired Bluetooth Device"
                                                } else {
                                                    "Available to Pair • ${dev.address}"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (dev.isLikelyGamepad) NitroCyan else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (!dev.isBonded) {
                                            OutlinedButton(
                                                onClick = {
                                                    val ok = BluetoothControllerHelper.requestBond(context, dev.address)
                                                    btStatusMsg = if (ok) {
                                                        "Pairing requested with ${dev.name}..."
                                                    } else {
                                                        "Use BT Settings to complete pairing with ${dev.name}."
                                                    }
                                                },
                                                modifier = Modifier.height(48.dp)
                                            ) {
                                                Text("PAIR")
                                            }
                                        } else {
                                            Text(
                                                text = "PAIRED",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TrackEmerald
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. Presets & Analog Steering Tuning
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
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "LAYOUT PRESETS & STEERING",
                                style = MaterialTheme.typography.labelLarge,
                                color = NitroCyan
                            )
                            TextButton(
                                onClick = { onUpdateConfig(ControllerMappingConfig()) },
                                modifier = Modifier.testTag("reset_controller_defaults")
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("RESET")
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = config.bindings == ControllerMappingConfig.defaultBindings(),
                                onClick = {
                                    onUpdateConfig(config.copy(bindings = ControllerMappingConfig.defaultBindings()))
                                },
                                label = { Text("Trigger Gas (Default)") },
                                modifier = Modifier.height(48.dp)
                            )
                            FilterChip(
                                selected = config.bindings == ControllerMappingConfig.bumperCombatPreset().bindings,
                                onClick = {
                                    onUpdateConfig(config.copy(bindings = ControllerMappingConfig.bumperCombatPreset().bindings))
                                },
                                label = { Text("Bumper Combat") },
                                modifier = Modifier.height(48.dp)
                            )
                            FilterChip(
                                selected = config.bindings == ControllerMappingConfig.arcadeFaceButtonsPreset().bindings,
                                onClick = {
                                    onUpdateConfig(config.copy(bindings = ControllerMappingConfig.arcadeFaceButtonsPreset().bindings))
                                },
                                label = { Text("Arcade Face Buttons") },
                                modifier = Modifier.height(48.dp)
                            )
                        }

                        Text(
                            text = "STEERING STICK / AXIS",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SteeringAxisOption.entries.forEach { option ->
                                val selected = config.steeringAxis == option
                                Surface(
                                    onClick = { onUpdateConfig(config.copy(steeringAxis = option)) },
                                    color = if (selected) NitroCyan.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant,
                                    shape = MaterialTheme.shapes.small,
                                    border = BorderStroke(
                                        if (selected) 1.5.dp else 1.dp,
                                        if (selected) NitroCyan else MaterialTheme.colorScheme.outline
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                                        Text(
                                            text = option.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (selected) NitroCyan else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }

                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Stick Deadzone", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "${(config.deadzone * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = NitroCyan
                                )
                            }
                            Slider(
                                value = config.deadzone,
                                onValueChange = { onUpdateConfig(config.copy(deadzone = it)) },
                                valueRange = 0.05f..0.35f
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Invert Steering Axis", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Flip left/right analog stick steering",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = config.invertSteering,
                                onCheckedChange = { onUpdateConfig(config.copy(invertSteering = it)) }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Auto-Accelerate on Controller", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Hold speed automatically without holding Throttle",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = config.autoThrottleWithController,
                                onCheckedChange = {
                                    onUpdateConfig(config.copy(autoThrottleWithController = it))
                                }
                            )
                        }
                    }
                }
            }

            // 3. Customizable Control Functions Header
            item {
                Row(
                    modifier = Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "CUSTOMIZE CONTROL FUNCTIONS",
                        style = MaterialTheme.typography.labelLarge,
                        color = ChampionshipGold
                    )
                    Text(
                        text = "Tap any row to remap",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 4. Individual Action Binding Rows
            items(GameControlAction.entries, key = { it.name }) { action ->
                val currentBinding = config.bindings[action]
                val isListening = remappingAction == action

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        if (isListening) 1.5.dp else 1.dp,
                        if (isListening) WarningAmber else MaterialTheme.colorScheme.outline
                    ),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxWidth()
                        .clickable {
                            remapArmedAtMs = System.currentTimeMillis()
                            remappingAction = action
                        }
                        .testTag("remap_action_${action.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = action.label,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = action.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(Modifier.width(12.dp))

                        Surface(
                            color = if (isListening) WarningAmber else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                1.dp,
                                if (isListening) WarningAmber else NitroCyan.copy(alpha = 0.6f)
                            )
                        ) {
                            Text(
                                text = if (isListening) "LISTENING..." else (currentBinding?.displayLabel() ?: "UNBOUND"),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isListening) Color.Black else NitroCyan,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        }

        // Interactive Remap Dialog (Captures real controller input OR allows quick button selection)
        val targetAction = remappingAction
        if (targetAction != null) {
            AlertDialog(
                onDismissRequest = { remappingAction = null },
                title = {
                    Text(
                        text = "Remap: ${targetAction.label}",
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Surface(
                            color = WarningAmber.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, WarningAmber)
                        ) {
                            Text(
                                text = "Press any button or pull any trigger on your Bluetooth controller now — or choose a standard input below:",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(12.dp)
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            quickBindChoices.forEach { choice ->
                                FilterChip(
                                    selected = config.bindings[targetAction] == choice,
                                    onClick = {
                                        val updated = config.bindings.toMutableMap().apply {
                                            put(targetAction, choice)
                                        }
                                        onUpdateConfig(config.copy(bindings = updated))
                                        remappingAction = null
                                    },
                                    label = { Text(choice.displayLabel()) },
                                    modifier = Modifier.height(48.dp)
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { remappingAction = null }) {
                        Text("CANCEL")
                    }
                }
            )
        }
    }
}
