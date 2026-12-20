package com.example.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.LauncherTab
import com.example.model.ShizukuCommandPresets
import com.example.model.ShizukuStatus
import com.example.ui.screens.AppsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SystemScreen

private data class NavDestination(
    val tab: LauncherTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val destinations = listOf(
    NavDestination(LauncherTab.HOME, R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home),
    NavDestination(LauncherTab.APPS, R.string.nav_apps, Icons.Rounded.Apps, Icons.Outlined.Apps),
    NavDestination(LauncherTab.SYSTEM, R.string.nav_system, Icons.Rounded.Memory, Icons.Outlined.Memory),
    NavDestination(LauncherTab.SETTINGS, R.string.nav_settings, Icons.Rounded.Settings, Icons.Outlined.Settings)
)

@Composable
fun RootDeskApp(
    viewModel: LauncherViewModel
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val telemetryHistory by viewModel.telemetryHistory.collectAsStateWithLifecycle()
    val apps by viewModel.apps.collectAsStateWithLifecycle()
    val recentApps by viewModel.recentApps.collectAsStateWithLifecycle()
    val filteredApps by viewModel.filteredApps.collectAsStateWithLifecycle()
    val pinnedApps by viewModel.pinnedApps.collectAsStateWithLifecycle()
    val appsLoading by viewModel.appsLoading.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val appFilter by viewModel.appFilter.collectAsStateWithLifecycle()
    val torchOn by viewModel.torchOn.collectAsStateWithLifecycle()
    val torchAvailable by viewModel.torchAvailable.collectAsStateWithLifecycle()
    val isDefaultLauncher by viewModel.isDefaultLauncher.collectAsStateWithLifecycle()
    val mediaVolume by viewModel.mediaVolume.collectAsStateWithLifecycle()
    val mediaMaxVolume by viewModel.mediaMaxVolume.collectAsStateWithLifecycle()
    val ringVolume by viewModel.ringVolume.collectAsStateWithLifecycle()
    val ringMaxVolume by viewModel.ringMaxVolume.collectAsStateWithLifecycle()
    val shizukuState by viewModel.shizukuState.collectAsStateWithLifecycle()
    val rootManagers by viewModel.rootManagers.collectAsStateWithLifecycle()
    val rootCheckResult by viewModel.rootCheckResult.collectAsStateWithLifecycle()
    val isCheckingRoot by viewModel.isCheckingRoot.collectAsStateWithLifecycle()
    val freezerState by viewModel.freezerState.collectAsStateWithLifecycle()
    val cpuState by viewModel.cpuState.collectAsStateWithLifecycle()
    val bootAnimState by viewModel.bootAnimState.collectAsStateWithLifecycle()
    val seLinuxState by viewModel.seLinuxState.collectAsStateWithLifecycle()
    val hostsState by viewModel.hostsState.collectAsStateWithLifecycle()
    val kernelState by viewModel.kernelState.collectAsStateWithLifecycle()
    val rootBridgeState by viewModel.rootBridgeState.collectAsStateWithLifecycle()
    val simCallState by viewModel.simCallState.collectAsStateWithLifecycle()
    val powerRamState by viewModel.powerRamState.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableStateOf(LauncherTab.HOME) }
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val reportCopiedText = stringResource(R.string.system_report_copied)
    val rootReportCopiedText = stringResource(R.string.root_checker_report_copied)
    val shareChooserTitle = stringResource(R.string.system_share_chooser)
    val adbCopiedText = stringResource(R.string.shizuku_adb_copied)
    val outputCopiedText = stringResource(R.string.shizuku_output_copied)
    val bridgeSnippetCopiedText = stringResource(R.string.bridge_snippet_copied)

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.exportBackupToUri(uri)
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importBackupFromUri(uri)
        }
    }

    val pickBootAnimLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.inspectBootAnimationUri(uri)
        }
    }

    val requestPhonePermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onPhonePermissionResult(granted)
    }

    // Re-check default home launcher and audio levels whenever returning from system screens
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshDefaultLauncherState()
                viewModel.refreshAudioLevels()
                viewModel.refreshShizukuState()
                viewModel.scanRootManagers()
                viewModel.refreshPowerSaveState()
                viewModel.refreshSimCallState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(statusMessage) {
        statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    // Pressing back on a secondary tab returns smoothly to the Home launcher screen
    BackHandler(enabled = currentTab != LauncherTab.HOME) {
        currentTab = LauncherTab.HOME
    }

    val dimAlpha by animateFloatAsState(
        targetValue = if (settings.nightDimEnabled) settings.nightDimStrength.coerceIn(0.15f, 0.60f) else 0f,
        label = "night_dim_alpha"
    )

    Box(modifier = Modifier.fillMaxSize()) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp
                    ) {
                        destinations.forEach { dest ->
                            val selected = currentTab == dest.tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = dest.tab },
                                modifier = Modifier.testTag(dest.tab.testTag),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(dest.labelRes),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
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
                if (useNavigationRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(modifier = Modifier.weight(1f))
                        destinations.forEach { dest ->
                            val selected = currentTab == dest.tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = dest.tab },
                                modifier = Modifier.testTag(dest.tab.testTag),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(dest.labelRes),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 760.dp)
                    ) {
                        when (currentTab) {
                            LauncherTab.HOME -> HomeScreen(
                                telemetry = telemetry,
                                telemetryHistory = telemetryHistory,
                                allApps = apps,
                                pinnedApps = pinnedApps,
                                searchQuery = searchQuery,
                                settings = settings,
                                powerRamState = powerRamState,
                                shizukuReady = shizukuState.status == ShizukuStatus.READY,
                                torchOn = torchOn,
                                torchAvailable = torchAvailable,
                                isDefaultLauncher = isDefaultLauncher,
                                mediaVolume = mediaVolume,
                                mediaMaxVolume = mediaMaxVolume,
                                ringVolume = ringVolume,
                                ringMaxVolume = ringMaxVolume,
                                onSearchChange = viewModel::updateSearchQuery,
                                onOpenApps = { currentTab = LauncherTab.APPS },
                                onOpenSystem = { currentTab = LauncherTab.SYSTEM },
                                onOpenSettings = { currentTab = LauncherTab.SETTINGS },
                                onLaunchApp = viewModel::launchApp,
                                onUnpinApp = viewModel::togglePinned,
                                onMovePinnedApp = viewModel::movePinnedApp,
                                onRenameApp = viewModel::setCustomLabel,
                                onMediaVolumeChange = viewModel::setMediaVolume,
                                onRingVolumeChange = viewModel::setRingVolume,
                                onToggleMute = viewModel::toggleMediaMute,
                                onMediaKey = viewModel::sendMediaKey,
                                onToggleTorch = viewModel::toggleTorch,
                                onToggleKeepAwake = {
                                    viewModel.setKeepScreenOn(!settings.keepScreenOn)
                                },
                                onToggleNightDim = {
                                    viewModel.setNightDimEnabled(!settings.nightDimEnabled)
                                },
                                onCleanRam = viewModel::cleanBackgroundRam,
                                onToggleUltraBatterySaver = viewModel::setUltraBatterySaver,
                                onToggleSystemBatterySaver = viewModel::toggleSystemBatterySaver,
                                onSaveQuickNote = viewModel::setQuickNoteText,
                                onOpenSystemAction = viewModel::openSystemAction,
                                onSetDefaultLauncher = viewModel::openHomeSettings
                            )

                            LauncherTab.APPS -> AppsScreen(
                                apps = filteredApps,
                                recentApps = recentApps,
                                totalCount = apps.size,
                                pinnedPackages = settings.pinnedPackages.toSet(),
                                hiddenPackages = settings.hiddenPackages,
                                launchCounts = settings.launchCounts,
                                searchQuery = searchQuery,
                                activeFilter = appFilter,
                                sortOrder = settings.appSortOrder,
                                isGridMode = settings.appDrawerGridMode,
                                gridColumns = settings.drawerColumns,
                                iconSize = settings.drawerIconSize,
                                isLoading = appsLoading,
                                onSearchChange = viewModel::updateSearchQuery,
                                onFilterSelect = viewModel::selectAppFilter,
                                onSortSelect = viewModel::setAppSortOrder,
                                onDrawerColumnsChange = viewModel::setDrawerColumns,
                                onIconSizeChange = viewModel::setDrawerIconSize,
                                onToggleViewMode = viewModel::toggleDrawerGridMode,
                                onRefreshApps = viewModel::loadApps,
                                onLaunchApp = viewModel::launchApp,
                                onTogglePin = viewModel::togglePinned,
                                onToggleHidden = viewModel::toggleHidden,
                                onOpenDetails = viewModel::openAppDetails,
                                onRequestUninstall = viewModel::requestUninstall
                            )

                            LauncherTab.SYSTEM -> SystemScreen(
                                telemetry = telemetry,
                                shizukuState = shizukuState,
                                powerRamState = powerRamState,
                                ultraBatterySaverOn = settings.ultraBatterySaver,
                                rootManagers = rootManagers,
                                rootCheckResult = rootCheckResult,
                                isCheckingRoot = isCheckingRoot,
                                freezerState = freezerState,
                                cpuState = cpuState,
                                bootAnimState = bootAnimState,
                                bootAnimAllowedTargets = viewModel.bootAnimAllowedTargets,
                                seLinuxState = seLinuxState,
                                hostsState = hostsState,
                                kernelState = kernelState,
                                allowedReadAheadKb = viewModel.allowedReadAheadKb,
                                rootBridgeState = rootBridgeState,
                                installedApps = apps,
                                rootBridgeApiSnippet = viewModel.rootBridgeApiSnippet,
                                simCallState = simCallState,
                                onRefresh = viewModel::refreshTelemetry,
                                onCopyReport = {
                                    val report = viewModel.buildSystemReport()
                                    clipboard.setText(AnnotatedString(report))
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar(reportCopiedText)
                                    }
                                },
                                onShareReport = {
                                    val report = viewModel.buildSystemReport()
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, "RootDesk সিস্টেম রিপোর্ট")
                                        putExtra(Intent.EXTRA_TEXT, report)
                                    }
                                    runCatching {
                                        context.startActivity(
                                            Intent.createChooser(sendIntent, shareChooserTitle)
                                        )
                                    }
                                },
                                onVerifyRootAccess = viewModel::verifyRootAccess,
                                onCopyRootCheckReport = {
                                    val report = viewModel.buildRootCheckReport()
                                    if (report != null) {
                                        clipboard.setText(AnnotatedString(report))
                                        coroutineScope.launch {
                                            snackbarHostState.showSnackbar(rootReportCopiedText)
                                        }
                                    }
                                },
                                onLoadFreezerApps = viewModel::loadSystemAppsForFreezer,
                                onFreezerSearchChange = viewModel::updateFreezerSearch,
                                onFreezerFilterSelect = viewModel::selectFreezerFilter,
                                onFreezerAction = viewModel::performBloatAction,
                                onRefreshCpu = { viewModel.refreshCpuClusters(allowRootFallback = true) },
                                onApplyCpuProfile = viewModel::applyCpuProfile,
                                onApplyCpuCluster = viewModel::applyCpuClusterSettings,
                                onResetCpuDefaults = viewModel::resetCpuToDefaults,
                                onPickBootAnimZip = {
                                    pickBootAnimLauncher.launch(arrayOf("application/zip", "application/octet-stream"))
                                },
                                onToggleBootAnimPlay = viewModel::toggleBootAnimPreviewPlay,
                                onSelectBootAnimTarget = viewModel::selectBootAnimTarget,
                                onInstallBootAnim = viewModel::installSelectedBootAnimation,
                                onRestoreBootAnimBackup = viewModel::restoreBootAnimationBackup,
                                onRefreshSeLinux = { viewModel.refreshSeLinuxState(allowRootFallback = true) },
                                onSetSeLinuxEnforcing = { viewModel.setSeLinuxMode(enforcing = true) },
                                onSetSeLinuxPermissive = { viewModel.setSeLinuxMode(enforcing = false) },
                                onRefreshHosts = viewModel::refreshHostsBlockerState,
                                onSelectHostsSource = viewModel::selectHostsSource,
                                onUpdateRemoteHosts = viewModel::updateRemoteHostsList,
                                onApplyHosts = viewModel::applyHostsBlocklist,
                                onRestoreHosts = viewModel::disableAndRestoreHosts,
                                onAddCustomBlock = viewModel::addCustomBlockDomain,
                                onRemoveCustomBlock = viewModel::removeCustomBlockDomain,
                                onAddWhitelist = viewModel::addWhitelistDomain,
                                onRemoveWhitelist = viewModel::removeWhitelistDomain,
                                onRefreshKernel = { viewModel.refreshKernelTweaks(allowRootFallback = true) },
                                onApplyKernelPreset = viewModel::applyKernelPreset,
                                onApplyBlockIo = viewModel::applyBlockDeviceIo,
                                onApplyLmkPreset = viewModel::applyLmkAggressiveness,
                                onApplyVmTunables = viewModel::applyVmMemoryTunables,
                                onOpenWifiSettings = {
                                    viewModel.openSystemAction(Settings.ACTION_WIFI_SETTINGS)
                                },
                                onRefreshShizuku = viewModel::refreshShizukuState,
                                onRequestShizukuPermission = viewModel::requestShizukuPermission,
                                onOpenShizukuApp = viewModel::openShizukuApp,
                                onOpenDeveloperOptions = {
                                    viewModel.openSystemAction(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
                                },
                                onCopyAdbCommand = {
                                    clipboard.setText(AnnotatedString(ShizukuCommandPresets.ADB_START_COMMAND))
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar(adbCopiedText)
                                    }
                                },
                                onRunShizukuCommand = viewModel::runShizukuCommand,
                                onCopyShizukuOutput = { text ->
                                    clipboard.setText(AnnotatedString(text))
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar(outputCopiedText)
                                    }
                                },
                                onClearShizukuOutput = viewModel::clearShizukuOutput,
                                onCleanRam = viewModel::cleanBackgroundRam,
                                onToggleUltraBatterySaver = viewModel::setUltraBatterySaver,
                                onToggleSystemBatterySaver = viewModel::toggleSystemBatterySaver,
                                onRescanRootManagers = viewModel::scanRootManagers,
                                onOpenRootManager = viewModel::openRootManager,
                                onOpenOfficialUrl = { url ->
                                    runCatching {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        )
                                    }
                                },
                                onSetBridgeEnabled = viewModel::setRootBridgeEnabled,
                                onAuthorizeBridgeApp = viewModel::authorizeBridgeApp,
                                onToggleBridgeScope = viewModel::toggleBridgeAppScope,
                                onRemoveBridgeApp = viewModel::removeBridgeApp,
                                onRevokeAllBridgeAccess = viewModel::revokeAllBridgeAccess,
                                onClearBridgeAudit = viewModel::clearBridgeAuditLog,
                                onCopyBridgeSnippet = { snippet ->
                                    clipboard.setText(AnnotatedString(snippet))
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar(bridgeSnippetCopiedText)
                                    }
                                },
                                onRequestPhonePermission = {
                                    requestPhonePermLauncher.launch(Manifest.permission.READ_PHONE_STATE)
                                },
                                onRefreshSimCall = viewModel::refreshSimCallState,
                                onToggleSimCallBoost = viewModel::setSimCallBoostEnabled,
                                onSelectSimCallMode = viewModel::selectSimCallPerformanceMode
                            )

                            LauncherTab.SETTINGS -> SettingsScreen(
                                settings = settings,
                                isDefaultLauncher = isDefaultLauncher,
                                onSetDefaultLauncher = viewModel::openHomeSettings,
                                onDarkModeChange = viewModel::setDarkMode,
                                onAmoledBlackChange = viewModel::setAmoledBlack,
                                onKeepAwakeChange = viewModel::setKeepScreenOn,
                                on24HourClockChange = viewModel::setUse24HourClock,
                                onCompactModeChange = viewModel::setCompactMode,
                                onNightDimChange = viewModel::setNightDimEnabled,
                                onNightDimStrengthChange = viewModel::setNightDimStrength,
                                onAccentSelect = viewModel::setAccentPreset,
                                onGridColumnsSelect = viewModel::setGridColumns,
                                onDrawerColumnsSelect = viewModel::setDrawerColumns,
                                onDrawerIconSizeSelect = viewModel::setDrawerIconSize,
                                onPollingRateSelect = viewModel::setPollingRate,
                                onShowTelemetryGaugesChange = viewModel::setShowTelemetryGauges,
                                onShowTrendChartChange = viewModel::setShowTrendChart,
                                onShowQuickToolsChange = viewModel::setShowQuickTools,
                                onShowSystemShortcutsChange = viewModel::setShowSystemShortcuts,
                                onShowPowerRamCardChange = viewModel::setShowPowerRamCard,
                                onShowVolumeMediaChange = viewModel::setShowVolumeMedia,
                                onShowQuickNoteChange = viewModel::setShowQuickNote,
                                onClearRecent = viewModel::clearRecentApps,
                                onClearHidden = viewModel::clearHiddenApps,
                                onExportBackup = {
                                    exportBackupLauncher.launch("rootdesk_backup.json")
                                },
                                onImportBackup = {
                                    importBackupLauncher.launch(arrayOf("application/json", "text/plain"))
                                },
                                onResetAllSettings = viewModel::resetAllSettings,
                                onOpenSystemAction = viewModel::openSystemAction
                            )
                        }
                    }
                }
            }
        }
    }

    // Soft warm dim-night veil — non-blocking, passes all touch events through
    if (dimAlpha > 0.01f) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF1E1105).copy(alpha = dimAlpha))
        )
    }
    }
}
