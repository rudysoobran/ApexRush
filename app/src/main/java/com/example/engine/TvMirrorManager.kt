package com.example.engine

import android.content.Context
import android.content.Intent
import android.hardware.display.DisplayManager
import android.media.MediaRouter
import android.provider.Settings
import android.view.Display
import com.example.model.CarSpec
import com.example.model.LiveryPalette
import com.example.model.RacingCatalog
import com.example.model.TrackSpec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt

data class ExternalDisplayInfo(
    val displayId: Int,
    val name: String,
    val widthPx: Int,
    val heightPx: Int,
    val refreshHz: Int,
    val isPresentationCapable: Boolean
) {
    val resolutionLabel: String
        get() = "${widthPx}×${heightPx} • ${refreshHz}Hz"
}

data class TvMirrorDisplayStatus(
    val externalDisplays: List<ExternalDisplayInfo> = emptyList(),
    val activeMediaRouteName: String? = null
) {
    val hasExternalDisplay: Boolean get() = externalDisplays.isNotEmpty()
    val hasActiveCastRoute: Boolean get() = !activeMediaRouteName.isNullOrBlank()
    val isTvConnected: Boolean get() = hasExternalDisplay || hasActiveCastRoute
    val primaryTvName: String?
        get() = externalDisplays.firstOrNull()?.name ?: activeMediaRouteName
}

data class TvMirrorSnapshot(
    val isRaceActive: Boolean = false,
    val raceState: RaceState? = null,
    val track: TrackSpec = RacingCatalog.tracks.first(),
    val car: CarSpec = RacingCatalog.cars.first(),
    val livery: LiveryPalette = RacingCatalog.liveries.first()
)

object TvMirrorManager {

    private var displayManager: DisplayManager? = null
    private var appContext: Context? = null
    private var registered = false

    private val _displayStatus = MutableStateFlow(TvMirrorDisplayStatus())
    val displayStatus: StateFlow<TvMirrorDisplayStatus> = _displayStatus.asStateFlow()

    private val _mirrorSnapshot = MutableStateFlow(TvMirrorSnapshot())
    val mirrorSnapshot: StateFlow<TvMirrorSnapshot> = _mirrorSnapshot.asStateFlow()

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = refreshDisplays()
        override fun onDisplayRemoved(displayId: Int) = refreshDisplays()
        override fun onDisplayChanged(displayId: Int) = refreshDisplays()
    }

    fun initialize(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        if (!registered) {
            val dm = ctx.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager ?: return
            displayManager = dm
            dm.registerDisplayListener(displayListener, null)
            registered = true
        }
        refreshDisplays()
    }

    fun refreshDisplays() {
        val dm = displayManager ?: return
        val presentationIds = runCatching {
            dm.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION).map { it.displayId }.toSet()
        }.getOrDefault(emptySet())

        val externals = runCatching {
            dm.displays
                .filter { it.displayId != Display.DEFAULT_DISPLAY && it.state != Display.STATE_OFF }
                .map { display ->
                    val mode = display.mode
                    ExternalDisplayInfo(
                        displayId = display.displayId,
                        name = display.name.orEmpty().ifBlank { "External TV Display" },
                        widthPx = mode.physicalWidth,
                        heightPx = mode.physicalHeight,
                        refreshHz = mode.refreshRate.roundToInt().coerceAtLeast(30),
                        isPresentationCapable = display.displayId in presentationIds ||
                            (display.flags and Display.FLAG_PRESENTATION) != 0
                    )
                }
        }.getOrDefault(emptyList())

        val activeRoute = queryActiveLiveVideoRoute(appContext)
        _displayStatus.value = TvMirrorDisplayStatus(
            externalDisplays = externals,
            activeMediaRouteName = activeRoute
        )
    }

    fun findPresentationDisplay(): Display? {
        val dm = displayManager ?: return null
        val presentationDisplays = runCatching {
            dm.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION).toList()
        }.getOrDefault(emptyList())
        return presentationDisplays.firstOrNull {
            it.displayId != Display.DEFAULT_DISPLAY && it.state != Display.STATE_OFF
        } ?: dm.displays.firstOrNull {
            it.displayId != Display.DEFAULT_DISPLAY &&
                it.state != Display.STATE_OFF &&
                (it.flags and Display.FLAG_PRESENTATION) != 0
        }
    }

    fun updateRaceSnapshot(
        raceState: RaceState,
        track: TrackSpec,
        car: CarSpec,
        livery: LiveryPalette
    ) {
        _mirrorSnapshot.value = TvMirrorSnapshot(
            isRaceActive = true,
            raceState = raceState,
            track = track,
            car = car,
            livery = livery
        )
    }

    fun updateStandbyLoadout(
        track: TrackSpec,
        car: CarSpec,
        livery: LiveryPalette
    ) {
        if (!_mirrorSnapshot.value.isRaceActive) {
            _mirrorSnapshot.value = TvMirrorSnapshot(
                isRaceActive = false,
                raceState = null,
                track = track,
                car = car,
                livery = livery
            )
        }
    }

    fun clearRaceSnapshot() {
        val prev = _mirrorSnapshot.value
        _mirrorSnapshot.value = prev.copy(
            isRaceActive = false,
            raceState = null
        )
    }

    fun openCastScreenMirroring(context: Context): Boolean {
        val candidateActions = listOf(
            Settings.ACTION_CAST_SETTINGS,
            "android.settings.WIFI_DISPLAY_SETTINGS",
            Settings.ACTION_DISPLAY_SETTINGS,
            Settings.ACTION_SETTINGS
        )
        for (action in candidateActions) {
            val intent = Intent(action).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val started = runCatching {
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            if (started) return true
        }
        return false
    }

    @Suppress("DEPRECATION")
    private fun queryActiveLiveVideoRoute(context: Context?): String? {
        if (context == null) return null
        return runCatching {
            val router = context.getSystemService(Context.MEDIA_ROUTER_SERVICE) as? MediaRouter
                ?: return@runCatching null
            val route = router.getSelectedRoute(MediaRouter.ROUTE_TYPE_LIVE_VIDEO)
            val defaultRoute = router.defaultRoute
            if (route != null && route != defaultRoute) {
                route.name?.toString()?.takeIf { it.isNotBlank() }
            } else {
                null
            }
        }.getOrNull()
    }
}
