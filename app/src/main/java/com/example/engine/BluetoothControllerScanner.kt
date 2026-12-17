package com.example.engine

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class BluetoothDeviceRole(val badgeLabel: String) {
    GAME_CONTROLLER("CONTROLLER"),
    TV_OR_AUDIO("TV / AUDIO"),
    OTHER("BLUETOOTH")
}

data class BluetoothControllerDevice(
    val address: String,
    val name: String,
    val isBonded: Boolean,
    val isLikelyGamepad: Boolean,
    val role: BluetoothDeviceRole = if (isLikelyGamepad) {
        BluetoothDeviceRole.GAME_CONTROLLER
    } else {
        BluetoothDeviceRole.OTHER
    }
)

data class ConnectedBluetoothEndpoint(
    val name: String,
    val address: String,
    val profileLabel: String,
    val role: BluetoothDeviceRole
)

data class DualBluetoothStatus(
    val connectedControllerNames: List<String> = emptyList(),
    val connectedTvAudioDevices: List<ConnectedBluetoothEndpoint> = emptyList(),
    val audioOutputRouteLabel: String = "Phone Speaker",
    val isHdmiOrTvAudioActive: Boolean = false
) {
    val hasControllerConnected: Boolean get() = connectedControllerNames.isNotEmpty()
    val hasTvOrAudioBtConnected: Boolean get() = connectedTvAudioDevices.isNotEmpty()
    val activeSimultaneousCount: Int
        get() = (if (hasControllerConnected) 1 else 0) +
            connectedTvAudioDevices.distinctBy { it.address.ifBlank { it.name } }.size
    val isDualBluetoothActive: Boolean
        get() = hasControllerConnected && hasTvOrAudioBtConnected
}

object BluetoothControllerHelper {

    private val _dualStatus = MutableStateFlow(DualBluetoothStatus())
    val dualStatus: StateFlow<DualBluetoothStatus> = _dualStatus.asStateFlow()

    private var a2dpProxy: BluetoothProfile? = null
    private var headsetProxy: BluetoothProfile? = null
    private var appContext: Context? = null
    private var proxyInitialized = false

    private val profileListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile?) {
            when (profile) {
                BluetoothProfile.A2DP -> a2dpProxy = proxy
                BluetoothProfile.HEADSET -> headsetProxy = proxy
            }
            appContext?.let { refreshDualBluetoothStatus(it) }
        }

        override fun onServiceDisconnected(profile: Int) {
            when (profile) {
                BluetoothProfile.A2DP -> a2dpProxy = null
                BluetoothProfile.HEADSET -> headsetProxy = null
            }
            appContext?.let { refreshDualBluetoothStatus(it) }
        }
    }

    fun initializeProfileMonitors(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        if (!proxyInitialized) {
            val manager = ctx.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            val adapter = manager?.adapter
            if (adapter != null) {
                runCatching { adapter.getProfileProxy(ctx, profileListener, BluetoothProfile.A2DP) }
                runCatching { adapter.getProfileProxy(ctx, profileListener, BluetoothProfile.HEADSET) }
                proxyInitialized = true
            }
        }
        refreshDualBluetoothStatus(ctx)
    }

    @SuppressLint("MissingPermission")
    fun refreshDualBluetoothStatus(context: Context) {
        val ctx = context.applicationContext
        val controllerNames = ControllerInputManager.connectedGamepads.value.map { it.name }
        val btAudioEndpoints = mutableListOf<ConnectedBluetoothEndpoint>()

        if (hasBluetoothPermissions(ctx)) {
            runCatching {
                a2dpProxy?.connectedDevices.orEmpty().forEach { dev ->
                    val name = dev.name.orEmpty().ifBlank { "TV / Bluetooth Audio (${dev.address})" }
                    btAudioEndpoints += ConnectedBluetoothEndpoint(
                        name = name,
                        address = dev.address,
                        profileLabel = "A2DP Audio",
                        role = BluetoothDeviceRole.TV_OR_AUDIO
                    )
                }
            }
            runCatching {
                headsetProxy?.connectedDevices.orEmpty().forEach { dev ->
                    val name = dev.name.orEmpty().ifBlank { "Bluetooth Hands-Free (${dev.address})" }
                    if (btAudioEndpoints.none { it.address == dev.address }) {
                        btAudioEndpoints += ConnectedBluetoothEndpoint(
                            name = name,
                            address = dev.address,
                            profileLabel = "HFP Audio",
                            role = BluetoothDeviceRole.TV_OR_AUDIO
                        )
                    }
                }
            }
        }

        val audioManager = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val outputs = runCatching {
            audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS).orEmpty().toList()
        }.getOrDefault(emptyList())

        var routeLabel = "Phone Speaker"
        var tvOrHdmiAudio = false

        for (out in outputs) {
            val isBleAudio = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                (out.type == AudioDeviceInfo.TYPE_BLE_HEADSET || out.type == AudioDeviceInfo.TYPE_BLE_SPEAKER)

            when {
                out.type == AudioDeviceInfo.TYPE_HDMI || out.type == AudioDeviceInfo.TYPE_HDMI_ARC -> {
                    routeLabel = "TV / HDMI Audio"
                    tvOrHdmiAudio = true
                }
                out.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || isBleAudio -> {
                    val productName = out.productName?.toString()?.trim().orEmpty()
                        .ifBlank { "Bluetooth TV / Audio" }
                    routeLabel = productName
                    tvOrHdmiAudio = true
                    if (btAudioEndpoints.none { it.name == productName }) {
                        btAudioEndpoints += ConnectedBluetoothEndpoint(
                            name = productName,
                            address = "",
                            profileLabel = if (isBleAudio) "LE Audio" else "Bluetooth A2DP",
                            role = BluetoothDeviceRole.TV_OR_AUDIO
                        )
                    }
                }
            }
        }

        _dualStatus.update {
            DualBluetoothStatus(
                connectedControllerNames = controllerNames,
                connectedTvAudioDevices = btAudioEndpoints.distinctBy { it.address.ifBlank { it.name } },
                audioOutputRouteLabel = routeLabel,
                isHdmiOrTvAudioActive = tvOrHdmiAudio
            )
        }
    }

    fun requiredPermissions(): Array<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN
            )
        } else {
            arrayOf(
                Manifest.permission.BLUETOOTH,
                Manifest.permission.BLUETOOTH_ADMIN
            )
        }
    }

    fun hasBluetoothPermissions(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun isBluetoothAvailable(context: Context): Boolean {
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        return manager?.adapter != null
    }

    fun isBluetoothEnabled(context: Context): Boolean {
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        return manager?.adapter?.isEnabled == true
    }

    @SuppressLint("MissingPermission")
    fun getPairedDevices(context: Context): List<BluetoothControllerDevice> {
        if (!hasBluetoothPermissions(context)) return emptyList()
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter: BluetoothAdapter = manager?.adapter ?: return emptyList()
        return runCatching {
            adapter.bondedDevices.orEmpty().map { device ->
                device.toControllerDevice(isBonded = true)
            }.sortedBy { it.role.ordinal }
        }.getOrDefault(emptyList())
    }

    @SuppressLint("MissingPermission")
    fun startDiscovery(context: Context): Boolean {
        if (!hasBluetoothPermissions(context)) return false
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter = manager?.adapter ?: return false
        if (!adapter.isEnabled) return false
        return runCatching {
            if (adapter.isDiscovering) adapter.cancelDiscovery()
            adapter.startDiscovery()
        }.getOrDefault(false)
    }

    @SuppressLint("MissingPermission")
    fun stopDiscovery(context: Context) {
        if (!hasBluetoothPermissions(context)) return
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        runCatching { manager?.adapter?.cancelDiscovery() }
    }

    @SuppressLint("MissingPermission")
    fun requestBond(context: Context, address: String): Boolean {
        if (!hasBluetoothPermissions(context)) return false
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter = manager?.adapter ?: return false
        return runCatching {
            adapter.cancelDiscovery()
            val device = adapter.getRemoteDevice(address)
            device.createBond()
        }.getOrDefault(false)
    }

    fun openBluetoothSettings(context: Context) {
        val intent = Intent(Settings.ACTION_BLUETOOTH_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun registerDiscoveryReceiver(
        context: Context,
        onDeviceFound: (BluetoothControllerDevice) -> Unit,
        onDiscoveryFinished: () -> Unit,
        onConnectionChanged: () -> Unit = {}
    ): BroadcastReceiver {
        val receiver = object : BroadcastReceiver() {
            @SuppressLint("MissingPermission")
            override fun onReceive(ctx: Context?, intent: Intent?) {
                when (intent?.action) {
                    BluetoothDevice.ACTION_FOUND -> {
                        val device = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                        } else {
                            @Suppress("DEPRECATION")
                            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                        }
                        if (device != null && hasBluetoothPermissions(context)) {
                            onDeviceFound(device.toControllerDevice(isBonded = device.bondState == BluetoothDevice.BOND_BONDED))
                        }
                    }
                    BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                        onDiscoveryFinished()
                    }
                    BluetoothDevice.ACTION_ACL_CONNECTED,
                    BluetoothDevice.ACTION_ACL_DISCONNECTED,
                    BluetoothDevice.ACTION_BOND_STATE_CHANGED -> {
                        refreshDualBluetoothStatus(context)
                        onConnectionChanged()
                    }
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_FOUND)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED
        )
        return receiver
    }

    fun classifyDeviceRole(name: String, majorDeviceClass: Int?): BluetoothDeviceRole {
        val lower = name.lowercase()
        val gamepadKeywords = listOf(
            "controller", "gamepad", "xbox", "dualsense", "dualshock",
            "wireless controller", "8bitdo", "switch", "joy-con", "pro controller",
            "backbone", "kishi", "razer", "steelseries", "gamesir", "flydigi", "stadia"
        )
        val tvKeywords = listOf(
            "tv", "bravia", "samsung", "lg ", "webos", "oled", "qled", "roku",
            "fire tv", "android tv", "google tv", "shield", "chromecast", "soundbar",
            "sonos", "bose", "jbl", "vizio", "hisense", "tcl", "philips", "speaker", "avr"
        )

        return when {
            gamepadKeywords.any { lower.contains(it) } ||
                majorDeviceClass == BluetoothClass.Device.Major.PERIPHERAL -> BluetoothDeviceRole.GAME_CONTROLLER
            tvKeywords.any { lower.contains(it) } ||
                majorDeviceClass == BluetoothClass.Device.Major.AUDIO_VIDEO -> BluetoothDeviceRole.TV_OR_AUDIO
            else -> BluetoothDeviceRole.OTHER
        }
    }

    @SuppressLint("MissingPermission")
    private fun BluetoothDevice.toControllerDevice(isBonded: Boolean): BluetoothControllerDevice {
        val devName = runCatching { name }.getOrNull().orEmpty().ifBlank { "Bluetooth Device ($address)" }
        val majorClass = runCatching { bluetoothClass?.majorDeviceClass }.getOrNull()
        val role = classifyDeviceRole(devName, majorClass)
        return BluetoothControllerDevice(
            address = address,
            name = devName,
            isBonded = isBonded,
            isLikelyGamepad = role == BluetoothDeviceRole.GAME_CONTROLLER,
            role = role
        )
    }
}
