package com.localgem.app.safety

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.TimeUnit

data class TempRootStatus(
    val suBinaryDetected: Boolean,
    val rootGranted: Boolean,
    val detailTr: String
)

/**
 * Strictly non-destructive Temp-Root helper for Xiaomi 13 Pro.
 *
 * - NEVER writes to /system, /vendor, or permanent partitions.
 * - NEVER touches SystemUI or HyperOS launcher priorities.
 * - Only applies safe, runtime-only memory hygiene (setting our OWN :llm_engine
 *   worker's oom_score_adj so Android's LMKD sacrifices our worker BEFORE SystemUI,
 *   plus optional page-cache flush before loading a 4.5-5 GB GGUF).
 */
object TempRootHelper {

    suspend fun probeTempRoot(): TempRootStatus = withContext(Dispatchers.IO) {
        val suPaths = listOf(
            "/system/bin/su",
            "/system/xbin/su",
            "/sbin/su",
            "/su/bin/su",
            "/data/adb/ksu/bin/su",
            "/data/adb/magisk/su",
            "/data/adb/ap/bin/su"
        )
        val binaryFound = suPaths.any { File(it).exists() }
        val result = execSu("id", timeoutMs = 2500L)
        if (result != null && result.contains("uid=0")) {
            TempRootStatus(
                suBinaryDetected = true,
                rootGranted = true,
                detailTr = "Temp Root aktif (uid=0) — güvenli bellek korumaları hazır"
            )
        } else if (binaryFound) {
            TempRootStatus(
                suBinaryDetected = true,
                rootGranted = false,
                detailTr = "Root algılandı ancak izin verilmedi (Root olmadan da tam güvenli çalışır)"
            )
        } else {
            TempRootStatus(
                suBinaryDetected = false,
                rootGranted = false,
                detailTr = "Standart mod (Temp Root gerekmeden tam izole çalışır)"
            )
        }
    }

    /**
     * Marks ONLY our isolated :llm_engine process with oom_score_adj = +350 so if RAM
     * ever drops critically low, Android's lmkd terminates our inference worker cleanly
     * long before HyperOS SystemUI (-800) or Launcher (0) is ever affected.
     */
    suspend fun markEngineProcessSacrificial(enginePid: Int): Boolean = withContext(Dispatchers.IO) {
        if (enginePid <= 1) return@withContext false
        val out = execSu("echo 350 > /proc/$enginePid/oom_score_adj && cat /proc/$enginePid/oom_score_adj")
        out?.trim() == "350"
    }

    /**
     * Safely flushes stale Linux page cache without killing any running app or SystemUI.
     * Reclaims ~1-2 GB of clean RAM on HyperOS before loading a 7B-8B model.
     */
    suspend fun dropCleanPageCaches(): Boolean = withContext(Dispatchers.IO) {
        val out = execSu("sync && echo 3 > /proc/sys/vm/drop_caches && echo OK")
        out?.contains("OK") == true
    }

    /**
     * Reads Snapdragon 8 Gen 2 CPU/SoC thermal zone if accessible (falls back cleanly to null).
     */
    suspend fun readSocTempC(allowRoot: Boolean): Float? = withContext(Dispatchers.IO) {
        // First try non-root readable thermal zones
        val nonRoot = readThermalZoneDirect()
        if (nonRoot != null) return@withContext nonRoot
        if (!allowRoot) return@withContext null

        val cmd = "for z in /sys/class/thermal/thermal_zone*; do " +
            "t=\$(cat \$z/type 2>/dev/null); " +
            "case \"\$t\" in *cpu*|*cpuss*|*soc*|*tsens*) cat \$z/temp 2>/dev/null; break;; esac; " +
            "done"
        val raw = execSu(cmd, timeoutMs = 1500L)?.trim()?.toFloatOrNull() ?: return@withContext null
        normalizeTemp(raw)
    }

    private fun readThermalZoneDirect(): Float? {
        return try {
            val dir = File("/sys/class/thermal")
            val zones = dir.listFiles { f -> f.name.startsWith("thermal_zone") } ?: return null
            for (z in zones) {
                val type = File(z, "type").takeIf { it.canRead() }?.readText()?.trim()?.lowercase() ?: continue
                if (type.contains("cpu") || type.contains("soc") || type.contains("cpuss")) {
                    val tempRaw = File(z, "temp").takeIf { it.canRead() }?.readText()?.trim()?.toFloatOrNull()
                    if (tempRaw != null) {
                        val c = normalizeTemp(tempRaw)
                        if (c in 15f..110f) return c
                    }
                }
            }
            null
        } catch (_: Throwable) {
            null
        }
    }

    private fun normalizeTemp(raw: Float): Float {
        return when {
            raw > 1000f -> raw / 1000f
            raw > 150f -> raw / 10f
            else -> raw
        }
    }

    private fun execSu(command: String, timeoutMs: Long = 3000L): String? {
        return try {
            val process = ProcessBuilder("su", "-c", command)
                .redirectErrorStream(true)
                .start()
            val finished = process.waitFor(timeoutMs, TimeUnit.MILLISECONDS)
            if (!finished) {
                process.destroyForcibly()
                return null
            }
            if (process.exitValue() != 0) return null
            process.inputStream.bufferedReader().readText()
        } catch (_: Throwable) {
            null
        }
    }
}
