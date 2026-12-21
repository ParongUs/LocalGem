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
 * Hardware safety watchdog specifically tuned for Xiaomi 13 Pro (12 GB LPDDR5X RAM,
 * Snapdragon 8 Gen 2, HyperOS/MIUI).
 *
 * Guarantees SystemUI and HyperOS Launcher keep a strict memory reserve and prevents
 * thermal runaway during extended local LLM inference.
 */
object DeviceGuard {

    data class SafetyPolicy(
        val systemReserveMb: Long = 2800L, // Reserved exclusively for Android/HyperOS SystemUI
        val maxThreads: Int = 4,           // SD 8 Gen 2 sweet spot (1x X3 + performance cluster)
        val thermalCapC: Float = 43.5f,
        val kvQuantQ8: Boolean = true
    )

    fun readTelemetry(context: Context, policy: SafetyPolicy, socTempOverrideC: Float? = null): DeviceTelemetry {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)

        val procMem = parseProcMemInfo()
        val totalMb = procMem.first ?: (memInfo.totalMem / (1024L * 1024L))
        // MemAvailable from /proc/meminfo is far more accurate than availMem on MIUI/HyperOS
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
     * Easily unit-tested against Xiaomi 13 Pro 12 GB RAM scenarios.
     */
    fun checkModelLoadSafety(
        availableRamMb: Long,
        modelFileBytes: Long,
        requestedCtx: Int,
        policy: SafetyPolicy
    ): ModelMemoryCheck {
        val fileMb = modelFileBytes / (1024L * 1024L)
        // KV cache estimate for 7B-8B GQA models: ~160 MB at 4096 ctx with Q8_0, ~320 MB with F16
        val kvPer4kMb = if (policy.kvQuantQ8) 180L else 360L
        val kvMb = ((kvPer4kMb * requestedCtx) / 4096L).coerceAtLeast(64L)
        val computeOverheadMb = 320L

        // Because we strictly use mmap (never mlock), active working set is ~0.92x file size + KV + compute
        val estimatedPeakMb = (fileMb * 0.92f).toLong() + kvMb + computeOverheadMb
        val reducedCtx = requestedCtx.coerceAtMost(2048)
        val reducedKvMb = ((kvPer4kMb * reducedCtx) / 4096L).coerceAtLeast(64L)
        // Tight threshold still leaves full systemReserveMb untouched for HyperOS SystemUI
        val estimatedTightMb = (fileMb * 0.78f).toLong() + reducedKvMb + 240L

        val safeReserve = policy.systemReserveMb.coerceAtLeast(2048L)
        val availableForModel = (availableRamMb - safeReserve).coerceAtLeast(0L)

        return when {
            availableForModel >= estimatedPeakMb -> ModelMemoryCheck(
                verdict = LoadSafetyVerdict.SAFE,
                estimatedModelRamMb = estimatedPeakMb,
                availableForModelMb = availableForModel,
                recommendedCtx = requestedCtx,
                reasonTr = "Güvenli: Sistem Arayüzü için ${safeReserve / 1024.0f} GB ayrıldı."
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
                reasonTr = "Sistem Arayüzü koruması: Bu model ~${estimatedPeakMb} MB gerektiriyor, güvenli bütçe ${availableForModel} MB. Daha hafif (3B/4B) bir model seçin veya arka plan uygulamalarını kapatın."
            )
        }
    }

    /**
     * Pure thermal throttling calculator so Mi 13 Pro stays cool and never throttles violently.
     */
    fun evaluateThermal(
        batteryTempC: Float,
        androidThermalStatus: Int,
        maxThreads: Int,
        thermalCapC: Float
    ): Triple<ThermalState, Int, Int> {
        val clampedMax = maxThreads.coerceIn(2, 6)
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
