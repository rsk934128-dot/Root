package com.example.ui

import android.app.Application
import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.SystemClock
import android.view.KeyEvent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BootAnimationRepository
import com.example.data.CpuControlRepository
import com.example.data.DeviceTelemetryRepository
import com.example.data.HostsBlockerRepository
import com.example.data.InstalledAppsRepository
import com.example.data.KernelTweakRepository
import com.example.data.LauncherPreferences
import com.example.data.RamCleanerRepository
import com.example.data.RootAccessChecker
import com.example.data.RootBridgeStore
import com.example.data.SeLinuxRepository
import com.example.data.ShizukuManager
import com.example.data.SimCallApiRepository
import com.example.data.SystemAppManagerRepository
import com.example.model.AccentPreset
import com.example.model.AppAuthStatus
import com.example.model.AppEntry
import com.example.model.AppFilter
import com.example.model.AppIconSize
import com.example.model.AppSortOrder
import com.example.model.BloatAction
import com.example.model.BootAnimUiState
import com.example.model.BridgeScope
import com.example.model.CallPerformanceMode
import com.example.model.CpuClusterInfo
import com.example.model.CpuControlUiState
import com.example.model.CpuProfilePreset
import com.example.model.DeviceTelemetry
import com.example.model.HostsBlocklistSource
import com.example.model.HostsBlockerUiState
import com.example.model.BlockDeviceIoInfo
import com.example.model.KernelProfilePreset
import com.example.model.KernelTweakUiState
import com.example.model.LmkAggressiveness
import com.example.model.LauncherSettingsState
import com.example.model.ManagedSystemApp
import com.example.model.PollingRate
import com.example.model.PowerRamUiState
import com.example.model.RootAccessStatus
import com.example.model.RootBinaryCheckResult
import com.example.model.RootBridgeUiState
import com.example.model.RootManagerTool
import com.example.model.SeLinuxUiState
import com.example.model.ShizukuCommandPreset
import com.example.model.ShizukuState
import com.example.model.ShizukuStatus
import com.example.model.SimCallApiUiState
import com.example.model.SystemAppFilter
import com.example.model.SystemAppManagerUiState
import com.example.model.SystemAppState
import com.example.model.TelemetryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class LauncherViewModel(application: Application) : AndroidViewModel(application) {

    private val preferences = LauncherPreferences(application)
    private val telemetryRepo = DeviceTelemetryRepository(application)
    private val appsRepo = InstalledAppsRepository(application)
    private val shizukuManager = ShizukuManager(application)
    private val ramCleanerRepo = RamCleanerRepository(application, shizukuManager)
    private val rootAccessChecker = RootAccessChecker(application)
    private val systemAppManagerRepo = SystemAppManagerRepository(application, shizukuManager)
    private val cpuControlRepo = CpuControlRepository()
    private val bootAnimRepo = BootAnimationRepository(application)
    private val seLinuxRepo = SeLinuxRepository()
    private val hostsBlockerRepo = HostsBlockerRepository(application)
    private val kernelTweakRepo = KernelTweakRepository()
    private val simCallRepo = SimCallApiRepository(application)
    private val audioManager = application.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    val bootAnimAllowedTargets: List<String> = bootAnimRepo.allowedTargetPaths
    val allowedReadAheadKb: List<Int> = kernelTweakRepo.allowedReadAheadKb

    val rootBridgeState: StateFlow<RootBridgeUiState> = RootBridgeStore.state
    val rootBridgeApiSnippet: String
        get() = RootBridgeStore.buildDeveloperSnippet(RootBridgeStore.getAuthority(getApplication()))

    val shizukuState: StateFlow<ShizukuState> = shizukuManager.state

    private val _rootManagers = MutableStateFlow<List<RootManagerTool>>(emptyList())
    val rootManagers: StateFlow<List<RootManagerTool>> = _rootManagers.asStateFlow()

    private val _rootCheckResult = MutableStateFlow<RootBinaryCheckResult?>(null)
    val rootCheckResult: StateFlow<RootBinaryCheckResult?> = _rootCheckResult.asStateFlow()

    private val _isCheckingRoot = MutableStateFlow(false)
    val isCheckingRoot: StateFlow<Boolean> = _isCheckingRoot.asStateFlow()

    private val _freezerState = MutableStateFlow(SystemAppManagerUiState())
    val freezerState: StateFlow<SystemAppManagerUiState> = _freezerState.asStateFlow()

    private val _cpuState = MutableStateFlow(CpuControlUiState())
    val cpuState: StateFlow<CpuControlUiState> = _cpuState.asStateFlow()

    private val _bootAnimState = MutableStateFlow(BootAnimUiState())
    val bootAnimState: StateFlow<BootAnimUiState> = _bootAnimState.asStateFlow()

    private val _seLinuxState = MutableStateFlow(SeLinuxUiState())
    val seLinuxState: StateFlow<SeLinuxUiState> = _seLinuxState.asStateFlow()

    private val _hostsState = MutableStateFlow(HostsBlockerUiState())
    val hostsState: StateFlow<HostsBlockerUiState> = _hostsState.asStateFlow()

    private val _kernelState = MutableStateFlow(KernelTweakUiState())
    val kernelState: StateFlow<KernelTweakUiState> = _kernelState.asStateFlow()

    private val _simCallState = MutableStateFlow(SimCallApiUiState())
    val simCallState: StateFlow<SimCallApiUiState> = _simCallState.asStateFlow()

    private val _powerRamState = MutableStateFlow(
        PowerRamUiState(isSystemPowerSaveOn = ramCleanerRepo.isSystemPowerSaveMode())
    )
    val powerRamState: StateFlow<PowerRamUiState> = _powerRamState.asStateFlow()

    private val _telemetry = MutableStateFlow(DeviceTelemetry())
    val telemetry: StateFlow<DeviceTelemetry> = _telemetry.asStateFlow()

    private val _telemetryHistory = MutableStateFlow<List<TelemetryPoint>>(emptyList())
    val telemetryHistory: StateFlow<List<TelemetryPoint>> = _telemetryHistory.asStateFlow()

    private val _apps = MutableStateFlow<List<AppEntry>>(emptyList())
    val apps: StateFlow<List<AppEntry>> = _apps.asStateFlow()

    private val _appsLoading = MutableStateFlow(true)
    val appsLoading: StateFlow<Boolean> = _appsLoading.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _appFilter = MutableStateFlow(AppFilter.ALL)
    val appFilter: StateFlow<AppFilter> = _appFilter.asStateFlow()

    private val _torchOn = MutableStateFlow(false)
    val torchOn: StateFlow<Boolean> = _torchOn.asStateFlow()

    private val _torchAvailable = MutableStateFlow(false)
    val torchAvailable: StateFlow<Boolean> = _torchAvailable.asStateFlow()

    private val _isDefaultLauncher = MutableStateFlow(false)
    val isDefaultLauncher: StateFlow<Boolean> = _isDefaultLauncher.asStateFlow()

    private val _mediaVolume = MutableStateFlow(0)
    val mediaVolume: StateFlow<Int> = _mediaVolume.asStateFlow()

    private val _mediaMaxVolume = MutableStateFlow(15)
    val mediaMaxVolume: StateFlow<Int> = _mediaMaxVolume.asStateFlow()

    private val _ringVolume = MutableStateFlow(0)
    val ringVolume: StateFlow<Int> = _ringVolume.asStateFlow()

    private val _ringMaxVolume = MutableStateFlow(7)
    val ringMaxVolume: StateFlow<Int> = _ringMaxVolume.asStateFlow()

    private var lastNonZeroMediaVolume = 5

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    val settings: StateFlow<LauncherSettingsState> = preferences.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = LauncherSettingsState()
        )

    // Preserve the exact user-chosen order of pinned apps
    val pinnedApps: StateFlow<List<AppEntry>> = combine(_apps, settings) { allApps, prefs ->
        val byPkg = allApps.associateBy { it.packageName }
        prefs.pinnedPackages
            .filter { it !in prefs.hiddenPackages }
            .mapNotNull { byPkg[it] }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptyList()
    )

    val recentApps: StateFlow<List<AppEntry>> = combine(_apps, settings) { allApps, prefs ->
        val byPackage = allApps.associateBy { it.packageName }
        prefs.recentPackages
            .filter { it !in prefs.hiddenPackages }
            .mapNotNull { byPackage[it] }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptyList()
    )

    val filteredApps: StateFlow<List<AppEntry>> = combine(
        _apps,
        _searchQuery,
        _appFilter,
        settings
    ) { allApps, query, filter, prefs ->
        val normalized = query.trim().lowercase()
        val pinnedSet = prefs.pinnedPackages.toSet()
        val matched = allApps.filter { app ->
            val isHidden = app.packageName in prefs.hiddenPackages
            val matchesFilter = when (filter) {
                AppFilter.ALL -> !isHidden
                AppFilter.PINNED -> !isHidden && app.packageName in pinnedSet
                AppFilter.SYSTEM -> !isHidden && app.isSystemApp
                AppFilter.HIDDEN -> isHidden
            }
            val customLabel = prefs.customLabels[app.packageName]?.lowercase().orEmpty()
            val matchesQuery = normalized.isEmpty() ||
                app.label.lowercase().contains(normalized) ||
                customLabel.contains(normalized) ||
                app.packageName.lowercase().contains(normalized)
            matchesFilter && matchesQuery
        }
        when (prefs.appSortOrder) {
            AppSortOrder.NAME -> matched.sortedBy { it.label.lowercase() }
            AppSortOrder.MOST_USED -> matched.sortedWith(
                compareByDescending<AppEntry> { prefs.launchCounts[it.packageName] ?: 0 }
                    .thenBy { it.label.lowercase() }
            )
            AppSortOrder.NEWEST -> matched.sortedWith(
                compareByDescending<AppEntry> { it.installTimeMs }
                    .thenBy { it.label.lowercase() }
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptyList()
    )

    private var torchCameraId: String? = null

    init {
        detectTorchCamera()
        refreshDefaultLauncherState()
        refreshAudioLevels()
        shizukuManager.register { granted ->
            emitMessage(
                if (granted) "Shizuku অনুমতি অনুমোদিত হয়েছে"
                else "Shizuku অনুমতি প্রত্যাখ্যান করা হয়েছে"
            )
        }
        loadApps()
        scanRootManagers()
        refreshCpuClusters(allowRootFallback = false)
        refreshBootAnimEnvironment()
        refreshSeLinuxState(allowRootFallback = false)
        refreshHostsBlockerState()
        refreshKernelTweaks(allowRootFallback = false)
        RootBridgeStore.ensureInitialized(application)
        refreshSimCallState()
        startTelemetryPolling()
    }

    override fun onCleared() {
        shizukuManager.unregister()
        super.onCleared()
    }

    private fun startTelemetryPolling() {
        viewModelScope.launch {
            settings
                .map { it.pollingRate }
                .distinctUntilChanged()
                .collectLatest { rate ->
                    while (isActive) {
                        recordTelemetrySnapshot(telemetryRepo.snapshot())
                        refreshAudioLevels()
                        delay(rate.intervalMs)
                    }
                }
        }
    }

    private fun recordTelemetrySnapshot(snap: DeviceTelemetry) {
        _telemetry.value = snap
        val point = TelemetryPoint(
            timestampMs = System.currentTimeMillis(),
            ramPercent = snap.ramRatio * 100f,
            storagePercent = snap.storageRatio * 100f
        )
        _telemetryHistory.value = (_telemetryHistory.value + point).takeLast(24)
    }

    fun refreshTelemetry() {
        viewModelScope.launch {
            recordTelemetrySnapshot(telemetryRepo.snapshot())
            refreshAudioLevels()
            _isDefaultLauncher.value = appsRepo.isDefaultHomeLauncher()
            emitMessage("সিস্টেম তথ্য আপডেট হয়েছে")
        }
    }

    fun refreshDefaultLauncherState() {
        _isDefaultLauncher.value = appsRepo.isDefaultHomeLauncher()
    }

    fun refreshAudioLevels() {
        val am = audioManager ?: return
        runCatching {
            val mMax = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            val mCur = am.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, mMax)
            val rMax = am.getStreamMaxVolume(AudioManager.STREAM_RING).coerceAtLeast(1)
            val rCur = am.getStreamVolume(AudioManager.STREAM_RING).coerceIn(0, rMax)
            _mediaMaxVolume.value = mMax
            _mediaVolume.value = mCur
            if (mCur > 0) lastNonZeroMediaVolume = mCur
            _ringMaxVolume.value = rMax
            _ringVolume.value = rCur
        }
    }

    fun setMediaVolume(level: Int) {
        val am = audioManager ?: return
        val max = _mediaMaxVolume.value.coerceAtLeast(1)
        val target = level.coerceIn(0, max)
        runCatching {
            am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
            _mediaVolume.value = target
            if (target > 0) lastNonZeroMediaVolume = target
        }
    }

    fun setRingVolume(level: Int) {
        val am = audioManager ?: return
        val max = _ringMaxVolume.value.coerceAtLeast(1)
        val target = level.coerceIn(0, max)
        runCatching {
            am.setStreamVolume(AudioManager.STREAM_RING, target, 0)
            _ringVolume.value = target
        }
    }

    fun toggleMediaMute() {
        val current = _mediaVolume.value
        if (current > 0) {
            lastNonZeroMediaVolume = current
            setMediaVolume(0)
        } else {
            setMediaVolume(lastNonZeroMediaVolume.coerceAtLeast(1))
        }
    }

    fun sendMediaKey(keyCode: Int) {
        val am = audioManager ?: return
        val eventTime = SystemClock.uptimeMillis()
        runCatching {
            am.dispatchMediaKeyEvent(KeyEvent(eventTime, eventTime, KeyEvent.ACTION_DOWN, keyCode, 0))
            am.dispatchMediaKeyEvent(KeyEvent(eventTime, eventTime, KeyEvent.ACTION_UP, keyCode, 0))
        }.onFailure {
            emitMessage("মিডিয়া কন্ট্রোল পাঠানো যায়নি")
        }
    }

    fun loadApps() {
        viewModelScope.launch {
            _appsLoading.value = true
            _apps.value = appsRepo.loadLaunchableApps()
            _appsLoading.value = false
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectAppFilter(filter: AppFilter) {
        _appFilter.value = filter
    }

    fun togglePinned(packageName: String) {
        viewModelScope.launch {
            val wasPinned = packageName in settings.value.pinnedPackages
            preferences.togglePinnedPackage(packageName)
            emitMessage(if (wasPinned) "হোম থেকে আনপিন করা হয়েছে" else "হোমে পিন করা হয়েছে")
        }
    }

    fun movePinnedApp(packageName: String, offset: Int) {
        viewModelScope.launch {
            preferences.movePinnedPackage(packageName, offset)
        }
    }

    fun toggleHidden(packageName: String) {
        viewModelScope.launch {
            val wasHidden = packageName in settings.value.hiddenPackages
            preferences.toggleHiddenPackage(packageName)
            emitMessage(if (wasHidden) "অ্যাপটি আবার দেখানো হচ্ছে" else "ড্রয়ার থেকে লুকানো হয়েছে")
        }
    }

    fun clearRecentApps() {
        viewModelScope.launch {
            preferences.clearRecentPackages()
            emitMessage("সাম্প্রতিক তালিকা মুছে ফেলা হয়েছে")
        }
    }

    fun clearHiddenApps() {
        viewModelScope.launch {
            preferences.clearHiddenPackages()
            emitMessage("সব লুকানো অ্যাপ আবার দেখানো হচ্ছে")
        }
    }

    fun exportBackupToUri(uri: Uri) {
        viewModelScope.launch {
            val json = preferences.exportBackupJson(settings.value)
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("Output stream unavailable")
                }
            }
            if (result.isSuccess) {
                emitMessage("ব্যাকআপ সফলভাবে সংরক্ষণ হয়েছে")
            } else {
                emitMessage("ব্যাকআপ সংরক্ষণ করা যায়নি")
            }
        }
    }

    fun importBackupFromUri(uri: Uri) {
        viewModelScope.launch {
            val rawJsonResult = withContext(Dispatchers.IO) {
                runCatching {
                    getApplication<Application>().contentResolver.openInputStream(uri)?.use { stream ->
                        stream.bufferedReader(Charsets.UTF_8).readText()
                    } ?: error("Input stream unavailable")
                }
            }
            val rawJson = rawJsonResult.getOrNull()
            if (rawJson.isNullOrBlank()) {
                emitMessage("ব্যাকআপ ফাইল পড়া যায়নি")
                return@launch
            }
            val restoreResult = preferences.restoreFromBackupJson(rawJson)
            restoreResult
                .onSuccess { summary ->
                    emitMessage(
                        "রিস্টোর সম্পন্ন: ${summary.restoredPinned} পিন ও ${summary.restoredHidden} লুকানো অ্যাপ"
                    )
                }
                .onFailure {
                    emitMessage("ব্যাকআপ ফাইলটি সঠিক JSON ফরম্যাটে নেই")
                }
        }
    }

    fun launchApp(app: AppEntry) {
        val launched = appsRepo.launchApp(app.packageName)
        if (launched) {
            viewModelScope.launch {
                preferences.recordAppLaunch(app.packageName)
            }
        } else {
            emitMessage("${app.label} খোলা যায়নি")
        }
    }

    fun openAppDetails(packageName: String) {
        appsRepo.openAppDetails(packageName)
    }

    fun requestUninstall(packageName: String) {
        appsRepo.requestUninstall(packageName)
    }

    fun openHomeSettings() {
        appsRepo.openHomeSettings()
    }

    fun openSystemAction(action: String) {
        appsRepo.openSystemAction(action)
    }

    fun toggleTorch() {
        val cameraId = torchCameraId
        if (cameraId == null) {
            emitMessage("এই ডিভাইসে ফ্ল্যাশলাইট পাওয়া যায়নি")
            return
        }
        val next = !_torchOn.value
        val cm = getApplication<Application>().getSystemService(Context.CAMERA_SERVICE) as? CameraManager
        val success = runCatching {
            cm?.setTorchMode(cameraId, next)
            true
        }.getOrDefault(false)
        if (success) {
            _torchOn.value = next
        } else {
            emitMessage("টর্চ চালু করা যায়নি")
        }
    }

    private fun detectTorchCamera() {
        val cm = getApplication<Application>().getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            ?: return
        val found = runCatching {
            cm.cameraIdList.firstOrNull { id ->
                val chars = cm.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val facing = chars.get(CameraCharacteristics.LENS_FACING)
                hasFlash && facing == CameraCharacteristics.LENS_FACING_BACK
            }
        }.getOrNull()
        torchCameraId = found
        _torchAvailable.value = found != null
    }

    fun setDarkMode(enabled: Boolean) {
        viewModelScope.launch { preferences.setDarkMode(enabled) }
    }

    fun setAmoledBlack(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setAmoledBlack(enabled)
            emitMessage(if (enabled) "AMOLED খাঁটি কালো থিম চালু" else "সাধারণ ডার্ক থিম চালু")
        }
    }

    fun setKeepScreenOn(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setKeepScreenOn(enabled)
            emitMessage(if (enabled) "ডেস্ক মোড: স্ক্রিন চালু থাকবে" else "অটো স্লিপ চালু হয়েছে")
        }
    }

    fun setUse24HourClock(enabled: Boolean) {
        viewModelScope.launch { preferences.setUse24HourClock(enabled) }
    }

    fun setCompactMode(enabled: Boolean) {
        viewModelScope.launch { preferences.setCompactMode(enabled) }
    }

    fun setGridColumns(columns: Int) {
        viewModelScope.launch { preferences.setGridColumns(columns) }
    }

    fun setDrawerColumns(columns: Int) {
        viewModelScope.launch { preferences.setDrawerColumns(columns) }
    }

    fun setDrawerIconSize(size: AppIconSize) {
        viewModelScope.launch { preferences.setDrawerIconSize(size) }
    }

    fun setAccentPreset(preset: AccentPreset) {
        viewModelScope.launch { preferences.setAccentPreset(preset) }
    }

    fun setPollingRate(rate: PollingRate) {
        viewModelScope.launch {
            preferences.setPollingRate(rate)
            emitMessage("রিফ্রেশ গতি: ${rate.labelBn}")
        }
    }

    fun setAppSortOrder(order: AppSortOrder) {
        viewModelScope.launch {
            preferences.setAppSortOrder(order)
        }
    }

    fun setShowTelemetryGauges(show: Boolean) {
        viewModelScope.launch { preferences.setShowTelemetryGauges(show) }
    }

    fun setShowTrendChart(show: Boolean) {
        viewModelScope.launch { preferences.setShowTrendChart(show) }
    }

    fun setShowQuickTools(show: Boolean) {
        viewModelScope.launch { preferences.setShowQuickTools(show) }
    }

    fun setShowSystemShortcuts(show: Boolean) {
        viewModelScope.launch { preferences.setShowSystemShortcuts(show) }
    }

    fun setShowVolumeMedia(show: Boolean) {
        viewModelScope.launch { preferences.setShowVolumeMedia(show) }
    }

    fun setCustomLabel(packageName: String, label: String?) {
        viewModelScope.launch {
            preferences.setCustomLabel(packageName, label)
            val msg = if (label.isNullOrBlank()) "আসল নাম ফিরিয়ে আনা হয়েছে" else "কাস্টম নাম সংরক্ষণ হয়েছে"
            emitMessage(msg)
        }
    }

    fun setNightDimEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setNightDimEnabled(enabled)
            emitMessage(if (enabled) "নাইট ডিম ফিল্টার চালু" else "নাইট ডিম ফিল্টার বন্ধ")
        }
    }

    fun setNightDimStrength(strength: Float) {
        viewModelScope.launch { preferences.setNightDimStrength(strength) }
    }

    fun setShowQuickNote(show: Boolean) {
        viewModelScope.launch { preferences.setShowQuickNote(show) }
    }

    fun setQuickNoteText(note: String) {
        viewModelScope.launch {
            preferences.setQuickNoteText(note)
            emitMessage(if (note.isBlank()) "নোট মুছে ফেলা হয়েছে" else "নোট সংরক্ষণ হয়েছে")
        }
    }

    fun resetAllSettings() {
        viewModelScope.launch {
            preferences.resetAllSettings()
            emitMessage("সব সেটিংস ডিফল্টে রিসেট হয়েছে")
        }
    }

    fun toggleDrawerGridMode() {
        viewModelScope.launch {
            preferences.setDrawerGridMode(!settings.value.appDrawerGridMode)
        }
    }

    fun buildSystemReport(): String = telemetryRepo.buildShareableReport(_telemetry.value)

    fun refreshShizukuState() {
        shizukuManager.refreshState()
    }

    fun requestShizukuPermission() {
        val error = shizukuManager.requestPermission()
        if (error != null) {
            emitMessage(error)
        }
    }

    fun openShizukuApp() {
        val opened = shizukuManager.openShizukuApp()
        if (!opened) {
            emitMessage("ডিভাইসে Shizuku অ্যাপ পাওয়া যায়নি")
        }
    }

    fun runShizukuCommand(preset: ShizukuCommandPreset) {
        viewModelScope.launch {
            val result = shizukuManager.runReadOnlyCommand(preset)
            if (!result.success && result.errorOutput.isNotBlank()) {
                emitMessage(result.errorOutput.take(80))
            }
        }
    }

    fun clearShizukuOutput() {
        shizukuManager.clearOutput()
    }

    fun scanRootManagers() {
        viewModelScope.launch {
            _rootManagers.value = withContext(Dispatchers.IO) {
                telemetryRepo.scanInstalledRootManagers()
            }
        }
    }

    fun openRootManager(tool: RootManagerTool) {
        val launched = appsRepo.launchApp(tool.packageName)
        if (!launched) {
            emitMessage("${tool.name} খোলা যায়নি")
        }
    }

    fun verifyRootAccess() {
        if (_isCheckingRoot.value) return
        viewModelScope.launch {
            _isCheckingRoot.value = true
            val result = rootAccessChecker.verifyRootAccess()
            _rootCheckResult.value = result
            _isCheckingRoot.value = false
            // Also refresh static telemetry so root indicators stay consistent
            recordTelemetrySnapshot(telemetryRepo.snapshot())
            val message = when (result.status) {
                RootAccessStatus.ROOTED_GRANTED -> "সফলভাবে রুটেড! UID=0 রুট এক্সেস নিশ্চিত"
                RootAccessStatus.SU_FOUND_DENIED -> "SU সনাক্ত হয়েছে, কিন্তু অনুমতি পাওয়া যায়নি"
                RootAccessStatus.NOT_ROOTED -> "এই ডিভাইসে রুট এক্সেস পাওয়া যায়নি"
                else -> "রুট যাচাই সম্পন্ন হয়েছে"
            }
            emitMessage(message)
        }
    }

    fun buildRootCheckReport(): String? {
        val res = _rootCheckResult.value ?: return null
        return rootAccessChecker.buildTextReport(res)
    }

    fun loadSystemAppsForFreezer() {
        if (_freezerState.value.isLoading) return
        viewModelScope.launch {
            _freezerState.value = _freezerState.value.copy(isLoading = true, errorMessage = "")
            val preferRoot = _rootCheckResult.value?.status == RootAccessStatus.ROOTED_GRANTED
            val load = systemAppManagerRepo.loadSystemApps(
                installedApps = _apps.value,
                preferRootGranted = preferRoot
            )
            _freezerState.value = _freezerState.value.copy(
                apps = load.apps,
                isLoading = false,
                activeEngineLabel = load.engineLabel,
                errorMessage = load.note
            )
        }
    }

    fun updateFreezerSearch(query: String) {
        _freezerState.value = _freezerState.value.copy(searchQuery = query)
    }

    fun selectFreezerFilter(filter: SystemAppFilter) {
        _freezerState.value = _freezerState.value.copy(filter = filter)
    }

    fun performBloatAction(app: ManagedSystemApp, action: BloatAction) {
        if (_freezerState.value.isExecuting) return
        viewModelScope.launch {
            _freezerState.value = _freezerState.value.copy(isExecuting = true)
            val preferRoot = _rootCheckResult.value?.status == RootAccessStatus.ROOTED_GRANTED
            val res = systemAppManagerRepo.executeAction(
                packageName = app.packageName,
                action = action,
                preferRootGranted = preferRoot
            )
            val updatedApps = if (res.success) {
                val nextState = when (action) {
                    BloatAction.FREEZE -> SystemAppState.DISABLED
                    BloatAction.UNFREEZE -> SystemAppState.ENABLED
                    BloatAction.UNINSTALL_SAFE -> SystemAppState.UNINSTALLED_FOR_USER
                    BloatAction.RESTORE -> SystemAppState.ENABLED
                }
                _freezerState.value.apps.map { item ->
                    if (item.packageName == app.packageName) item.copy(state = nextState) else item
                }
            } else {
                _freezerState.value.apps
            }
            _freezerState.value = _freezerState.value.copy(
                apps = updatedApps,
                isExecuting = false,
                activeEngineLabel = if (res.success) res.usedEngine else _freezerState.value.activeEngineLabel,
                lastResult = res
            )
            emitMessage(res.messageBn)
            if (res.success) {
                loadApps()
            }
        }
    }

    fun refreshCpuClusters(allowRootFallback: Boolean = true) {
        if (_cpuState.value.isLoading) return
        viewModelScope.launch {
            _cpuState.value = _cpuState.value.copy(isLoading = true, errorMessage = "")
            val res = cpuControlRepo.readClusters(allowRootFallback = allowRootFallback)
            _cpuState.value = _cpuState.value.copy(
                clusters = res.clusters,
                isLoading = false,
                errorMessage = res.errorMessage,
                lastUpdatedMs = System.currentTimeMillis()
            )
        }
    }

    fun applyCpuProfile(profile: CpuProfilePreset) {
        if (_cpuState.value.isApplying) return
        viewModelScope.launch {
            _cpuState.value = _cpuState.value.copy(isApplying = true)
            val res = cpuControlRepo.applyProfile(_cpuState.value.clusters, profile)
            _cpuState.value = _cpuState.value.copy(
                clusters = res.clusters.ifEmpty { _cpuState.value.clusters },
                isApplying = false,
                rootWritable = res.success || _cpuState.value.rootWritable,
                activeProfile = if (res.success) profile else _cpuState.value.activeProfile,
                lastUpdatedMs = System.currentTimeMillis()
            )
            emitMessage(res.messageBn)
        }
    }

    fun applyCpuClusterSettings(
        cluster: CpuClusterInfo,
        governor: String,
        minFreqKhz: Long,
        maxFreqKhz: Long
    ) {
        if (_cpuState.value.isApplying) return
        viewModelScope.launch {
            _cpuState.value = _cpuState.value.copy(isApplying = true)
            val res = cpuControlRepo.applyClusterSettings(cluster, governor, minFreqKhz, maxFreqKhz)
            _cpuState.value = _cpuState.value.copy(
                clusters = res.clusters.ifEmpty { _cpuState.value.clusters },
                isApplying = false,
                rootWritable = res.success || _cpuState.value.rootWritable,
                activeProfile = if (res.success) null else _cpuState.value.activeProfile,
                lastUpdatedMs = System.currentTimeMillis()
            )
            emitMessage(res.messageBn)
        }
    }

    fun resetCpuToDefaults() {
        if (_cpuState.value.isApplying) return
        viewModelScope.launch {
            _cpuState.value = _cpuState.value.copy(isApplying = true)
            val res = cpuControlRepo.resetToHardwareDefaults(_cpuState.value.clusters)
            _cpuState.value = _cpuState.value.copy(
                clusters = res.clusters.ifEmpty { _cpuState.value.clusters },
                isApplying = false,
                activeProfile = if (res.success) CpuProfilePreset.BALANCED else _cpuState.value.activeProfile,
                lastUpdatedMs = System.currentTimeMillis()
            )
            emitMessage(if (res.success) "CPU ডিফল্ট (ব্যালেন্সড) সেটিংস ফিরে এসেছে" else res.messageBn)
        }
    }

    fun refreshBootAnimEnvironment() {
        viewModelScope.launch(Dispatchers.IO) {
            val detected = bootAnimRepo.detectExistingTargets()
            val hasBak = bootAnimRepo.hasBackup()
            val bakPath = bootAnimRepo.getBackupTargetPath()
            val currentTarget = _bootAnimState.value.selectedTargetPath
            val defaultTarget = if (currentTarget in bootAnimRepo.allowedTargetPaths) {
                currentTarget
            } else {
                detected.firstOrNull() ?: "/data/local/bootanimation.zip"
            }
            _bootAnimState.value = _bootAnimState.value.copy(
                detectedPaths = detected,
                selectedTargetPath = defaultTarget,
                hasBackup = hasBak,
                backupTargetPath = bakPath
            )
        }
    }

    fun inspectBootAnimationUri(uri: Uri) {
        if (_bootAnimState.value.isParsing) return
        viewModelScope.launch {
            _bootAnimState.value = _bootAnimState.value.copy(isParsing = true, errorMessage = "")
            val parsed = bootAnimRepo.stageAndInspectZip(uri)
            _bootAnimState.value = _bootAnimState.value.copy(
                selectedSpec = parsed.spec,
                previewFrames = parsed.previewFrames,
                isPreviewPlaying = parsed.previewFrames.size > 1,
                isParsing = false,
                errorMessage = parsed.errorMessage
            )
            if (parsed.spec?.isValid == true) {
                emitMessage("প্রিভিউ প্রস্তুত: ${parsed.spec.width}×${parsed.spec.height} @ ${parsed.spec.fps} FPS")
            } else if (parsed.errorMessage.isNotBlank()) {
                emitMessage(parsed.errorMessage)
            }
        }
    }

    fun toggleBootAnimPreviewPlay() {
        _bootAnimState.value = _bootAnimState.value.copy(
            isPreviewPlaying = !_bootAnimState.value.isPreviewPlaying
        )
    }

    fun selectBootAnimTarget(path: String) {
        if (path in bootAnimRepo.allowedTargetPaths) {
            _bootAnimState.value = _bootAnimState.value.copy(selectedTargetPath = path)
        }
    }

    fun installSelectedBootAnimation() {
        if (_bootAnimState.value.isInstalling) return
        viewModelScope.launch {
            _bootAnimState.value = _bootAnimState.value.copy(isInstalling = true)
            val res = bootAnimRepo.installStagedZip(_bootAnimState.value.selectedTargetPath)
            _bootAnimState.value = _bootAnimState.value.copy(
                isInstalling = false,
                hasBackup = res.hasBackup,
                backupTargetPath = res.backupTargetPath,
                lastStatusMessage = res.messageBn
            )
            emitMessage(res.messageBn)
            refreshBootAnimEnvironment()
        }
    }

    fun restoreBootAnimationBackup() {
        if (_bootAnimState.value.isInstalling) return
        viewModelScope.launch {
            _bootAnimState.value = _bootAnimState.value.copy(isInstalling = true)
            val res = bootAnimRepo.restoreBackup()
            _bootAnimState.value = _bootAnimState.value.copy(
                isInstalling = false,
                hasBackup = res.hasBackup,
                backupTargetPath = res.backupTargetPath,
                lastStatusMessage = res.messageBn
            )
            emitMessage(res.messageBn)
        }
    }

    fun refreshSeLinuxState(allowRootFallback: Boolean = true) {
        if (_seLinuxState.value.isLoading) return
        viewModelScope.launch {
            _seLinuxState.value = _seLinuxState.value.copy(isLoading = true)
            val res = seLinuxRepo.readState(allowRootFallback = allowRootFallback)
            _seLinuxState.value = _seLinuxState.value.copy(
                mode = res.mode,
                policyVersion = res.policyVersion,
                isLoading = false,
                statusNoteBn = res.noteBn,
                lastCheckedMs = System.currentTimeMillis()
            )
        }
    }

    fun setSeLinuxMode(enforcing: Boolean) {
        if (_seLinuxState.value.isApplying) return
        viewModelScope.launch {
            _seLinuxState.value = _seLinuxState.value.copy(isApplying = true)
            val res = seLinuxRepo.setMode(enforcing)
            _seLinuxState.value = _seLinuxState.value.copy(
                mode = res.verifiedMode,
                policyVersion = res.policyVersion.ifBlank { _seLinuxState.value.policyVersion },
                isApplying = false,
                isKernelLocked = res.isKernelLocked,
                statusNoteBn = res.messageBn,
                lastCheckedMs = System.currentTimeMillis()
            )
            emitMessage(res.messageBn)
        }
    }

    fun refreshHostsBlockerState() {
        if (_hostsState.value.isLoading) return
        viewModelScope.launch {
            _hostsState.value = _hostsState.value.copy(isLoading = true)
            val info = hostsBlockerRepo.inspectCurrentHosts()
            _hostsState.value = _hostsState.value.copy(
                isEnabled = info.isEnabled,
                activeBlockedCount = info.activeBlockedCount,
                fileSizeBytes = info.fileSizeBytes,
                targetPath = info.targetPath,
                hasBackup = info.hasBackup,
                cachedRemoteCount = info.cachedRemoteCount,
                remoteUpdatedAtMs = info.remoteUpdatedAtMs,
                customBlockDomains = info.customBlockDomains,
                whitelistDomains = info.whitelistDomains,
                isLoading = false,
                statusNoteBn = info.noteBn
            )
        }
    }

    fun selectHostsSource(source: HostsBlocklistSource) {
        _hostsState.value = _hostsState.value.copy(selectedSource = source)
    }

    fun updateRemoteHostsList() {
        if (_hostsState.value.isUpdatingRemote) return
        viewModelScope.launch {
            _hostsState.value = _hostsState.value.copy(isUpdatingRemote = true)
            val res = hostsBlockerRepo.fetchRemoteBlocklist(HostsBlocklistSource.STEVEN_BLACK)
            _hostsState.value = _hostsState.value.copy(
                isUpdatingRemote = false,
                cachedRemoteCount = res.domainCount,
                remoteUpdatedAtMs = res.updatedAtMs,
                selectedSource = if (res.success) HostsBlocklistSource.STEVEN_BLACK else _hostsState.value.selectedSource,
                statusNoteBn = res.messageBn
            )
            emitMessage(res.messageBn)
        }
    }

    fun applyHostsBlocklist() {
        if (_hostsState.value.isApplying) return
        viewModelScope.launch {
            _hostsState.value = _hostsState.value.copy(isApplying = true)
            val res = hostsBlockerRepo.applyBlocklist(_hostsState.value.selectedSource)
            _hostsState.value = _hostsState.value.copy(
                isApplying = false,
                isEnabled = res.inspect.isEnabled,
                activeBlockedCount = res.inspect.activeBlockedCount,
                fileSizeBytes = res.inspect.fileSizeBytes,
                targetPath = res.inspect.targetPath,
                hasBackup = res.inspect.hasBackup,
                cachedRemoteCount = res.inspect.cachedRemoteCount,
                remoteUpdatedAtMs = res.inspect.remoteUpdatedAtMs,
                customBlockDomains = res.inspect.customBlockDomains,
                whitelistDomains = res.inspect.whitelistDomains,
                statusNoteBn = res.messageBn
            )
            emitMessage(res.messageBn)
        }
    }

    fun disableAndRestoreHosts() {
        if (_hostsState.value.isApplying) return
        viewModelScope.launch {
            _hostsState.value = _hostsState.value.copy(isApplying = true)
            val res = hostsBlockerRepo.disableAndRestoreHosts()
            _hostsState.value = _hostsState.value.copy(
                isApplying = false,
                isEnabled = res.inspect.isEnabled,
                activeBlockedCount = res.inspect.activeBlockedCount,
                fileSizeBytes = res.inspect.fileSizeBytes,
                targetPath = res.inspect.targetPath,
                hasBackup = res.inspect.hasBackup,
                statusNoteBn = res.messageBn
            )
            emitMessage(res.messageBn)
        }
    }

    fun addCustomBlockDomain(domain: String) {
        viewModelScope.launch {
            hostsBlockerRepo.addCustomBlockDomain(domain)
                .onSuccess { list ->
                    _hostsState.value = _hostsState.value.copy(customBlockDomains = list)
                    emitMessage("ব্লক লিস্টে যোগ হয়েছে — কার্যকর করতে প্রয়োগ করুন")
                }
                .onFailure { err -> emitMessage(err.message ?: "অবৈধ ডোমেইন") }
        }
    }

    fun removeCustomBlockDomain(domain: String) {
        viewModelScope.launch {
            val list = hostsBlockerRepo.removeCustomBlockDomain(domain)
            _hostsState.value = _hostsState.value.copy(customBlockDomains = list)
        }
    }

    fun addWhitelistDomain(domain: String) {
        viewModelScope.launch {
            hostsBlockerRepo.addWhitelistDomain(domain)
                .onSuccess { list ->
                    _hostsState.value = _hostsState.value.copy(whitelistDomains = list)
                    emitMessage("হোয়াইটলিস্টে যোগ হয়েছে — কার্যকর করতে প্রয়োগ করুন")
                }
                .onFailure { err -> emitMessage(err.message ?: "অবৈধ ডোমেইন") }
        }
    }

    fun removeWhitelistDomain(domain: String) {
        viewModelScope.launch {
            val list = hostsBlockerRepo.removeWhitelistDomain(domain)
            _hostsState.value = _hostsState.value.copy(whitelistDomains = list)
        }
    }

    fun refreshKernelTweaks(allowRootFallback: Boolean = true) {
        if (_kernelState.value.isLoading) return
        viewModelScope.launch {
            _kernelState.value = _kernelState.value.copy(isLoading = true, errorMessage = "")
            val res = kernelTweakRepo.readState(allowRootFallback = allowRootFallback)
            _kernelState.value = _kernelState.value.copy(
                blockDevices = res.blockDevices,
                lmk = res.lmk,
                isLoading = false,
                errorMessage = res.errorMessage,
                lastUpdatedMs = System.currentTimeMillis()
            )
        }
    }

    fun applyKernelPreset(preset: KernelProfilePreset) {
        if (_kernelState.value.isApplying) return
        viewModelScope.launch {
            _kernelState.value = _kernelState.value.copy(isApplying = true)
            val res = kernelTweakRepo.applyProfile(
                devices = _kernelState.value.blockDevices,
                lmk = _kernelState.value.lmk,
                preset = preset
            )
            val read = res.readResult
            _kernelState.value = _kernelState.value.copy(
                blockDevices = read?.blockDevices ?: _kernelState.value.blockDevices,
                lmk = read?.lmk ?: _kernelState.value.lmk,
                activePreset = if (res.success) preset else _kernelState.value.activePreset,
                isApplying = false,
                statusNoteBn = res.messageBn,
                lastUpdatedMs = System.currentTimeMillis()
            )
            emitMessage(res.messageBn)
        }
    }

    fun applyBlockDeviceIo(device: BlockDeviceIoInfo, scheduler: String, readAheadKb: Int) {
        if (_kernelState.value.isApplying) return
        viewModelScope.launch {
            _kernelState.value = _kernelState.value.copy(isApplying = true)
            val res = kernelTweakRepo.applyBlockDeviceIo(device, scheduler, readAheadKb)
            val read = res.readResult
            _kernelState.value = _kernelState.value.copy(
                blockDevices = read?.blockDevices ?: _kernelState.value.blockDevices,
                lmk = read?.lmk ?: _kernelState.value.lmk,
                activePreset = if (res.success) null else _kernelState.value.activePreset,
                isApplying = false,
                statusNoteBn = res.messageBn,
                lastUpdatedMs = System.currentTimeMillis()
            )
            emitMessage(res.messageBn)
        }
    }

    fun applyLmkAggressiveness(level: LmkAggressiveness) {
        if (_kernelState.value.isApplying) return
        viewModelScope.launch {
            _kernelState.value = _kernelState.value.copy(isApplying = true)
            val res = kernelTweakRepo.applyLmkMinFree(level.pages6)
            val read = res.readResult
            _kernelState.value = _kernelState.value.copy(
                blockDevices = read?.blockDevices ?: _kernelState.value.blockDevices,
                lmk = read?.lmk ?: _kernelState.value.lmk,
                isApplying = false,
                statusNoteBn = res.messageBn,
                lastUpdatedMs = System.currentTimeMillis()
            )
            emitMessage(res.messageBn)
        }
    }

    fun applyVmMemoryTunables(swappiness: Int, vfsCachePressure: Int) {
        if (_kernelState.value.isApplying) return
        viewModelScope.launch {
            _kernelState.value = _kernelState.value.copy(isApplying = true)
            val res = kernelTweakRepo.applyVmMemoryTunables(swappiness, vfsCachePressure)
            val read = res.readResult
            _kernelState.value = _kernelState.value.copy(
                blockDevices = read?.blockDevices ?: _kernelState.value.blockDevices,
                lmk = read?.lmk ?: _kernelState.value.lmk,
                isApplying = false,
                statusNoteBn = res.messageBn,
                lastUpdatedMs = System.currentTimeMillis()
            )
            emitMessage(res.messageBn)
        }
    }

    fun refreshPowerSaveState() {
        _powerRamState.value = _powerRamState.value.copy(
            isSystemPowerSaveOn = ramCleanerRepo.isSystemPowerSaveMode()
        )
    }

    fun cleanBackgroundRam() {
        if (_powerRamState.value.isCleaningRam) return
        viewModelScope.launch {
            _powerRamState.value = _powerRamState.value.copy(isCleaningRam = true)
            val protectedSet = settings.value.pinnedPackages.toSet()
            val result = ramCleanerRepo.cleanBackgroundMemory(
                installedApps = _apps.value,
                protectedPackages = protectedSet
            )
            recordTelemetrySnapshot(telemetryRepo.snapshot())
            _powerRamState.value = _powerRamState.value.copy(
                isCleaningRam = false,
                lastCleanResult = result
            )
            emitMessage(result.summaryBn)
        }
    }

    fun setUltraBatterySaver(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setUltraBatterySaver(enabled)
            emitMessage(
                if (enabled) "আল্ট্রা ব্যাটারি সেভার চালু হয়েছে"
                else "সাধারণ মোডে ফিরে এসেছে"
            )
        }
    }

    fun setShowPowerRamCard(show: Boolean) {
        viewModelScope.launch { preferences.setShowPowerRamCard(show) }
    }

    fun toggleSystemBatterySaver() {
        if (shizukuManager.state.value.status == ShizukuStatus.READY) {
            viewModelScope.launch {
                val target = !ramCleanerRepo.isSystemPowerSaveMode()
                val res = shizukuManager.setSystemLowPowerMode(target)
                delay(250L)
                refreshPowerSaveState()
                if (res.success) {
                    emitMessage(
                        if (target) "সিস্টেম ব্যাটারি সেভার চালু হয়েছে"
                        else "সিস্টেম ব্যাটারি সেভার বন্ধ হয়েছে"
                    )
                } else {
                    emitMessage("ব্যাটারি সেভার পরিবর্তন করা যায়নি; সেটিংস থেকে পরিবর্তন করুন")
                }
            }
        } else {
            appsRepo.openSystemAction(android.provider.Settings.ACTION_BATTERY_SAVER_SETTINGS)
        }
    }

    fun setRootBridgeEnabled(enabled: Boolean) {
        RootBridgeStore.setBridgeEnabled(getApplication(), enabled)
        emitMessage(
            if (enabled) "RootDesk API ব্রিজ চালু হয়েছে"
            else "RootDesk API ব্রিজ বন্ধ করা হয়েছে"
        )
    }

    fun authorizeBridgeApp(
        packageName: String,
        label: String,
        status: AppAuthStatus,
        scopes: Set<BridgeScope>
    ) {
        RootBridgeStore.authorizeApp(getApplication(), packageName, label, status, scopes)
        emitMessage(
            when (status) {
                AppAuthStatus.ALLOWED -> "$label অনুমোদিত হয়েছে"
                AppAuthStatus.DENIED -> "$label প্রত্যাখ্যান করা হয়েছে"
                AppAuthStatus.PENDING -> "$label অপেক্ষমাণ তালিকায় রাখা হয়েছে"
            }
        )
    }

    fun toggleBridgeAppScope(packageName: String, scope: BridgeScope) {
        RootBridgeStore.toggleAppScope(getApplication(), packageName, scope)
    }

    fun removeBridgeApp(packageName: String) {
        RootBridgeStore.removeApp(getApplication(), packageName)
        emitMessage("অ্যাপটি ব্রিজ তালিকা থেকে সরানো হয়েছে")
    }

    fun revokeAllBridgeAccess() {
        RootBridgeStore.revokeAllAndDisable(getApplication())
        emitMessage("সব অ্যাপের অনুমতি বাতিল ও API ব্রিজ বন্ধ করা হয়েছে")
    }

    fun clearBridgeAuditLog() {
        RootBridgeStore.clearAuditLog(getApplication())
        emitMessage("API ব্রিজ অডিট লগ পরিষ্কার করা হয়েছে")
    }

    fun refreshSimCallState() {
        val currentNote = _simCallState.value.lastStatusNoteBn
        _simCallState.value = simCallRepo.readSnapshot().copy(lastStatusNoteBn = currentNote)
    }

    fun setSimCallBoostEnabled(enabled: Boolean) {
        val mode = _simCallState.value.performanceMode
        val updated = simCallRepo.applyCallPerformance(enabled = enabled, mode = mode)
        _simCallState.value = updated
        emitMessage(updated.lastStatusNoteBn)
    }

    fun selectSimCallPerformanceMode(mode: CallPerformanceMode) {
        val updated = simCallRepo.applyCallPerformance(enabled = true, mode = mode)
        _simCallState.value = updated
        emitMessage(updated.lastStatusNoteBn)
    }

    fun onPhonePermissionResult(granted: Boolean) {
        refreshSimCallState()
        emitMessage(
            if (granted) "SIM ও কল স্ট্যাটাস API অনুমতি চালু হয়েছে"
            else "অনুমতি প্রত্যাখ্যান করা হয়েছে — শুধু অডিও কল মোড দেখানো হবে"
        )
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    private fun emitMessage(message: String) {
        _statusMessage.value = message
    }
}
