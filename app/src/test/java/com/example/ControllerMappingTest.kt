package com.example

import android.view.KeyEvent
import android.view.MotionEvent
import com.example.engine.ControllerInputManager
import com.example.engine.GamepadLiveState
import com.example.model.BindingType
import com.example.model.ControllerBinding
import com.example.model.ControllerMappingConfig
import com.example.model.GameControlAction
import com.example.model.SteeringAxisOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ControllerMappingTest {

    @Test
    fun jsonSerializationRoundTripPreservesCustomBindingsAndSettings() {
        val customBindings = ControllerMappingConfig.defaultBindings().toMutableMap().apply {
            put(GameControlAction.FIRE_WEAPON, ControllerBinding(BindingType.KEY_CODE, KeyEvent.KEYCODE_BUTTON_R1))
            put(GameControlAction.NITRO, ControllerBinding(BindingType.KEY_CODE, KeyEvent.KEYCODE_BUTTON_Y))
            put(GameControlAction.THROTTLE, ControllerBinding(BindingType.KEY_CODE, KeyEvent.KEYCODE_BUTTON_A))
        }
        val original = ControllerMappingConfig(
            bindings = customBindings,
            steeringAxis = SteeringAxisOption.RIGHT_STICK,
            deadzone = 0.22f,
            invertSteering = true,
            autoThrottleWithController = true
        )

        val serialized = original.toJsonString()
        val restored = ControllerMappingConfig.fromJsonString(serialized)

        assertEquals(original.steeringAxis, restored.steeringAxis)
        assertEquals(original.deadzone, restored.deadzone, 0.001f)
        assertEquals(original.invertSteering, restored.invertSteering)
        assertEquals(original.autoThrottleWithController, restored.autoThrottleWithController)
        assertEquals(original.bindings, restored.bindings)
    }

    @Test
    fun computeSteeringRespectsDeadzoneAndInvertSetting() {
        val config = ControllerMappingConfig(
            steeringAxis = SteeringAxisOption.LEFT_STICK,
            deadzone = 0.20f,
            invertSteering = false
        )

        val insideDeadzone = GamepadLiveState(axisValues = mapOf(MotionEvent.AXIS_X to 0.15f))
        assertEquals(0f, ControllerInputManager.computeSteering(config, insideDeadzone), 0.001f)

        val fullRight = GamepadLiveState(axisValues = mapOf(MotionEvent.AXIS_X to 1.0f))
        assertEquals(1f, ControllerInputManager.computeSteering(config, fullRight), 0.001f)

        val invertedConfig = config.copy(invertSteering = true)
        assertEquals(-1f, ControllerInputManager.computeSteering(invertedConfig, fullRight), 0.001f)
    }

    @Test
    fun buildRaceInputAppliesCustomRemappedControlsAndTriggerCompat() {
        val customConfig = ControllerMappingConfig(
            bindings = mapOf(
                GameControlAction.THROTTLE to ControllerBinding(BindingType.AXIS_POSITIVE, MotionEvent.AXIS_RTRIGGER),
                GameControlAction.BRAKE_DRIFT to ControllerBinding(BindingType.KEY_CODE, KeyEvent.KEYCODE_BUTTON_B),
                GameControlAction.NITRO to ControllerBinding(BindingType.KEY_CODE, KeyEvent.KEYCODE_BUTTON_R1),
                GameControlAction.FIRE_WEAPON to ControllerBinding(BindingType.KEY_CODE, KeyEvent.KEYCODE_BUTTON_L1),
                GameControlAction.STEER_LEFT to ControllerBinding(BindingType.KEY_CODE, KeyEvent.KEYCODE_DPAD_LEFT),
                GameControlAction.STEER_RIGHT to ControllerBinding(BindingType.KEY_CODE, KeyEvent.KEYCODE_DPAD_RIGHT),
                GameControlAction.PAUSE to ControllerBinding(BindingType.KEY_CODE, KeyEvent.KEYCODE_BUTTON_START)
            ),
            autoThrottleWithController = false
        )

        // Controller reports digital R2 instead of analog axis + L1 fire + B drift + left stick steer
        val live = GamepadLiveState(
            pressedKeyCodes = setOf(
                KeyEvent.KEYCODE_BUTTON_R2,
                KeyEvent.KEYCODE_BUTTON_L1,
                KeyEvent.KEYCODE_BUTTON_B
            ),
            axisValues = mapOf(MotionEvent.AXIS_X to -0.8f)
        )

        val input = ControllerInputManager.buildRaceInput(customConfig, live)
        assertTrue(input.throttle)
        assertTrue(input.brake)
        assertTrue(input.fire)
        assertFalse(input.nitro)
        assertTrue(input.drift)
        assertTrue(input.steer < -0.5f)
    }
}
