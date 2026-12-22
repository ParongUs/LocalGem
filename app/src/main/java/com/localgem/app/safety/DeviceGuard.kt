package com.localgem.app.safety

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import java.io.File

enum class ThermalState(val labelTr: String) {
    COOL("Serin"),
    WARM("Ilık"),
    HOT("Sıcak — Kısıldı"),
    CRITICAL("Aşırı Sıcak — Koruma")
}

enum class LoadSafetyVerdict {
    SAFE,
    TIGHT_REDUCE_CTX,
    BLOCKED_OOM_RISK
}

data class DeviceTelemetry(
    val totalRamMb: Long,
    val availableRamMb: Long,
    val usedByAndroidMb: Long,
    val lowMemoryFlag: Boolean,
    val batteryTempC: Float,
    val socTempC: Float?,
    val androidThermalStatus: Int,
    val thermalState: ThermalState,
    val recommendedThreads: Int,
    val recommendedCooldownMs: Int
)

data class ModelMemoryCheck(
    val verdict: LoadSafetyVerdict,
    val estimatedModelRamMb: Long,
    val availableForModelMb: Long,
    val recommendedCtx: Int,
    val reasonTr: String
)

/**
 * Universal Android Hardware Safety Watchdog (4 GB, 6 GB, 8 GB, 12 GB, 16 GB+ RAM).
 *
 * Dynamically adapts memory reserves and thread counts to the current device so
 * SystemUI and the OS launcher always stay responsive while preventing thermal runaway.
 */
object DeviceGuard {

    data class SafetyPolicy(
        val systemReserveMb: Long = 2048L, // Reserved exclusively for Android SystemUI & OS
        val maxThreads: Int = 4,           // Balanced CPU thread target
        val thermalCapC: Float = 43.5f,
        val kvQuantQ8: Boolean = true
    )

    fun deviceDisplayName(): String {
        val mfg = Build.MANUFACTURER?.trim().orEmpty()
        val model = Build.MODEL?.trim().orEmpty()
        if (model.isBlank()) return "Android"
        return if (mfg.isNotBlank() && !model.startsWith(mfg, ignoreCase = true)) {
            "${mfg.replaceFirstChar { it.uppercaseChar() }} $model"
        } else {
            model
        }
    }

    /**
     * Computes a safe SystemUI RAM reserve scaled to the device's physical RAM
     * (works across 4 GB, 6 GB, 8 GB, 12 GB, and 16 GB+ Android devices).
     */
    fun recommendedReserveMbForTotalRam(totalRamMb: Long): Long = when {
        totalRamMb <= 4_600L -> 1024L
        totalRamMb <= 6_700L -> 1536L
        totalRamMb <= 9_200L -> 2048L
        else -> 2560L
    }

    fun recommendedThreadsForDevice(cpuCores: Int = Runtime.getRuntime().availableProcessors()): Int =
        (cpuCores / 2).coerceIn(2, 6)

    fun readTelemetry(context: Context, policy: SafetyPolicy, socTempOverrideC: Float? = null): DeviceTelemetry {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)

        val procMem = parseProcMemInfo()
        val totalMb = procMem.first ?: (memInfo.totalMem / (1024L * 1024L))
        // MemAvailable from /proc/meminfo is far more accurate than availMem across Android OEMs
        val availableMb = procMem.second ?: (memInfo.availMem / (1024L * 1024L))
        val usedMb = (totalMb - availableMb).coerceAtLeast(0L)

        val batteryTempC = readBatteryTempC(context)
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val androidThermal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            pm.currentThermalStatus
        } else {
            PowerManager.THERMAL_STATUS_NONE
        }

        val thermalDecision = evaluateThermal(
            batteryTempC = batteryTempC,
            androidThermalStatus = androidThermal,
            maxThreads = policy.maxThreads,
            thermalCapC = policy.thermalCapC
        )

        return DeviceTelemetry(
            totalRamMb = totalMb,
            availableRamMb = availableMb,
            usedByAndroidMb = usedMb,
            lowMemoryFlag = memInfo.lowMemory,
            batteryTempC = batteryTempC,
            socTempC = socTempOverrideC,
            androidThermalStatus = androidThermal,
            thermalState = thermalDecision.first,
            recommendedThreads = thermalDecision.second,
            recommendedCooldownMs = thermalDecision.third
        )
    }

    /**
     * Pure function for evaluating model load safety against real-time RAM.
     */
    fun checkModelLoadSafety(
        availableRamMb: Long,
        modelFileBytes: Long,
        requestedCtx: Int,
        policy: SafetyPolicy
    ): ModelMemoryCheck {
        val fileMb = modelFileBytes / (1024L * 1024L)
        // KV cache estimate for GQA models: ~180 MB at 4096 ctx with Q8_0, ~360 MB with F16
        val kvPer4kMb = if (policy.kvQuantQ8) 180L else 360L
        val kvMb = ((kvPer4kMb * requestedCtx) / 4096L).coerceAtLeast(64L)
        val computeOverheadMb = 320L

        // Because we strictly use mmap (never mlock), active working set is ~0.92x file size + KV + compute
        val estimatedPeakMb = (fileMb * 0.92f).toLong() + kvMb + computeOverheadMb
        val reducedCtx = requestedCtx.coerceAtMost(2048)
        val reducedKvMb = ((kvPer4kMb * reducedCtx) / 4096L).coerceAtLeast(64L)
        // Tight threshold still leaves full systemReserveMb untouched for Android SystemUI
        val estimatedTightMb = (fileMb * 0.78f).toLong() + reducedKvMb + 240L

        val safeReserve = policy.systemReserveMb.coerceAtLeast(1024L)
        val availableForModel = (availableRamMb - safeReserve).coerceAtLeast(0L)

        return when {
            availableForModel >= estimatedPeakMb -> ModelMemoryCheck(
                verdict = LoadSafetyVerdict.SAFE,
                estimatedModelRamMb = estimatedPeakMb,
                availableForModelMb = availableForModel,
                recommendedCtx = requestedCtx,
                reasonTr = "Güvenli: Sistem Arayüzü için ${String.format("%.1f", safeReserve / 1024.0f)} GB ayrıldı."
            )
            availableForModel >= estimatedTightMb -> ModelMemoryCheck(
                verdict = LoadSafetyVerdict.TIGHT_REDUCE_CTX,
                estimatedModelRamMb = estimatedTightMb,
                availableForModelMb = availableForModel,
                recommendedCtx = reducedCtx,
                reasonTr = "RAM sınıra yakın — çökme olmaması için bağlam $reducedCtx tokene düşürüldü."
            )
            else -> ModelMemoryCheck(
                verdict = LoadSafetyVerdict.BLOCKED_OOM_RISK,
                estimatedModelRamMb = estimatedPeakMb,
                availableForModelMb = availableForModel,
                recommendedCtx = reducedCtx,
                reasonTr = "Sistem Arayüzü koruması: Bu model ~${estimatedPeakMb} MB gerektiriyor, güvenli bütçe ${availableForModel} MB. Daha hafif bir model seçin veya arka plan uygulamalarını kapatın."
            )
        }
    }

    /**
     * Pure thermal throttling calculator so any Android device stays cool and stable.
     */
    fun evaluateThermal(
        batteryTempC: Float,
        androidThermalStatus: Int,
        maxThreads: Int,
        thermalCapC: Float
    ): Triple<ThermalState, Int, Int> {
        val clampedMax = maxThreads.coerceIn(2, 8)
        return when {
            batteryTempC >= thermalCapC ||
                androidThermalStatus >= PowerManager.THERMAL_STATUS_SEVERE -> {
                Triple(ThermalState.CRITICAL, 2, 60)
            }
            batteryTempC >= (thermalCapC - 2.5f) ||
                androidThermalStatus == PowerManager.THERMAL_STATUS_MODERATE -> {
                Triple(ThermalState.HOT, clampedMax.coerceAtMost(3), 25)
            }
            batteryTempC >= (thermalCapC - 5.0f) ||
                androidThermalStatus == PowerManager.THERMAL_STATUS_LIGHT -> {
                Triple(ThermalState.WARM, clampedMax.coerceAtMost(4), 8)
            }
            else -> {
                Triple(ThermalState.COOL, clampedMax, 0)
            }
        }
    }

    private fun readBatteryTempC(context: Context): Float {
        return try {
            val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val tenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 320) ?: 320
            tenths / 10.0f
        } catch (_: Throwable) {
            32.0f
        }
    }

    private fun parseProcMemInfo(): Pair<Long?, Long?> {
        return try {
            var totalKb: Long? = null
            var availKb: Long? = null
            File("/proc/meminfo").forEachLine { line ->
                if (line.startsWith("MemTotal:")) {
                    totalKb = line.split(Regex("\\s+")).getOrNull(1)?.toLongOrNull()
                } else if (line.startsWith("MemAvailable:")) {
                    availKb = line.split(Regex("\\s+")).getOrNull(1)?.toLongOrNull()
                }
            }
            Pair(totalKb?.div(1024L), availKb?.div(1024L))
        } catch (_: Throwable) {
            Pair(null, null)
        }
    }
}
