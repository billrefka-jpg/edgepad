package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Swipe
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Swipe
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.overlay.EdgeOverlayService
import com.example.ui.EdgePadViewModel
import com.example.ui.components.InAppEdgeSwipeContainer
import com.example.ui.screens.PadsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.screens.ZonesScreen
import com.example.ui.theme.EdgePadTheme

object EdgePadRoutes {
    const val STUDIO = "studio"
    const val PADS = "pads"
    const val ZONES = "zones"
    const val SETTINGS = "settings"
}

private data class NavDestinationItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val TopDestinations = listOf(
    NavDestinationItem(
        route = EdgePadRoutes.STUDIO,
        label = "Studio",
        selectedIcon = Icons.Rounded.Home,
        unselectedIcon = Icons.Outlined.Home
    ),
    NavDestinationItem(
        route = EdgePadRoutes.PADS,
        label = "Pads",
        selectedIcon = Icons.Rounded.Dashboard,
        unselectedIcon = Icons.Outlined.Dashboard
    ),
    NavDestinationItem(
        route = EdgePadRoutes.ZONES,
        label = "Edges",
        selectedIcon = Icons.Rounded.Swipe,
        unselectedIcon = Icons.Outlined.Swipe
    ),
    NavDestinationItem(
        route = EdgePadRoutes.SETTINGS,
        label = "Settings",
        selectedIcon = Icons.Rounded.Settings,
        unselectedIcon = Icons.Outlined.Settings
    )
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            EdgePadRootApp()
        }
    }
}

@Composable
fun EdgePadRootApp(viewModel: EdgePadViewModel = viewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: EdgePadRoutes.STUDIO
    val snackbarHostState = remember { SnackbarHostState() }
    var programmaticOpenPadId by remember { mutableStateOf<Long?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        if (Settings.canDrawOverlays(context)) {
            EdgeOverlayService.start(context)
            viewModel.setSystemOverlayActive(true)
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshPermissionsAndApps()
    }

    LaunchedEffect(uiState.statusMessage) {
        val msg = uiState.statusMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    fun handleToggleSystemOverlay() {
        if (uiState.settings.systemOverlayActive) {
            EdgeOverlayService.stop(context)
            viewModel.setSystemOverlayActive(false)
            viewModel.postMessage("System-wide edge overlay paused")
            return
        }
        if (!Settings.canDrawOverlays(context)) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}")
            )
            runCatching { context.startActivity(intent) }
                .onFailure { viewModel.postMessage("Open Android Settings to allow Display Over Other Apps") }
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        EdgeOverlayService.start(context)
        viewModel.setSystemOverlayActive(true)
        viewModel.postMessage("System-wide edge overlay started")
    }

    fun navigateTo(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    EdgePadTheme(darkTheme = uiState.settings.darkMode) {
        InAppEdgeSwipeContainer(
            padsWithSlots = uiState.padsWithSlots,
            edgeZones = uiState.edgeZones,
            settings = uiState.settings,
            isTorchOn = uiState.isTorchOn,
            programmaticOpenPadId = programmaticOpenPadId,
            onProgrammaticOpenConsumed = { programmaticOpenPadId = null },
            onExecuteSlot = { slot -> viewModel.executeSlot(slot) }
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavRail = maxWidth >= 600.dp

                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    contentWindowInsets = WindowInsets.statusBars,
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    bottomBar = {
                        if (!useNavRail) {
                            NavigationBar(
                                windowInsets = WindowInsets.navigationBars,
                                containerColor = MaterialTheme.colorScheme.surface
                            ) {
                                TopDestinations.forEach { item ->
                                    val selected = currentRoute == item.route
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { navigateTo(item.route) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                contentDescription = item.label
                                            )
                                        },
                                        label = { Text(item.label) },
                                        modifier = Modifier.testTag("nav_${item.route}")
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
                        if (useNavRail) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surface
                            ) {
                                TopDestinations.forEach { item ->
                                    val selected = currentRoute == item.route
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { navigateTo(item.route) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                contentDescription = item.label
                                            )
                                        },
                                        label = { Text(item.label) },
                                        modifier = Modifier.testTag("rail_${item.route}")
                                    )
                                }
                            }
                        }

                        NavHost(
                            navController = navController,
                            startDestination = EdgePadRoutes.STUDIO,
                            modifier = Modifier.weight(1f)
                        ) {
                            composable(EdgePadRoutes.STUDIO) {
                                StudioScreen(
                                    uiState = uiState,
                                    onOpenPad = { padId -> programmaticOpenPadId = padId },
                                    onToggleSystemOverlay = { handleToggleSystemOverlay() },
                                    onSelectGestureMode = viewModel::setGestureMode,
                                    onLaunchHistoryItem = viewModel::executeHistoryItem,
                                    onClearHistory = viewModel::clearHistory,
                                    onNavigateToZones = { navigateTo(EdgePadRoutes.ZONES) }
                                )
                            }
                            composable(EdgePadRoutes.PADS) {
                                PadsScreen(
                                    uiState = uiState,
                                    onSelectPad = viewModel::selectPadForEditing,
                                    onCreatePad = viewModel::createPad,
                                    onUpdatePad = viewModel::updatePad,
                                    onDeletePad = viewModel::deletePad,
                                    onAssignSlot = viewModel::assignSlot,
                                    onClearSlot = viewModel::clearSlot,
                                    onTestPad = { padId -> programmaticOpenPadId = padId }
                                )
                            }
                            composable(EdgePadRoutes.ZONES) {
                                ZonesScreen(
                                    uiState = uiState,
                                    onCreateZone = viewModel::createZone,
                                    onUpdateZone = viewModel::updateZone,
                                    onDeleteZone = viewModel::deleteZone
                                )
                            }
                            composable(EdgePadRoutes.SETTINGS) {
                                SettingsScreen(
                                    uiState = uiState,
                                    onToggleSystemOverlay = { handleToggleSystemOverlay() },
                                    onSelectGestureMode = viewModel::setGestureMode,
                                    onChangeSwipeThreshold = viewModel::setSwipeThresholdDp,
                                    onChangePadScale = viewModel::setPadScale,
                                    onChangePadOpacity = viewModel::setPadOpacity,
                                    onToggleShowLabels = viewModel::setShowLabels,
                                    onToggleHaptics = viewModel::setHapticFeedback,
                                    onToggleAggressiveCapture = viewModel::setAggressiveEdgeCapture,
                                    onToggleDarkMode = viewModel::setDarkMode,
                                    onRefreshApps = {
                                        viewModel.refreshPermissionsAndApps()
                                        viewModel.postMessage("App list refreshed")
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
