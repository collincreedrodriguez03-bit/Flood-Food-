package com.example

import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.game.AppScreen
import com.example.game.GameViewModel
import com.example.ui.GameHudScreen
import com.example.ui.HowToPlayScreen
import com.example.ui.MainMenuScreen
import com.example.ui.SpriteSheetScreen
import com.example.ui.UnitIndexScreen
import com.example.ui.theme.FloodFoodTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FloodFoodTheme {
                val vm: GameViewModel = viewModel()
                val state by vm.uiState.collectAsStateWithLifecycle()

                // Landscape RTS layout during gameplay; flexible orientation for menu & sprite sheet
                LaunchedEffect(state.screen) {
                    requestedOrientation = when (state.screen) {
                        AppScreen.GAME -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                        else -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                    }
                }

                BackHandler(enabled = state.screen != AppScreen.MENU) {
                    vm.navigateBack()
                }

                when (state.screen) {
                    AppScreen.MENU -> MainMenuScreen(
                        onPlayClick = vm::startSlice1,
                        onSpriteSheetClick = vm::openSpriteSheet,
                        onUnitIndexClick = vm::openUnitIndex,
                        onHowToPlayClick = vm::openHowToPlay,
                    )
                    AppScreen.GAME -> GameHudScreen(
                        state = state,
                        onBackToMenu = vm::returnToMenu,
                        onOpenSpriteSheet = vm::openSpriteSheet,
                        onTogglePause = vm::togglePause,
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
                        onToggleWrapGrid = vm::toggleWrapGrid,
                        onToggleEventLog = vm::toggleEventLog,
                        onTapWorld = vm::onMapTap,
                        onBoxSelectWorld = vm::onBoxSelect,
                        onPanWorld = vm::panCamera,
                        onZoom = vm::zoomCamera,
                        onZoomIn = vm::zoomIn,
                        onZoomOut = vm::zoomOut,
                        onJumpHq = vm::jumpToHq,
                        onJumpColony = vm::jumpToColony,
                        onJumpNest = vm::jumpToNest,
                        onJumpToWorld = vm::jumpCameraTo,
                        onResetZoom = vm::resetZoom,
                        onSelectArmy = vm::selectAllArmy,
                        onSelectCivs = vm::selectAllCivilians,
                        onOrderClaim = vm::orderClaimNearest,
                        onOrderAttackNest = vm::orderAttackNest,
                        onOrderHold = vm::orderHold,
                        onToggleSpaceView = vm::toggleSpaceView,
                        onSelectSpaceLocation = vm::selectSpaceLocation,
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
            }
        }
    }
}
