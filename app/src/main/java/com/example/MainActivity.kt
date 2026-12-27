package com.example

import android.content.pm.ActivityInfo
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.game.AppScreen
import com.example.game.GameViewModel
import com.example.ui.GameHudScreen
import com.example.ui.HowToPlayScreen
import com.example.ui.MainMenuScreen
import com.example.ui.SettingsDialog
import com.example.ui.SpriteSheetScreen
import com.example.ui.UnitIndexScreen
import com.example.ui.theme.FloodFoodTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // BUG 1 FIX: Force true full-screen sensorLandscape for menu, gameplay, space, and sub-screens
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        enableEdgeToEdge()
        configureFullscreenLandscapeWindow()

        setContent {
            FloodFoodTheme {
                val vm: GameViewModel = viewModel()
                val state by vm.uiState.collectAsStateWithLifecycle()
                LaunchedEffect(vm) {
                    vm.attachSaveDirectory(applicationContext.filesDir)
                }

                BackHandler(enabled = state.showSettingsDialog || state.screen != AppScreen.MENU) {
                    vm.navigateBack()
                }

                when (state.screen) {
                    AppScreen.MENU -> MainMenuScreen(
                        hasSaveGame = state.hasSaveGame,
                        onPlayClick = vm::startSlice1,
                        onContinueClick = vm::continueGame,
                        onSpriteSheetClick = vm::openSpriteSheet,
                        onUnitIndexClick = vm::openUnitIndex,
                        onHowToPlayClick = vm::openHowToPlay,
                        onSettingsClick = vm::openSettingsDialog,
                    )
                    AppScreen.GAME -> GameHudScreen(
                        state = state,
                        onBackToMenu = vm::requestReturnToMenu,
                        onBackClick = vm::navigateBack,
                        onConfirmReturnToMenu = vm::confirmReturnToMenu,
                        onCancelReturnToMenu = vm::cancelReturnToMenu,
                        onRequestRetry = vm::requestRetryMatch,
                        onConfirmRetry = vm::confirmRetryMatch,
                        onCancelRetry = vm::cancelRetryMatch,
                        onOpenSettings = vm::openSettingsDialog,
                        onTogglePause = vm::togglePause,
                        onSaveGame = vm::saveGame,
                        onCycleSpeed = vm::cycleSpeed,
                        onToggleBoxSelect = vm::toggleBoxSelectMode,
                        onToggleBuildMenu = vm::toggleBuildMenu,
                        onSelectBuildingToBuild = vm::startBuildGhost,
                        onMoveGhostWorld = vm::moveBuildGhost,
                        onConfirmBuildGhost = vm::confirmBuildGhost,
                        onCancelBuildGhost = vm::cancelBuildGhost,
                        onQueueUnit = vm::queueUnit,
                        onCancelQueueItem = vm::cancelQueueItem,
                        onStartSetRally = vm::startSetRally,
                        onAutoStaff = vm::autoStaffBuildings,
                        onStaffPlus = vm::staffBuildingPlus,
                        onStaffMinus = vm::staffBuildingMinus,
                        onStaffPriority = vm::setBuildingStaffPriority,
                        onDemolishBuilding = vm::demolishBuilding,
                        onToggleWrapGrid = vm::toggleWrapGrid,
                        onToggleEventLog = vm::toggleEventLog,
                        onToggleObjectiveCard = vm::toggleObjectiveCard,
                        onToggleMinimap = vm::toggleMinimap,
                        onToggleSpaceDestPanel = vm::toggleSpaceDestPanel,
                        onCloseSpaceDestPanel = vm::closeSpaceDestPanel,
                        onTapWorld = vm::onMapTap,
                        onTapSpaceWorld = vm::onSpaceTap,
                        onTapSpaceScreen = vm::onSpaceTapScreen,
                        onBoxSelectWorld = vm::onBoxSelect,
                        onBoxSelectSpace = vm::onSpaceBoxSelect,
                        onPanWorld = vm::panCamera,
                        onPanSpace = vm::panSpaceCamera,
                        onPinchPanSpace = vm::pinchPanSpaceCamera,
                        onViewportSizeChanged = vm::onPlanetViewportSizeChanged,
                        onZoom = vm::zoomCamera,
                        onZoomIn = vm::zoomIn,
                        onZoomOut = vm::zoomOut,
                        onJumpHq = vm::jumpToHq,
                        onJumpColony = vm::jumpToColony,
                        onJumpNest = vm::jumpToNest,
                        onJumpToWorld = vm::jumpCameraTo,
                        onResetZoom = vm::resetZoom,
                        onSelectArmy = vm::selectAllArmy,
                        onSelectSpaceFleet = vm::selectAllSpaceFleet,
                        onSelectCivs = vm::selectAllCivilians,
                        onSelectGroup = vm::selectGroup,
                        onAssignGroup = vm::assignGroup,
                        onClearSelection = vm::clearCurrentSelection,
                        onOrderClaimOrDock = vm::orderDockOrClaim,
                        onOrderAttack = vm::orderAttackNest,
                        onOrderHold = vm::orderHold,
                        onTogglePatrol = vm::togglePatrolMode,
                        onOrderEscort = vm::orderEscort,
                        onToggleOrbitalSupport = vm::toggleOrbitalSupportMode,
                        onCancelOrbitalSupport = { vm.cancelOrbitalSupportMode() },
                        onOrderEmbark = vm::orderEmbarkToTransport,
                        onUnloadTransport = vm::unloadSelectedTransport,
                        onLiftTransportToOrbit = vm::liftSelectedTransportToOrbit,
                        onLandTransport = { vm.landTransportFromSpace() },
                        onToggleAirDock = vm::toggleAirDockSelected,
                        onDismissCrashNotice = vm::dismissCrashNotice,
                        onToggleSpaceView = vm::toggleSpaceView,
                        onSelectSpaceLocation = vm::selectSpaceLocation,
                        onStartSetSpaceRally = vm::startSetSpaceRally,
                        onTravelOrLand = vm::travelOrLandAtLocation,
                        onFleetStrike = vm::sendFleetStrike,
                        onSendConvoy = vm::sendTransportConvoy,
                        onReinforceDefense = vm::reinforceOrbitalDefense,
                        onRollCargo = vm::rollCargoPreview,
                        onRetry = vm::retrySlice1,
                    )
                    AppScreen.SPRITE_SHEET -> SpriteSheetScreen(
                        onBack = vm::navigateBack,
                    )
                    AppScreen.UNIT_INDEX -> UnitIndexScreen(
                        onBack = vm::navigateBack,
                    )
                    AppScreen.HOW_TO_PLAY -> HowToPlayScreen(
                        onBack = vm::navigateBack,
                    )
                }

                if (state.showSettingsDialog) {
                    SettingsDialog(
                        developerModeEnabled = state.developerModeEnabled,
                        showWrapGrid = state.showWrapGrid,
                        showEventLog = state.showEventLog,
                        onSetDeveloperMode = vm::setDeveloperMode,
                        onToggleWrapGrid = vm::toggleWrapGrid,
                        onToggleEventLog = vm::toggleEventLog,
                        onDismiss = vm::closeSettingsDialog,
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        ViewModelProvider(this)[GameViewModel::class.java].onAppResumed()
    }

    override fun onPause() {
        ViewModelProvider(this)[GameViewModel::class.java].onAppBackgrounded(triggerAutosave = true)
        super.onPause()
    }

    override fun onStop() {
        ViewModelProvider(this)[GameViewModel::class.java].onAppBackgrounded(triggerAutosave = true)
        super.onStop()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            configureFullscreenLandscapeWindow()
            ViewModelProvider(this)[GameViewModel::class.java].onAppResumed()
        } else {
            ViewModelProvider(this)[GameViewModel::class.java].onAppBackgrounded(triggerAutosave = true)
        }
    }

    private fun configureFullscreenLandscapeWindow() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }
}
