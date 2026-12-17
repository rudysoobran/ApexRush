package com.example

import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.compose.ui.platform.LocalSavedStateRegistryOwner
import androidx.navigation.compose.rememberNavController
import com.example.data.local.ApexDatabase
import com.example.data.local.CarProgressEntity
import com.example.data.repository.RacingRepository
import com.example.engine.BluetoothControllerHelper
import com.example.engine.ControllerInputManager
import com.example.engine.TvMirrorManager
import com.example.model.ControlMode
import com.example.model.RaceDifficulty
import com.example.model.RacingCatalog
import com.example.ui.race.RaceScreen
import com.example.ui.race.TvMirrorPresentation
import com.example.ui.screens.ApkQrScreen
import com.example.ui.screens.CircuitsScreen
import com.example.ui.screens.ControllerSettingsScreen
import com.example.ui.screens.GarageScreen
import com.example.ui.screens.PaddockScreen
import com.example.ui.screens.RecordsScreen
import com.example.ui.screens.TvMirrorScreen
import com.example.ui.theme.ApexRushTheme
import com.example.ui.viewmodel.ApexViewModel

const val ROUTE_PADDOCK = "paddock"
const val ROUTE_CIRCUITS = "circuits"
const val ROUTE_GARAGE = "garage"
const val ROUTE_RECORDS = "records"
const val ROUTE_RACE = "race"
const val ROUTE_APK_QR = "apk_qr"
const val ROUTE_CONTROLLER = "controller"
const val ROUTE_TV_MIRROR = "tv_mirror"

private data class NavTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val hubTabs = listOf(
    NavTab(ROUTE_PADDOCK, R.string.nav_paddock, Icons.Filled.Home, Icons.Outlined.Home),
    NavTab(ROUTE_CIRCUITS, R.string.nav_circuits, Icons.Filled.Flag, Icons.Outlined.Flag),
    NavTab(ROUTE_GARAGE, R.string.nav_garage, Icons.Filled.Build, Icons.Outlined.Build),
    NavTab(ROUTE_RECORDS, R.string.nav_records, Icons.Filled.EmojiEvents, Icons.Outlined.EmojiEvents)
)

class MainActivity : ComponentActivity() {
    @Volatile
    private var isRaceGameplayActive: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ControllerInputManager.initialize(this)
        BluetoothControllerHelper.initializeProfileMonitors(this)
        TvMirrorManager.initialize(this)

        val database = ApexDatabase.getInstance(applicationContext)
        val repository = RacingRepository(database.racingDao())

        setContent {
            ApexRushTheme {
                val viewModel: ApexViewModel = viewModel(
                    factory = ApexViewModel.Factory(repository)
                )
                ApexRushApp(
                    viewModel = viewModel,
                    onRaceGameplayActiveChanged = { active -> isRaceGameplayActive = active }
                )
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_BACK && !ControllerInputManager.isRemappingCaptureActive) {
            return super.dispatchKeyEvent(event)
        }
        if (ControllerInputManager.handleKeyEvent(event, consumeGameplayEvents = isRaceGameplayActive)) {
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (ControllerInputManager.handleGenericMotionEvent(event, consumeEvents = isRaceGameplayActive)) {
            return true
        }
        return super.dispatchGenericMotionEvent(event)
    }
}

@Composable
fun ApexRushApp(
    viewModel: ApexViewModel,
    onRaceGameplayActiveChanged: (Boolean) -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val displayStatus by TvMirrorManager.displayStatus.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val viewModelStoreOwner = LocalViewModelStoreOwner.current
    val savedStateRegistryOwner = LocalSavedStateRegistryOwner.current

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val isFullScreen = currentRoute == ROUTE_RACE ||
        currentRoute == ROUTE_APK_QR ||
        currentRoute == ROUTE_CONTROLLER ||
        currentRoute == ROUTE_TV_MIRROR
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(
        uiState.profile.selectedTrackId,
        uiState.profile.selectedCarId,
        uiState.carProgress
    ) {
        val car = RacingCatalog.carById(uiState.profile.selectedCarId)
        val track = RacingCatalog.trackById(uiState.profile.selectedTrackId)
        val liveryId = uiState.carProgress[car.id]?.liveryId ?: car.defaultLiveryId
        val livery = RacingCatalog.liveryById(liveryId)
        TvMirrorManager.updateStandbyLoadout(track = track, car = car, livery = livery)
    }

    DisposableEffect(
        displayStatus.externalDisplays,
        uiState.profile.tvPresentationEnabled
    ) {
        val presentationDisplay = if (uiState.profile.tvPresentationEnabled) {
            TvMirrorManager.findPresentationDisplay()
        } else {
            null
        }
        val presentation = if (presentationDisplay != null && viewModelStoreOwner != null) {
            runCatching {
                TvMirrorPresentation(
                    outerContext = context,
                    display = presentationDisplay,
                    lifecycleOwner = lifecycleOwner,
                    viewModelStoreOwner = viewModelStoreOwner,
                    savedStateRegistryOwner = savedStateRegistryOwner
                ).apply { show() }
            }.getOrNull()
        } else {
            null
        }
        onDispose {
            runCatching { presentation?.dismiss() }
        }
    }

    LaunchedEffect(currentRoute) {
        if (currentRoute != ROUTE_RACE) {
            onRaceGameplayActiveChanged(false)
        }
    }

    LaunchedEffect(uiState.feedbackMessage) {
        val msg = uiState.feedbackMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            contentWindowInsets = if (isFullScreen) WindowInsets(0, 0, 0, 0) else WindowInsets.safeDrawing,
            bottomBar = {
                if (!isFullScreen && !useNavRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        hubTabs.forEach { tab ->
                            val selected = backStackEntry?.destination?.hierarchy?.any {
                                it.route == tab.route
                            } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag("nav_${tab.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (!isFullScreen && useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        hubTabs.forEach { tab ->
                            val selected = backStackEntry?.destination?.hierarchy?.any {
                                it.route == tab.route
                            } == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag("nav_rail_${tab.route}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_PADDOCK
                    ) {
                        composable(ROUTE_PADDOCK) {
                            PaddockScreen(
                                uiState = uiState,
                                onLaunchRace = { navController.navigate(ROUTE_RACE) },
                                onOpenGarage = { navigateToTab(ROUTE_GARAGE) },
                                onOpenCircuits = { navigateToTab(ROUTE_CIRCUITS) },
                                onOpenApkQr = { navController.navigate(ROUTE_APK_QR) },
                                onOpenControllerSettings = { navController.navigate(ROUTE_CONTROLLER) },
                                onOpenTvMirror = { navController.navigate(ROUTE_TV_MIRROR) },
                                onSetControlMode = viewModel::setControlMode,
                                onSetDifficulty = viewModel::setDifficulty,
                                onSetHapticsEnabled = viewModel::setHapticsEnabled
                            )
                        }

                        composable(ROUTE_CIRCUITS) {
                            CircuitsScreen(
                                uiState = uiState,
                                onSelectTrack = viewModel::selectTrack,
                                onRaceTrack = { trackId ->
                                    viewModel.selectTrack(trackId)
                                    navController.navigate(ROUTE_RACE)
                                }
                            )
                        }

                        composable(ROUTE_GARAGE) {
                            GarageScreen(
                                uiState = uiState,
                                onSelectCar = viewModel::selectCar,
                                onUnlockCar = viewModel::unlockCar,
                                onUpgradePart = viewModel::upgradeCarPart,
                                onSetLivery = viewModel::setCarLivery
                            )
                        }

                        composable(ROUTE_RECORDS) {
                            RecordsScreen(uiState = uiState)
                        }

                        composable(ROUTE_APK_QR) {
                            ApkQrScreen(
                                savedRepoInput = uiState.profile.githubRepoInput,
                                savedApkUrl = uiState.profile.apkDownloadUrl,
                                resolveState = uiState.apkResolveState,
                                onResolveGithubApk = viewModel::resolveAndSaveApkUrl,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(ROUTE_CONTROLLER) {
                            val activeControl = ControlMode.entries.firstOrNull {
                                it.name == uiState.profile.controlMode
                            } ?: ControlMode.TOUCH_PADS
                            ControllerSettingsScreen(
                                config = uiState.controllerConfig,
                                activeControlMode = activeControl,
                                onUpdateConfig = viewModel::updateControllerConfig,
                                onSelectControllerMode = { viewModel.setControlMode(ControlMode.GAMEPAD) },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(ROUTE_TV_MIRROR) {
                            TvMirrorScreen(
                                tvMirrorCleanHud = uiState.profile.tvMirrorCleanHud,
                                tvPresentationEnabled = uiState.profile.tvPresentationEnabled,
                                onUpdateTvMirrorSettings = viewModel::updateTvMirrorSettings,
                                onOpenControllerSettings = { navController.navigate(ROUTE_CONTROLLER) },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(ROUTE_RACE) {
                            val profile = uiState.profile
                            val car = RacingCatalog.carById(profile.selectedCarId)
                            val carProgress = uiState.carProgress[car.id] ?: CarProgressEntity(
                                carId = car.id,
                                unlocked = true,
                                liveryId = car.defaultLiveryId
                            )
                            val track = RacingCatalog.trackById(profile.selectedTrackId)
                            val controlMode = ControlMode.entries.firstOrNull {
                                it.name == profile.controlMode
                            } ?: ControlMode.TOUCH_PADS
                            val difficulty = RaceDifficulty.entries.firstOrNull {
                                it.name == profile.difficulty
                            } ?: RaceDifficulty.PRO

                            RaceScreen(
                                car = car,
                                carProgress = carProgress,
                                track = track,
                                controlMode = controlMode,
                                difficulty = difficulty,
                                hapticsEnabled = profile.hapticsEnabled,
                                controllerConfig = uiState.controllerConfig,
                                tvMirrorCleanHud = profile.tvMirrorCleanHud,
                                onGameplayInputActive = onRaceGameplayActiveChanged,
                                onToggleControlMode = viewModel::setControlMode,
                                onRecordRaceFinish = { pos, totalMs, bestLapMs, topSpeed, driftScore, takedowns ->
                                    viewModel.recordRaceFinish(
                                        trackId = track.id,
                                        carId = car.id,
                                        difficulty = difficulty,
                                        position = pos,
                                        totalTimeMs = totalMs,
                                        bestLapMs = bestLapMs,
                                        topSpeedKmh = topSpeed,
                                        driftScore = driftScore,
                                        takedowns = takedowns
                                    )
                                },
                                onExitToPaddock = {
                                    navController.popBackStack(ROUTE_PADDOCK, inclusive = false)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
