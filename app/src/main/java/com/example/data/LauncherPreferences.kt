package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AccentPreset
import com.example.model.AppIconSize
import com.example.model.AppSortOrder
import com.example.model.LauncherSettingsState
import com.example.model.PollingRate
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.launcherDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "rootdesk_preferences"
)

class LauncherPreferences(private val context: Context) {

    private object Keys {
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val AMOLED_BLACK = booleanPreferencesKey("amoled_black")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val USE_24H_CLOCK = booleanPreferencesKey("use_24h_clock")
        val COMPACT_MODE = booleanPreferencesKey("compact_mode")
        val GRID_COLUMNS = intPreferencesKey("grid_columns")
        val DRAWER_COLUMNS = intPreferencesKey("drawer_columns")
        val DRAWER_ICON_SIZE = stringPreferencesKey("drawer_icon_size")
        val ACCENT_PRESET = stringPreferencesKey("accent_preset")
        val POLLING_RATE = stringPreferencesKey("polling_rate")
        val APP_SORT_ORDER = stringPreferencesKey("app_sort_order")
        val SHOW_TELEMETRY_GAUGES = booleanPreferencesKey("show_telemetry_gauges")
        val SHOW_TREND_CHART = booleanPreferencesKey("show_trend_chart")
        val SHOW_QUICK_TOOLS = booleanPreferencesKey("show_quick_tools")
        val SHOW_SYSTEM_SHORTCUTS = booleanPreferencesKey("show_system_shortcuts")
        val SHOW_POWER_RAM_CARD = booleanPreferencesKey("show_power_ram_card")
        val SHOW_VOLUME_MEDIA = booleanPreferencesKey("show_volume_media")
        val SHOW_QUICK_NOTE = booleanPreferencesKey("show_quick_note")
        val QUICK_NOTE_TEXT = stringPreferencesKey("quick_note_text")
        val PINNED_PACKAGES_LEGACY = stringSetPreferencesKey("pinned_packages")
        val PINNED_ORDER = stringPreferencesKey("pinned_order")
        val HIDDEN_PACKAGES = stringSetPreferencesKey("hidden_packages")
        val RECENT_PACKAGES = stringPreferencesKey("recent_packages")
        val LAUNCH_COUNTS = stringPreferencesKey("launch_counts")
        val CUSTOM_LABELS = stringPreferencesKey("custom_labels")
        val NIGHT_DIM_ENABLED = booleanPreferencesKey("night_dim_enabled")
        val NIGHT_DIM_STRENGTH = floatPreferencesKey("night_dim_strength")
        val ULTRA_BATTERY_SAVER = booleanPreferencesKey("ultra_battery_saver")
        val DRAWER_GRID_MODE = booleanPreferencesKey("drawer_grid_mode")
    }

    val settingsFlow: Flow<LauncherSettingsState> = context.launcherDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val accentKey = prefs[Keys.ACCENT_PRESET] ?: AccentPreset.EMERALD.key
            val preset = AccentPreset.entries.firstOrNull { it.key == accentKey }
                ?: AccentPreset.EMERALD
            val pollingKey = prefs[Keys.POLLING_RATE] ?: PollingRate.NORMAL.key
            val pollingRate = PollingRate.entries.firstOrNull { it.key == pollingKey }
                ?: PollingRate.NORMAL
            val sortKey = prefs[Keys.APP_SORT_ORDER] ?: AppSortOrder.NAME.key
            val sortOrder = AppSortOrder.entries.firstOrNull { it.key == sortKey }
                ?: AppSortOrder.NAME
            val columns = (prefs[Keys.GRID_COLUMNS] ?: 4).coerceIn(3, 5)
            val drawerCols = (prefs[Keys.DRAWER_COLUMNS] ?: columns).coerceIn(3, 5)
            val iconSizeKey = prefs[Keys.DRAWER_ICON_SIZE] ?: AppIconSize.MEDIUM.key
            val iconSize = AppIconSize.entries.firstOrNull { it.key == iconSizeKey }
                ?: AppIconSize.MEDIUM
            val orderedPinned = parsePinnedOrder(prefs)
            val recentList = prefs[Keys.RECENT_PACKAGES]
                ?.split(',')
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?: emptyList()
            val counts = parseLaunchCounts(prefs[Keys.LAUNCH_COUNTS])
            val customLabels = parseStringMap(prefs[Keys.CUSTOM_LABELS])

            LauncherSettingsState(
                darkMode = prefs[Keys.DARK_MODE] ?: true,
                amoledBlack = prefs[Keys.AMOLED_BLACK] ?: false,
                keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: false,
                use24HourClock = prefs[Keys.USE_24H_CLOCK] ?: false,
                compactMode = prefs[Keys.COMPACT_MODE] ?: false,
                gridColumns = columns,
                drawerColumns = drawerCols,
                drawerIconSize = iconSize,
                accentPreset = preset,
                pollingRate = pollingRate,
                appSortOrder = sortOrder,
                showTelemetryGauges = prefs[Keys.SHOW_TELEMETRY_GAUGES] ?: true,
                showTrendChart = prefs[Keys.SHOW_TREND_CHART] ?: true,
                showQuickTools = prefs[Keys.SHOW_QUICK_TOOLS] ?: true,
                showSystemShortcuts = prefs[Keys.SHOW_SYSTEM_SHORTCUTS] ?: true,
                showPowerRamCard = prefs[Keys.SHOW_POWER_RAM_CARD] ?: true,
                showVolumeMedia = prefs[Keys.SHOW_VOLUME_MEDIA] ?: true,
                showQuickNote = prefs[Keys.SHOW_QUICK_NOTE] ?: true,
                quickNoteText = prefs[Keys.QUICK_NOTE_TEXT].orEmpty(),
                pinnedPackages = orderedPinned,
                hiddenPackages = prefs[Keys.HIDDEN_PACKAGES] ?: emptySet(),
                recentPackages = recentList,
                launchCounts = counts,
                customLabels = customLabels,
                nightDimEnabled = prefs[Keys.NIGHT_DIM_ENABLED] ?: false,
                nightDimStrength = (prefs[Keys.NIGHT_DIM_STRENGTH] ?: 0.34f).coerceIn(0.15f, 0.60f),
                ultraBatterySaver = prefs[Keys.ULTRA_BATTERY_SAVER] ?: false,
                appDrawerGridMode = prefs[Keys.DRAWER_GRID_MODE] ?: true
            )
        }

    private fun parsePinnedOrder(prefs: Preferences): List<String> {
        val rawOrder = prefs[Keys.PINNED_ORDER]
        if (rawOrder != null) {
            return rawOrder.split(',')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
        }
        return prefs[Keys.PINNED_PACKAGES_LEGACY]?.toList().orEmpty()
    }

    private fun parseLaunchCounts(raw: String?): Map<String, Int> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val json = JSONObject(raw)
            val map = mutableMapOf<String, Int>()
            val keys = json.keys()
            while (keys.hasNext()) {
                val pkg = keys.next()
                val value = json.optInt(pkg, 0)
                if (value > 0) map[pkg] = value
            }
            map
        }.getOrDefault(emptyMap())
    }

    private fun parseStringMap(raw: String?): Map<String, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val json = JSONObject(raw)
            val map = mutableMapOf<String, String>()
            val keys = json.keys()
            while (keys.hasNext()) {
                val pkg = keys.next()
                val value = json.optString(pkg).trim()
                if (value.isNotEmpty()) map[pkg] = value
            }
            map
        }.getOrDefault(emptyMap())
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.launcherDataStore.edit { it[Keys.DARK_MODE] = enabled }
    }

    suspend fun setAmoledBlack(enabled: Boolean) {
        context.launcherDataStore.edit { it[Keys.AMOLED_BLACK] = enabled }
    }

    suspend fun setKeepScreenOn(enabled: Boolean) {
        context.launcherDataStore.edit { it[Keys.KEEP_SCREEN_ON] = enabled }
    }

    suspend fun setUse24HourClock(enabled: Boolean) {
        context.launcherDataStore.edit { it[Keys.USE_24H_CLOCK] = enabled }
    }

    suspend fun setCompactMode(enabled: Boolean) {
        context.launcherDataStore.edit { it[Keys.COMPACT_MODE] = enabled }
    }

    suspend fun setGridColumns(columns: Int) {
        context.launcherDataStore.edit { it[Keys.GRID_COLUMNS] = columns.coerceIn(3, 5) }
    }

    suspend fun setDrawerColumns(columns: Int) {
        context.launcherDataStore.edit { it[Keys.DRAWER_COLUMNS] = columns.coerceIn(3, 5) }
    }

    suspend fun setDrawerIconSize(size: AppIconSize) {
        context.launcherDataStore.edit { it[Keys.DRAWER_ICON_SIZE] = size.key }
    }

    suspend fun setAccentPreset(preset: AccentPreset) {
        context.launcherDataStore.edit { it[Keys.ACCENT_PRESET] = preset.key }
    }

    suspend fun setPollingRate(rate: PollingRate) {
        context.launcherDataStore.edit { it[Keys.POLLING_RATE] = rate.key }
    }

    suspend fun setAppSortOrder(order: AppSortOrder) {
        context.launcherDataStore.edit { it[Keys.APP_SORT_ORDER] = order.key }
    }

    suspend fun setShowTelemetryGauges(show: Boolean) {
        context.launcherDataStore.edit { it[Keys.SHOW_TELEMETRY_GAUGES] = show }
    }

    suspend fun setShowTrendChart(show: Boolean) {
        context.launcherDataStore.edit { it[Keys.SHOW_TREND_CHART] = show }
    }

    suspend fun setShowQuickTools(show: Boolean) {
        context.launcherDataStore.edit { it[Keys.SHOW_QUICK_TOOLS] = show }
    }

    suspend fun setShowSystemShortcuts(show: Boolean) {
        context.launcherDataStore.edit { it[Keys.SHOW_SYSTEM_SHORTCUTS] = show }
    }

    suspend fun setShowPowerRamCard(show: Boolean) {
        context.launcherDataStore.edit { it[Keys.SHOW_POWER_RAM_CARD] = show }
    }

    suspend fun setUltraBatterySaver(enabled: Boolean) {
        context.launcherDataStore.edit { prefs ->
            prefs[Keys.ULTRA_BATTERY_SAVER] = enabled
            if (enabled) {
                prefs[Keys.AMOLED_BLACK] = true
                prefs[Keys.DARK_MODE] = true
                prefs[Keys.KEEP_SCREEN_ON] = false
                prefs[Keys.POLLING_RATE] = PollingRate.SAVER.key
                prefs[Keys.SHOW_TREND_CHART] = false
            } else {
                prefs[Keys.POLLING_RATE] = PollingRate.NORMAL.key
                prefs[Keys.SHOW_TREND_CHART] = true
            }
        }
    }

    suspend fun setShowVolumeMedia(show: Boolean) {
        context.launcherDataStore.edit { it[Keys.SHOW_VOLUME_MEDIA] = show }
    }

    suspend fun setDrawerGridMode(gridMode: Boolean) {
        context.launcherDataStore.edit { it[Keys.DRAWER_GRID_MODE] = gridMode }
    }

    suspend fun togglePinnedPackage(packageName: String) {
        context.launcherDataStore.edit { prefs ->
            val current = parsePinnedOrder(prefs).toMutableList()
            if (packageName in current) {
                current.remove(packageName)
            } else {
                current.add(packageName)
            }
            prefs[Keys.PINNED_ORDER] = current.joinToString(",")
            prefs[Keys.PINNED_PACKAGES_LEGACY] = current.toSet()
        }
    }

    suspend fun movePinnedPackage(packageName: String, offset: Int) {
        context.launcherDataStore.edit { prefs ->
            val current = parsePinnedOrder(prefs).toMutableList()
            val index = current.indexOf(packageName)
            if (index == -1) return@edit
            val target = (index + offset).coerceIn(0, current.lastIndex)
            if (target == index) return@edit
            val item = current.removeAt(index)
            current.add(target, item)
            prefs[Keys.PINNED_ORDER] = current.joinToString(",")
            prefs[Keys.PINNED_PACKAGES_LEGACY] = current.toSet()
        }
    }

    suspend fun toggleHiddenPackage(packageName: String) {
        context.launcherDataStore.edit { prefs ->
            val hidden = (prefs[Keys.HIDDEN_PACKAGES] ?: emptySet()).toMutableSet()
            val added = hidden.add(packageName)
            if (!added) {
                hidden.remove(packageName)
            } else {
                val pinned = parsePinnedOrder(prefs).toMutableList()
                if (pinned.remove(packageName)) {
                    prefs[Keys.PINNED_ORDER] = pinned.joinToString(",")
                    prefs[Keys.PINNED_PACKAGES_LEGACY] = pinned.toSet()
                }
            }
            prefs[Keys.HIDDEN_PACKAGES] = hidden
        }
    }

    suspend fun recordAppLaunch(packageName: String, maxRecentItems: Int = 8) {
        context.launcherDataStore.edit { prefs ->
            val current = prefs[Keys.RECENT_PACKAGES]
                ?.split(',')
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() && it != packageName }
                ?: emptyList()
            val updated = (listOf(packageName) + current).take(maxRecentItems)
            prefs[Keys.RECENT_PACKAGES] = updated.joinToString(",")

            val counts = parseLaunchCounts(prefs[Keys.LAUNCH_COUNTS]).toMutableMap()
            counts[packageName] = (counts[packageName] ?: 0) + 1
            val json = JSONObject()
            counts.forEach { (k, v) -> json.put(k, v) }
            prefs[Keys.LAUNCH_COUNTS] = json.toString()
        }
    }

    suspend fun setCustomLabel(packageName: String, label: String?) {
        context.launcherDataStore.edit { prefs ->
            val current = parseStringMap(prefs[Keys.CUSTOM_LABELS]).toMutableMap()
            val cleaned = label?.trim().orEmpty()
            if (cleaned.isEmpty()) {
                current.remove(packageName)
            } else {
                current[packageName] = cleaned.take(24)
            }
            val json = JSONObject()
            current.forEach { (k, v) -> json.put(k, v) }
            prefs[Keys.CUSTOM_LABELS] = json.toString()
        }
    }

    suspend fun setNightDimEnabled(enabled: Boolean) {
        context.launcherDataStore.edit { it[Keys.NIGHT_DIM_ENABLED] = enabled }
    }

    suspend fun setNightDimStrength(strength: Float) {
        context.launcherDataStore.edit {
            it[Keys.NIGHT_DIM_STRENGTH] = strength.coerceIn(0.15f, 0.60f)
        }
    }

    suspend fun setShowQuickNote(show: Boolean) {
        context.launcherDataStore.edit { it[Keys.SHOW_QUICK_NOTE] = show }
    }

    suspend fun setQuickNoteText(note: String) {
        context.launcherDataStore.edit { it[Keys.QUICK_NOTE_TEXT] = note.trim().take(280) }
    }

    suspend fun resetAllSettings() {
        context.launcherDataStore.edit { it.clear() }
    }

    suspend fun clearRecentPackages() {
        context.launcherDataStore.edit { it.remove(Keys.RECENT_PACKAGES) }
    }

    suspend fun clearHiddenPackages() {
        context.launcherDataStore.edit { it.remove(Keys.HIDDEN_PACKAGES) }
    }

    fun exportBackupJson(state: LauncherSettingsState): String {
        val customLabelsObj = JSONObject()
        state.customLabels.forEach { (k, v) -> customLabelsObj.put(k, v) }
        val json = JSONObject().apply {
            put("app", "RootDesk")
            put("version", 6)
            put("exportedAt", System.currentTimeMillis())
            put("pinnedPackages", JSONArray(state.pinnedPackages))
            put("hiddenPackages", JSONArray(state.hiddenPackages.toList()))
            put("customLabels", customLabelsObj)
            put("quickNoteText", state.quickNoteText)
            put("showQuickNote", state.showQuickNote)
            put("darkMode", state.darkMode)
            put("amoledBlack", state.amoledBlack)
            put("ultraBatterySaver", state.ultraBatterySaver)
            put("keepScreenOn", state.keepScreenOn)
            put("nightDimEnabled", state.nightDimEnabled)
            put("nightDimStrength", state.nightDimStrength.toDouble())
            put("use24HourClock", state.use24HourClock)
            put("compactMode", state.compactMode)
            put("gridColumns", state.gridColumns)
            put("drawerColumns", state.drawerColumns)
            put("drawerIconSize", state.drawerIconSize.key)
            put("accentPreset", state.accentPreset.key)
            put("pollingRate", state.pollingRate.key)
            put("appSortOrder", state.appSortOrder.key)
            put("showTelemetryGauges", state.showTelemetryGauges)
            put("showTrendChart", state.showTrendChart)
            put("showQuickTools", state.showQuickTools)
            put("showSystemShortcuts", state.showSystemShortcuts)
            put("showPowerRamCard", state.showPowerRamCard)
            put("showVolumeMedia", state.showVolumeMedia)
            put("appDrawerGridMode", state.appDrawerGridMode)
        }
        return json.toString(2)
    }

    suspend fun restoreFromBackupJson(rawJson: String): Result<BackupRestoreSummary> = runCatching {
        val json = JSONObject(rawJson)
        val pinnedList = mutableListOf<String>()
        val pinnedArr = json.optJSONArray("pinnedPackages")
        if (pinnedArr != null) {
            for (i in 0 until pinnedArr.length()) {
                val pkg = pinnedArr.optString(i).trim()
                if (pkg.isNotEmpty() && pkg !in pinnedList) pinnedList.add(pkg)
            }
        }
        val hiddenSet = mutableSetOf<String>()
        val hiddenArr = json.optJSONArray("hiddenPackages")
        if (hiddenArr != null) {
            for (i in 0 until hiddenArr.length()) {
                val pkg = hiddenArr.optString(i).trim()
                if (pkg.isNotEmpty()) hiddenSet.add(pkg)
            }
        }
        pinnedList.removeAll { it in hiddenSet }

        context.launcherDataStore.edit { prefs ->
            prefs[Keys.PINNED_ORDER] = pinnedList.joinToString(",")
            prefs[Keys.PINNED_PACKAGES_LEGACY] = pinnedList.toSet()
            prefs[Keys.HIDDEN_PACKAGES] = hiddenSet
            if (json.has("darkMode")) prefs[Keys.DARK_MODE] = json.optBoolean("darkMode", true)
            if (json.has("amoledBlack")) prefs[Keys.AMOLED_BLACK] = json.optBoolean("amoledBlack", false)
            if (json.has("keepScreenOn")) prefs[Keys.KEEP_SCREEN_ON] = json.optBoolean("keepScreenOn", false)
            if (json.has("nightDimEnabled")) {
                prefs[Keys.NIGHT_DIM_ENABLED] = json.optBoolean("nightDimEnabled", false)
            }
            if (json.has("nightDimStrength")) {
                prefs[Keys.NIGHT_DIM_STRENGTH] = json.optDouble("nightDimStrength", 0.34).toFloat().coerceIn(0.15f, 0.60f)
            }
            val labelsObj = json.optJSONObject("customLabels")
            if (labelsObj != null) {
                val valid = JSONObject()
                val keys = labelsObj.keys()
                while (keys.hasNext()) {
                    val pkg = keys.next()
                    val v = labelsObj.optString(pkg).trim()
                    if (v.isNotEmpty()) valid.put(pkg, v.take(24))
                }
                prefs[Keys.CUSTOM_LABELS] = valid.toString()
            }
            if (json.has("use24HourClock")) prefs[Keys.USE_24H_CLOCK] = json.optBoolean("use24HourClock", false)
            if (json.has("compactMode")) prefs[Keys.COMPACT_MODE] = json.optBoolean("compactMode", false)
            if (json.has("gridColumns")) {
                prefs[Keys.GRID_COLUMNS] = json.optInt("gridColumns", 4).coerceIn(3, 5)
            }
            if (json.has("drawerColumns")) {
                prefs[Keys.DRAWER_COLUMNS] = json.optInt("drawerColumns", 4).coerceIn(3, 5)
            }
            if (json.has("drawerIconSize")) {
                val iconKey = json.optString("drawerIconSize", AppIconSize.MEDIUM.key)
                prefs[Keys.DRAWER_ICON_SIZE] = (AppIconSize.entries.firstOrNull { it.key == iconKey }
                    ?: AppIconSize.MEDIUM).key
            }
            if (json.has("accentPreset")) {
                val accentKey = json.optString("accentPreset", AccentPreset.EMERALD.key)
                prefs[Keys.ACCENT_PRESET] = (AccentPreset.entries.firstOrNull { it.key == accentKey }
                    ?: AccentPreset.EMERALD).key
            }
            if (json.has("pollingRate")) {
                val rateKey = json.optString("pollingRate", PollingRate.NORMAL.key)
                prefs[Keys.POLLING_RATE] = (PollingRate.entries.firstOrNull { it.key == rateKey }
                    ?: PollingRate.NORMAL).key
            }
            if (json.has("appSortOrder")) {
                val sortKey = json.optString("appSortOrder", AppSortOrder.NAME.key)
                prefs[Keys.APP_SORT_ORDER] = (AppSortOrder.entries.firstOrNull { it.key == sortKey }
                    ?: AppSortOrder.NAME).key
            }
            if (json.has("showTelemetryGauges")) {
                prefs[Keys.SHOW_TELEMETRY_GAUGES] = json.optBoolean("showTelemetryGauges", true)
            }
            if (json.has("showTrendChart")) {
                prefs[Keys.SHOW_TREND_CHART] = json.optBoolean("showTrendChart", true)
            }
            if (json.has("showQuickTools")) {
                prefs[Keys.SHOW_QUICK_TOOLS] = json.optBoolean("showQuickTools", true)
            }
            if (json.has("showSystemShortcuts")) {
                prefs[Keys.SHOW_SYSTEM_SHORTCUTS] = json.optBoolean("showSystemShortcuts", true)
            }
            if (json.has("showPowerRamCard")) {
                prefs[Keys.SHOW_POWER_RAM_CARD] = json.optBoolean("showPowerRamCard", true)
            }
            if (json.has("ultraBatterySaver")) {
                prefs[Keys.ULTRA_BATTERY_SAVER] = json.optBoolean("ultraBatterySaver", false)
            }
            if (json.has("showVolumeMedia")) {
                prefs[Keys.SHOW_VOLUME_MEDIA] = json.optBoolean("showVolumeMedia", true)
            }
            if (json.has("showQuickNote")) {
                prefs[Keys.SHOW_QUICK_NOTE] = json.optBoolean("showQuickNote", true)
            }
            if (json.has("quickNoteText")) {
                prefs[Keys.QUICK_NOTE_TEXT] = json.optString("quickNoteText").trim().take(280)
            }
            if (json.has("appDrawerGridMode")) {
                prefs[Keys.DRAWER_GRID_MODE] = json.optBoolean("appDrawerGridMode", true)
            }
        }
        BackupRestoreSummary(
            restoredPinned = pinnedList.size,
            restoredHidden = hiddenSet.size
        )
    }

    data class BackupRestoreSummary(
        val restoredPinned: Int,
        val restoredHidden: Int
    )
}
