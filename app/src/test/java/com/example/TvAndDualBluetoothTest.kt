package com.example

import android.bluetooth.BluetoothClass
import com.example.engine.BluetoothControllerHelper
import com.example.engine.BluetoothDeviceRole
import com.example.engine.ConnectedBluetoothEndpoint
import com.example.engine.DualBluetoothStatus
import com.example.engine.ExternalDisplayInfo
import com.example.engine.TvMirrorDisplayStatus
import com.example.engine.TvMirrorManager
import com.example.model.RacingCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TvAndDualBluetoothTest {

    @Test
    fun classifyDeviceRoleIdentifiesControllersAndSmartTvs() {
        assertEquals(
            BluetoothDeviceRole.GAME_CONTROLLER,
            BluetoothControllerHelper.classifyDeviceRole(
                name = "Xbox Wireless Controller",
                majorDeviceClass = BluetoothClass.Device.Major.PERIPHERAL
            )
        )
        assertEquals(
            BluetoothDeviceRole.GAME_CONTROLLER,
            BluetoothControllerHelper.classifyDeviceRole(
                name = "DualSense Wireless Controller",
                majorDeviceClass = null
            )
        )
        assertEquals(
            BluetoothDeviceRole.TV_OR_AUDIO,
            BluetoothControllerHelper.classifyDeviceRole(
                name = "Sony BRAVIA 4K TV",
                majorDeviceClass = BluetoothClass.Device.Major.AUDIO_VIDEO
            )
        )
        assertEquals(
            BluetoothDeviceRole.TV_OR_AUDIO,
            BluetoothControllerHelper.classifyDeviceRole(
                name = "Samsung QLED Soundbar",
                majorDeviceClass = null
            )
        )
    }

    @Test
    fun dualBluetoothStatusTracksTwoSimultaneousDevices() {
        val status = DualBluetoothStatus(
            connectedControllerNames = listOf("8BitDo Pro 2"),
            connectedTvAudioDevices = listOf(
                ConnectedBluetoothEndpoint(
                    name = "LG OLED TV",
                    address = "AA:BB:CC:DD:EE:FF",
                    profileLabel = "A2DP Audio",
                    role = BluetoothDeviceRole.TV_OR_AUDIO
                )
            ),
            audioOutputRouteLabel = "LG OLED TV",
            isHdmiOrTvAudioActive = true
        )

        assertTrue(status.hasControllerConnected)
        assertTrue(status.hasTvOrAudioBtConnected)
        assertTrue(status.isDualBluetoothActive)
        assertEquals(2, status.activeSimultaneousCount)
    }

    @Test
    fun tvDisplayStatusAndStandbySnapshotReflectExternalTv() {
        val display = ExternalDisplayInfo(
            displayId = 2,
            name = "Living Room OLED TV",
            widthPx = 3840,
            heightPx = 2160,
            refreshHz = 60,
            isPresentationCapable = true
        )
        val status = TvMirrorDisplayStatus(externalDisplays = listOf(display))
        assertTrue(status.isTvConnected)
        assertEquals("Living Room OLED TV", status.primaryTvName)
        assertEquals("3840×2160 • 60Hz", display.resolutionLabel)

        TvMirrorManager.clearRaceSnapshot()
        TvMirrorManager.updateStandbyLoadout(
            track = RacingCatalog.tracks.first(),
            car = RacingCatalog.cars.first(),
            livery = RacingCatalog.liveries.first()
        )
        assertFalse(TvMirrorManager.mirrorSnapshot.value.isRaceActive)
        assertEquals(RacingCatalog.cars.first().id, TvMirrorManager.mirrorSnapshot.value.car.id)
    }
}
