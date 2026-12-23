package com.localgem.app.data

import android.app.ActivityManager
import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.localgem.app.safety.DeviceGuard
import com.localgem.app.ui.i18n.AppLanguage
import com.localgem.app.web.WebAccessMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "localgem_settings")

data class AppSettings(
    val systemReserveMb: Long = 2048L, // Auto-scaled per device RAM (4 GB - 16 GB+)
    val maxThreads: Int = 4,           // Auto-scaled per device CPU core count
    val thermalCapC: Float = 43.5f,
    val kvQuantQ8: Boolean = true,
    val autoUnloadMinutes: Int = 3,
    val useTempRootGuards: Boolean = true,
    val autoRouterEnabled: Boolean = true,
    val darkTheme: Boolean = true,
    val webAccessMode: WebAccessMode = WebAccessMode.AUTO,
    val appLanguage: AppLanguage = AppLanguage.SYSTEM,
    val githubToken: String = "",
    val githubUsername: String = "",
    val githubRepo: String = "",
    val githubBranch: String = ""
) {
    fun toSafetyPolicy(): DeviceGuard.SafetyPolicy = DeviceGuard.SafetyPolicy(
        systemReserveMb = systemReserveMb,
        maxThreads = maxThreads,
        thermalCapC = thermalCapC,
        kvQuantQ8 = kvQuantQ8
    )
}

class SettingsStore(private val context: Context) {

    private val defaultReserveMb: Long by lazy {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val info = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(info)
        val totalMb = (info.totalMem / (1024L * 1024L)).coerceAtLeast(4096L)
        DeviceGuard.recommendedReserveMbForTotalRam(totalMb)
    }

    private val defaultMaxThreads: Int by lazy {
        DeviceGuard.recommendedThreadsForDevice()
    }

    private object Keys {
        val SYSTEM_RESERVE_MB = longPreferencesKey("system_reserve_mb")
        val MAX_THREADS = intPreferencesKey("max_threads")
        val THERMAL_CAP_C = floatPreferencesKey("thermal_cap_c")
        val KV_QUANT_Q8 = booleanPreferencesKey("kv_quant_q8")
        val AUTO_UNLOAD_MIN = intPreferencesKey("auto_unload_min")
        val USE_TEMP_ROOT_GUARDS = booleanPreferencesKey("use_temp_root_guards")
        val AUTO_ROUTER_ENABLED = booleanPreferencesKey("auto_router_enabled")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val WEB_ACCESS_MODE = stringPreferencesKey("web_access_mode")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val GITHUB_TOKEN = stringPreferencesKey("github_token")
        val GITHUB_USERNAME = stringPreferencesKey("github_username")
        val GITHUB_REPO = stringPreferencesKey("github_repo")
        val GITHUB_BRANCH = stringPreferencesKey("github_branch")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { p ->
        val modeRaw = p[Keys.WEB_ACCESS_MODE]
        val webMode = WebAccessMode.entries.find { it.name == modeRaw } ?: WebAccessMode.AUTO
        val langRaw = p[Keys.APP_LANGUAGE]
        val lang = AppLanguage.entries.find { it.name == langRaw } ?: AppLanguage.SYSTEM
        AppSettings(
            systemReserveMb = p[Keys.SYSTEM_RESERVE_MB] ?: defaultReserveMb,
            maxThreads = p[Keys.MAX_THREADS] ?: defaultMaxThreads,
            thermalCapC = p[Keys.THERMAL_CAP_C] ?: 43.5f,
            kvQuantQ8 = p[Keys.KV_QUANT_Q8] ?: true,
            autoUnloadMinutes = p[Keys.AUTO_UNLOAD_MIN] ?: 3,
            useTempRootGuards = p[Keys.USE_TEMP_ROOT_GUARDS] ?: true,
            autoRouterEnabled = p[Keys.AUTO_ROUTER_ENABLED] ?: true,
            darkTheme = p[Keys.DARK_THEME] ?: true,
            webAccessMode = webMode,
            appLanguage = lang,
            githubToken = p[Keys.GITHUB_TOKEN].orEmpty(),
            githubUsername = p[Keys.GITHUB_USERNAME].orEmpty(),
            githubRepo = p[Keys.GITHUB_REPO].orEmpty(),
            githubBranch = p[Keys.GITHUB_BRANCH].orEmpty()
        )
    }

    suspend fun updateSystemReserveMb(mb: Long) {
        context.dataStore.edit { it[Keys.SYSTEM_RESERVE_MB] = mb.coerceIn(1024L, 4608L) }
    }

    suspend fun updateMaxThreads(threads: Int) {
        context.dataStore.edit { it[Keys.MAX_THREADS] = threads.coerceIn(2, 8) }
    }

    suspend fun updateThermalCapC(tempC: Float) {
        context.dataStore.edit { it[Keys.THERMAL_CAP_C] = tempC.coerceIn(39.0f, 46.0f) }
    }

    suspend fun updateKvQuantQ8(enabled: Boolean) {
        context.dataStore.edit { it[Keys.KV_QUANT_Q8] = enabled }
    }

    suspend fun updateAutoUnloadMinutes(minutes: Int) {
        context.dataStore.edit { it[Keys.AUTO_UNLOAD_MIN] = minutes.coerceIn(1, 30) }
    }

    suspend fun updateTempRootGuards(enabled: Boolean) {
        context.dataStore.edit { it[Keys.USE_TEMP_ROOT_GUARDS] = enabled }
    }

    suspend fun updateAutoRouterEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_ROUTER_ENABLED] = enabled }
    }

    suspend fun updateDarkTheme(dark: Boolean) {
        context.dataStore.edit { it[Keys.DARK_THEME] = dark }
    }

    suspend fun updateWebAccessMode(mode: WebAccessMode) {
        context.dataStore.edit { it[Keys.WEB_ACCESS_MODE] = mode.name }
    }

    suspend fun updateAppLanguage(language: AppLanguage) {
        context.dataStore.edit { it[Keys.APP_LANGUAGE] = language.name }
    }

    suspend fun updateGitHubCredentials(token: String, username: String) {
        context.dataStore.edit {
            it[Keys.GITHUB_TOKEN] = token.trim()
            it[Keys.GITHUB_USERNAME] = username.trim()
        }
    }

    suspend fun updateGitHubRepo(repo: String, branch: String) {
        context.dataStore.edit {
            it[Keys.GITHUB_REPO] = repo.trim()
            it[Keys.GITHUB_BRANCH] = branch.trim()
        }
    }
}
