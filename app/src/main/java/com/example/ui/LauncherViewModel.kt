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
import com.example.data.DeviceTelemetryRepository
import com.example.data.InstalledAppsRepository
import com.example.data.LauncherPreferences
import com.example.data.ShizukuManager
import com.example.model.AccentPreset
import com.example.model.AppEntry
import com.example.model.AppFilter
import com.example.model.AppIconSize
import com.example.model.AppSortOrder
import com.example.model.DeviceTelemetry
import com.example.model.LauncherSettingsState
import com.example.model.PollingRate
import com.example.model.ShizukuCommandPreset
import com.example.model.ShizukuState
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
    private val audioManager = application.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    val shizukuState: StateFlow<ShizukuState> = shizukuManager.state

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

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    private fun emitMessage(message: String) {
        _statusMessage.value = message
    }
}
