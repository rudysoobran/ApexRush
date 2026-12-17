package com.example.engine

import android.content.Context
import android.hardware.input.InputManager
import android.os.Build
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import com.example.model.BindingType
import com.example.model.ControllerBinding
import com.example.model.ControllerMappingConfig
import com.example.model.GameControlAction
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.math.abs

data class ConnectedGamepadInfo(
    val deviceId: Int,
    val name: String,
    val vendorId: Int,
    val productId: Int,
    val isExternal: Boolean
)

data class GamepadLiveState(
    val pressedKeyCodes: Set<Int> = emptySet(),
    val axisValues: Map<Int, Float> = emptyMap(),
    val lastCapturedBinding: ControllerBinding? = null,
    val lastCapturedTimestampMs: Long = 0L,
    val lastActiveDeviceName: String? = null
)

/**
 * Captures real Android InputDevice gamepad/joystick KeyEvents and MotionEvents
 * and maps them dynamically using the player's customized ControllerMappingConfig.
 */
object ControllerInputManager {

    private var inputManager: InputManager? = null
    private var appContext: Context? = null
    private var registered = false

    private val _connectedGamepads = MutableStateFlow<List<ConnectedGamepadInfo>>(emptyList())
    val connectedGamepads: StateFlow<List<ConnectedGamepadInfo>> = _connectedGamepads.asStateFlow()

    private val _liveState = MutableStateFlow(GamepadLiveState())
    val liveState: StateFlow<GamepadLiveState> = _liveState.asStateFlow()

    @Volatile
    var isRemappingCaptureActive: Boolean = false

    private val deviceListener = object : InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(deviceId: Int) = refreshConnectedGamepads()
        override fun onInputDeviceRemoved(deviceId: Int) {
            refreshConnectedGamepads()
            _liveState.update { it.copy(pressedKeyCodes = emptySet(), axisValues = emptyMap()) }
        }
        override fun onInputDeviceChanged(deviceId: Int) = refreshConnectedGamepads()
    }

    fun initialize(context: Context) {
        if (registered) return
        val ctx = context.applicationContext
        appContext = ctx
        val im = ctx.getSystemService(Context.INPUT_SERVICE) as? InputManager ?: return
        inputManager = im
        im.registerInputDeviceListener(deviceListener, null)
        registered = true
        refreshConnectedGamepads()
    }

    fun refreshConnectedGamepads() {
        val im = inputManager ?: return
        val list = im.inputDeviceIds.toList().mapNotNull { id ->
            val dev = im.getInputDevice(id) ?: return@mapNotNull null
            if (isGamepadDevice(dev)) {
                val external = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    dev.isExternal
                } else {
                    !dev.isVirtual
                }
                ConnectedGamepadInfo(
                    deviceId = dev.id,
                    name = dev.name.ifBlank { "Bluetooth Controller" },
                    vendorId = dev.vendorId,
                    productId = dev.productId,
                    isExternal = external
                )
            } else {
                null
            }
        }
        _connectedGamepads.value = list
        appContext?.let { BluetoothControllerHelper.refreshDualBluetoothStatus(it) }
    }

    fun isGamepadDevice(device: InputDevice?): Boolean {
        if (device == null || device.isVirtual) return false
        val sources = device.sources
        val hasGamepad = (sources and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD
        val hasJoystick = (sources and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
        return hasGamepad || hasJoystick
    }

    fun isGamepadKeyEvent(event: KeyEvent): Boolean {
        val src = event.source
        val fromGamepad = (src and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
            (src and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK ||
            (src and InputDevice.SOURCE_DPAD) == InputDevice.SOURCE_DPAD
        if (!fromGamepad) return false
        // Let system volume / power keys behave normally
        return when (event.keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP,
            KeyEvent.KEYCODE_VOLUME_DOWN,
            KeyEvent.KEYCODE_VOLUME_MUTE,
            KeyEvent.KEYCODE_POWER -> false
            else -> true
        }
    }

    fun handleKeyEvent(event: KeyEvent, consumeGameplayEvents: Boolean): Boolean {
        if (!isGamepadKeyEvent(event)) return false
        val keyCode = event.keyCode
        val devName = event.device?.name

        if (event.action == KeyEvent.ACTION_DOWN) {
            if (event.repeatCount == 0) {
                val binding = ControllerBinding(BindingType.KEY_CODE, keyCode)
                _liveState.update { state ->
                    state.copy(
                        pressedKeyCodes = state.pressedKeyCodes + keyCode,
                        lastCapturedBinding = binding,
                        lastCapturedTimestampMs = System.currentTimeMillis(),
                        lastActiveDeviceName = devName ?: state.lastActiveDeviceName
                    )
                }
            }
            return consumeGameplayEvents || isRemappingCaptureActive
        } else if (event.action == KeyEvent.ACTION_UP) {
            _liveState.update { state ->
                state.copy(pressedKeyCodes = state.pressedKeyCodes - keyCode)
            }
            return consumeGameplayEvents || isRemappingCaptureActive
        }
        return false
    }

    fun handleGenericMotionEvent(event: MotionEvent, consumeEvents: Boolean): Boolean {
        val isJoystick = (event.source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK ||
            (event.source and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD
        if (!isJoystick || event.action != MotionEvent.ACTION_MOVE) return false

        val device = event.device
        val axesToRead = intArrayOf(
            MotionEvent.AXIS_X,
            MotionEvent.AXIS_Y,
            MotionEvent.AXIS_Z,
            MotionEvent.AXIS_RZ,
            MotionEvent.AXIS_HAT_X,
            MotionEvent.AXIS_HAT_Y,
            MotionEvent.AXIS_LTRIGGER,
            MotionEvent.AXIS_RTRIGGER,
            MotionEvent.AXIS_BRAKE,
            MotionEvent.AXIS_GAS
        )

        val updatedAxes = mutableMapOf<Int, Float>()
        var capturedTriggerOrStick: ControllerBinding? = null

        for (axis in axesToRead) {
            val raw = event.getAxisValue(axis)
            val flat = device?.getMotionRange(axis, event.source)?.flat ?: 0.08f
            val filtered = if (abs(raw) <= maxOf(flat, 0.06f)) 0f else raw.coerceIn(-1f, 1f)

            // Normalize Android's duplicate GAS/BRAKE onto RTRIGGER/LTRIGGER
            val canonicalAxis = when (axis) {
                MotionEvent.AXIS_GAS -> MotionEvent.AXIS_RTRIGGER
                MotionEvent.AXIS_BRAKE -> MotionEvent.AXIS_LTRIGGER
                else -> axis
            }
            val prev = updatedAxes[canonicalAxis] ?: 0f
            if (abs(filtered) >= abs(prev)) {
                updatedAxes[canonicalAxis] = filtered
            }
        }

        // Check if a trigger or stick moved far enough for capture during remapping
        if (isRemappingCaptureActive) {
            for ((axis, value) in updatedAxes) {
                if (value > 0.60f) {
                    capturedTriggerOrStick = ControllerBinding(BindingType.AXIS_POSITIVE, axis)
                    break
                } else if (value < -0.60f && axis != MotionEvent.AXIS_LTRIGGER && axis != MotionEvent.AXIS_RTRIGGER) {
                    capturedTriggerOrStick = ControllerBinding(BindingType.AXIS_NEGATIVE, axis)
                    break
                }
            }
        }

        _liveState.update { state ->
            state.copy(
                axisValues = updatedAxes,
                lastCapturedBinding = capturedTriggerOrStick ?: state.lastCapturedBinding,
                lastCapturedTimestampMs = if (capturedTriggerOrStick != null) System.currentTimeMillis() else state.lastCapturedTimestampMs,
                lastActiveDeviceName = device?.name ?: state.lastActiveDeviceName
            )
        }
        return consumeEvents || isRemappingCaptureActive
    }

    fun isActionActive(
        action: GameControlAction,
        config: ControllerMappingConfig,
        live: GamepadLiveState = _liveState.value
    ): Boolean {
        val binding = config.bindings[action] ?: return false
        return when (binding.type) {
            BindingType.KEY_CODE -> {
                if (binding.code in live.pressedKeyCodes) return true
                // Also honor analog trigger counterparts when bound to L2/R2
                when (binding.code) {
                    KeyEvent.KEYCODE_BUTTON_R2 -> (live.axisValues[MotionEvent.AXIS_RTRIGGER] ?: 0f) > 0.25f
                    KeyEvent.KEYCODE_BUTTON_L2 -> (live.axisValues[MotionEvent.AXIS_LTRIGGER] ?: 0f) > 0.25f
                    else -> false
                }
            }
            BindingType.AXIS_POSITIVE -> {
                val valAxis = live.axisValues[binding.code] ?: 0f
                if (valAxis > 0.25f) return true
                // Also honor digital key counterparts for L2/R2
                when (binding.code) {
                    MotionEvent.AXIS_RTRIGGER, MotionEvent.AXIS_GAS -> KeyEvent.KEYCODE_BUTTON_R2 in live.pressedKeyCodes
                    MotionEvent.AXIS_LTRIGGER, MotionEvent.AXIS_BRAKE -> KeyEvent.KEYCODE_BUTTON_L2 in live.pressedKeyCodes
                    else -> false
                }
            }
            BindingType.AXIS_NEGATIVE -> (live.axisValues[binding.code] ?: 0f) < -0.35f
        }
    }

    fun computeSteering(
        config: ControllerMappingConfig,
        live: GamepadLiveState = _liveState.value
    ): Float {
        val primaryAxis = live.axisValues[config.steeringAxis.axisCode] ?: 0f
        val hatFallback = live.axisValues[MotionEvent.AXIS_HAT_X] ?: 0f
        val rawAnalog = if (abs(primaryAxis) > config.deadzone) {
            val sign = if (primaryAxis > 0f) 1f else -1f
            sign * ((abs(primaryAxis) - config.deadzone) / (1f - config.deadzone)).coerceIn(0f, 1f)
        } else if (abs(hatFallback) > 0.3f) {
            hatFallback.coerceIn(-1f, 1f)
        } else {
            0f
        }

        val leftBtn = isActionActive(GameControlAction.STEER_LEFT, config, live)
        val rightBtn = isActionActive(GameControlAction.STEER_RIGHT, config, live)
        val digitalSteer = when {
            leftBtn && !rightBtn -> -1f
            rightBtn && !leftBtn -> 1f
            else -> 0f
        }

        val combined = if (abs(rawAnalog) > 0.05f) rawAnalog else digitalSteer
        return (if (config.invertSteering) -combined else combined).coerceIn(-1f, 1f)
    }

    fun buildRaceInput(
        config: ControllerMappingConfig,
        live: GamepadLiveState = _liveState.value
    ): RaceInput {
        val steer = computeSteering(config, live)
        val brake = isActionActive(GameControlAction.BRAKE_DRIFT, config, live)
        val throttle = if (config.autoThrottleWithController) {
            !brake
        } else {
            isActionActive(GameControlAction.THROTTLE, config, live)
        }
        val nitro = isActionActive(GameControlAction.NITRO, config, live)
        val fire = isActionActive(GameControlAction.FIRE_WEAPON, config, live)
        return RaceInput(
            throttle = throttle,
            brake = brake,
            steer = steer,
            nitro = nitro,
            drift = brake && abs(steer) > 0.2f,
            fire = fire
        )
    }
}
