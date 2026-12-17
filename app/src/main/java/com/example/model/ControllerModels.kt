package com.example.model

import android.view.KeyEvent
import android.view.MotionEvent
import org.json.JSONObject

enum class GameControlAction(val label: String, val description: String) {
    THROTTLE("Accelerate / Gas", "Hold to accelerate forward"),
    BRAKE_DRIFT("Brake & Drift", "Slow down or initiate corner drift"),
    NITRO("Nitro Boost", "Ignite high-speed cryo nitro"),
    FIRE_WEAPON("Fire Weapons", "Shoot mounted plasma/rail weapons"),
    STEER_LEFT("Steer Left (Digital)", "Steer left using a button or D-Pad"),
    STEER_RIGHT("Steer Right (Digital)", "Steer right using a button or D-Pad"),
    PAUSE("Pause Race", "Open the in-race pause menu")
}

enum class SteeringAxisOption(val label: String, val axisCode: Int) {
    LEFT_STICK("Left Thumbstick", MotionEvent.AXIS_X),
    RIGHT_STICK("Right Thumbstick", MotionEvent.AXIS_Z),
    DPAD_HAT("D-Pad Hat Axis", MotionEvent.AXIS_HAT_X)
}

enum class BindingType {
    KEY_CODE,
    AXIS_POSITIVE,
    AXIS_NEGATIVE
}

data class ControllerBinding(
    val type: BindingType,
    val code: Int
) {
    fun displayLabel(): String = when (type) {
        BindingType.KEY_CODE -> keyCodeLabel(code)
        BindingType.AXIS_POSITIVE -> axisLabel(code, positive = true)
        BindingType.AXIS_NEGATIVE -> axisLabel(code, positive = false)
    }

    companion object {
        fun keyCodeLabel(keyCode: Int): String = when (keyCode) {
            KeyEvent.KEYCODE_BUTTON_A -> "A / Cross"
            KeyEvent.KEYCODE_BUTTON_B -> "B / Circle"
            KeyEvent.KEYCODE_BUTTON_X -> "X / Square"
            KeyEvent.KEYCODE_BUTTON_Y -> "Y / Triangle"
            KeyEvent.KEYCODE_BUTTON_L1 -> "LB / L1"
            KeyEvent.KEYCODE_BUTTON_R1 -> "RB / R1"
            KeyEvent.KEYCODE_BUTTON_L2 -> "LT / L2"
            KeyEvent.KEYCODE_BUTTON_R2 -> "RT / R2"
            KeyEvent.KEYCODE_BUTTON_THUMBL -> "L3 Stick Click"
            KeyEvent.KEYCODE_BUTTON_THUMBR -> "R3 Stick Click"
            KeyEvent.KEYCODE_BUTTON_START -> "Start / Menu"
            KeyEvent.KEYCODE_BUTTON_SELECT -> "Select / View"
            KeyEvent.KEYCODE_DPAD_LEFT -> "D-Pad Left"
            KeyEvent.KEYCODE_DPAD_RIGHT -> "D-Pad Right"
            KeyEvent.KEYCODE_DPAD_UP -> "D-Pad Up"
            KeyEvent.KEYCODE_DPAD_DOWN -> "D-Pad Down"
            else -> KeyEvent.keyCodeToString(keyCode).removePrefix("KEYCODE_BUTTON_").removePrefix("KEYCODE_")
        }

        fun axisLabel(axis: Int, positive: Boolean): String = when (axis) {
            MotionEvent.AXIS_RTRIGGER, MotionEvent.AXIS_GAS -> "RT / R2 Trigger"
            MotionEvent.AXIS_LTRIGGER, MotionEvent.AXIS_BRAKE -> "LT / L2 Trigger"
            MotionEvent.AXIS_X -> if (positive) "Left Stick Right" else "Left Stick Left"
            MotionEvent.AXIS_Y -> if (positive) "Left Stick Down" else "Left Stick Up"
            MotionEvent.AXIS_Z -> if (positive) "Right Stick Right" else "Right Stick Left"
            MotionEvent.AXIS_RZ -> if (positive) "Right Stick Down" else "Right Stick Up"
            MotionEvent.AXIS_HAT_X -> if (positive) "D-Pad Right" else "D-Pad Left"
            MotionEvent.AXIS_HAT_Y -> if (positive) "D-Pad Down" else "D-Pad Up"
            else -> "${MotionEvent.axisToString(axis)} (${if (positive) "+" else "-"})"
        }
    }
}

data class ControllerMappingConfig(
    val bindings: Map<GameControlAction, ControllerBinding> = defaultBindings(),
    val steeringAxis: SteeringAxisOption = SteeringAxisOption.LEFT_STICK,
    val deadzone: Float = 0.15f,
    val invertSteering: Boolean = false,
    val autoThrottleWithController: Boolean = false
) {
    fun toJsonString(): String {
        val root = JSONObject()
        root.put("steeringAxis", steeringAxis.name)
        root.put("deadzone", deadzone.toDouble())
        root.put("invertSteering", invertSteering)
        root.put("autoThrottle", autoThrottleWithController)

        val bindingsJson = JSONObject()
        for ((action, binding) in bindings) {
            val bObj = JSONObject()
            bObj.put("type", binding.type.name)
            bObj.put("code", binding.code)
            bindingsJson.put(action.name, bObj)
        }
        root.put("bindings", bindingsJson)
        return root.toString()
    }

    companion object {
        fun defaultBindings(): Map<GameControlAction, ControllerBinding> = mapOf(
            GameControlAction.THROTTLE to ControllerBinding(BindingType.AXIS_POSITIVE, MotionEvent.AXIS_RTRIGGER),
            GameControlAction.BRAKE_DRIFT to ControllerBinding(BindingType.AXIS_POSITIVE, MotionEvent.AXIS_LTRIGGER),
            GameControlAction.NITRO to ControllerBinding(BindingType.KEY_CODE, KeyEvent.KEYCODE_BUTTON_A),
            GameControlAction.FIRE_WEAPON to ControllerBinding(BindingType.KEY_CODE, KeyEvent.KEYCODE_BUTTON_X),
            GameControlAction.STEER_LEFT to ControllerBinding(BindingType.KEY_CODE, KeyEvent.KEYCODE_DPAD_LEFT),
            GameControlAction.STEER_RIGHT to ControllerBinding(BindingType.KEY_CODE, KeyEvent.KEYCODE_DPAD_RIGHT),
            GameControlAction.PAUSE to ControllerBinding(BindingType.KEY_CODE, KeyEvent.KEYCODE_BUTTON_START)
        )

        fun bumperCombatPreset(): ControllerMappingConfig = ControllerMappingConfig(
            bindings = mapOf(
                GameControlAction.THROTTLE to ControllerBinding(BindingType.AXIS_POSITIVE, MotionEvent.AXIS_RTRIGGER),
                GameControlAction.BRAKE_DRIFT to ControllerBinding(BindingType.KEY_CODE, KeyEvent.KEYCODE_BUTTON_B),
                GameControlAction.NITRO to ControllerBinding(BindingType.KEY_CODE, KeyEvent.KEYCODE_BUTTON_R1),
                GameControlAction.FIRE_WEAPON to ControllerBinding(BindingType.KEY_CODE, KeyEvent.KEYCODE_BUTTON_L1),
                GameControlAction.STEER_LEFT to ControllerBinding(BindingType.KEY_CODE, KeyEvent.KEYCODE_DPAD_LEFT),
                GameControlAction.STEER_RIGHT to ControllerBinding(BindingType.KEY_CODE, KeyEvent.KEYCODE_DPAD_RIGHT),
                GameControlAction.PAUSE to ControllerBinding(BindingType.KEY_CODE, KeyEvent.KEYCODE_BUTTON_START)
            )
        )

        fun arcadeFaceButtonsPreset(): ControllerMappingConfig = ControllerMappingConfig(
            bindings = mapOf(
                GameControlAction.THROTTLE to ControllerBinding(BindingType.KEY_CODE, KeyEvent.KEYCODE_BUTTON_A),
                GameControlAction.BRAKE_DRIFT to ControllerBinding(BindingType.KEY_CODE, KeyEvent.KEYCODE_BUTTON_B),
                GameControlAction.NITRO to ControllerBinding(BindingType.KEY_CODE, KeyEvent.KEYCODE_BUTTON_Y),
                GameControlAction.FIRE_WEAPON to ControllerBinding(BindingType.KEY_CODE, KeyEvent.KEYCODE_BUTTON_X),
                GameControlAction.STEER_LEFT to ControllerBinding(BindingType.KEY_CODE, KeyEvent.KEYCODE_DPAD_LEFT),
                GameControlAction.STEER_RIGHT to ControllerBinding(BindingType.KEY_CODE, KeyEvent.KEYCODE_DPAD_RIGHT),
                GameControlAction.PAUSE to ControllerBinding(BindingType.KEY_CODE, KeyEvent.KEYCODE_BUTTON_START)
            )
        )

        fun fromJsonString(raw: String): ControllerMappingConfig {
            if (raw.isBlank()) return ControllerMappingConfig()
            return runCatching {
                val root = JSONObject(raw)
                val axisName = root.optString("steeringAxis", SteeringAxisOption.LEFT_STICK.name)
                val steeringAxis = SteeringAxisOption.entries.firstOrNull { it.name == axisName }
                    ?: SteeringAxisOption.LEFT_STICK
                val deadzone = root.optDouble("deadzone", 0.15).toFloat().coerceIn(0.05f, 0.35f)
                val invert = root.optBoolean("invertSteering", false)
                val autoThrottle = root.optBoolean("autoThrottle", false)

                val defaults = defaultBindings().toMutableMap()
                val bindingsObj = root.optJSONObject("bindings")
                if (bindingsObj != null) {
                    for (action in GameControlAction.entries) {
                        val bObj = bindingsObj.optJSONObject(action.name) ?: continue
                        val typeName = bObj.optString("type", "")
                        val type = BindingType.entries.firstOrNull { it.name == typeName } ?: continue
                        val code = bObj.optInt("code", -1)
                        if (code >= 0) {
                            defaults[action] = ControllerBinding(type, code)
                        }
                    }
                }
                ControllerMappingConfig(
                    bindings = defaults,
                    steeringAxis = steeringAxis,
                    deadzone = deadzone,
                    invertSteering = invert,
                    autoThrottleWithController = autoThrottle
                )
            }.getOrDefault(ControllerMappingConfig())
        }
    }
}
