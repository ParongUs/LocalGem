package com.localgem.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.localgem.app.data.AppSettings
import com.localgem.app.engine.EngineConnectionState
import com.localgem.app.safety.DeviceTelemetry
import com.localgem.app.safety.TempRootStatus
import com.localgem.app.safety.ThermalState
import com.localgem.app.ui.theme.GeminiColors

@Composable
fun SafetyScreen(
    telemetry: DeviceTelemetry?,
    settings: AppSettings,
    tempRootStatus: TempRootStatus,
    engineState: EngineConnectionState,
    onBack: () -> Unit,
    onReserveChange: (Long) -> Unit,
    onThreadsChange: (Int) -> Unit,
    onThermalCapChange: (Float) -> Unit,
    onKvQuantChange: (Boolean) -> Unit,
    onAutoUnloadChange: (Int) -> Unit,
    onTempRootGuardsChange: (Boolean) -> Unit,
    onDarkThemeChange: (Boolean) -> Unit,
    onDropCacheClick: () -> Unit,
    onRecheckRoot: () -> Unit,
    onUnloadModelNow: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Geri",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
            Column {
                Text(
                    text = "Mi 13 Pro Koruma & Performans",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "12 GB RAM · Snapdragon 8 Gen 2 · İzole Motor (:llm_engine)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // --- Live RAM Card ---
            item {
                val totalGb = (telemetry?.totalRamMb ?: 12288L) / 1024f
                val availGb = (telemetry?.availableRamMb ?: 0L) / 1024f
                val usedGb = (telemetry?.usedByAndroidMb ?: 0L) / 1024f
                val reserveGb = settings.systemReserveMb / 1024f
                val aiBudgetGb = (availGb - reserveGb).coerceAtLeast(0f)
                val usedFraction = if (totalGb > 0f) (usedGb / totalGb).coerceIn(0f, 1f) else 0f

                SafetyCard(
                    title = "Canlı RAM Bütçesi (Sistem Arayüzü Korumalı)",
                    icon = { Icon(Icons.Rounded.Memory, contentDescription = null, tint = GeminiColors.SparkleBlue) }
                ) {
                    Text(
                        text = String.format(
                            "Toplam: %.1f GB · Android/HyperOS: %.1f GB · Boş: %.1f GB",
                            totalGb, usedGb, availGb
                        ),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    LinearProgressIndicator(
                        progress = { usedFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = if (aiBudgetGb < 2.2f) GeminiColors.WarnAmber else GeminiColors.SparkleBlue
                    )
                    Text(
                        text = String.format(
                            "Sistem Arayüzü Rezervi: %.1f GB  |  AI İçin Güvenli Bütçe: %.1f GB",
                            reserveGb, aiBudgetGb
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (aiBudgetGb >= 2.5f) GeminiColors.SafeGreen else GeminiColors.WarnAmber
                    )
                    Text(
                        text = "• mmap aktif, mlock daima KAPALI (HyperOS SystemUI asla kilitlenmez)\n• Motor ayrı :llm_engine sürecinde çalışır — olası OOM'da arayüz çökmez",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (engineState.loadedModelPath != null) {
                        Button(
                            onClick = onUnloadModelNow,
                            colors = ButtonDefaults.buttonColors(containerColor = GeminiColors.DangerRed),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Aktif Modeli RAM'den Boşalt")
                        }
                    }
                }
            }

            // --- Live Thermal Watchdog Card ---
            item {
                val thermalColor = when (telemetry?.thermalState) {
                    ThermalState.CRITICAL -> GeminiColors.DangerRed
                    ThermalState.HOT -> GeminiColors.WarnAmber
                    ThermalState.WARM -> GeminiColors.SparkleBlue
                    else -> GeminiColors.SafeGreen
                }
                SafetyCard(
                    title = "Termal Bekçi (Cihaz Isınma Koruması)",
                    icon = { Icon(Icons.Rounded.Thermostat, contentDescription = null, tint = thermalColor) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = telemetry?.let { String.format("Batarya: %.1f°C", it.batteryTempC) } ?: "--",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            telemetry?.socTempC?.let { soc ->
                                Text(
                                    text = String.format("Snapdragon SoC: %.1f°C", soc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(thermalColor.copy(alpha = 0.18f))
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = telemetry?.thermalState?.labelTr ?: "Hazır",
                                style = MaterialTheme.typography.labelMedium,
                                color = thermalColor,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    Text(
                        text = "Aktif çekirdek hedefi: ${telemetry?.recommendedThreads ?: settings.maxThreads} · Token soğutma beklemesi: ${telemetry?.recommendedCooldownMs ?: 0} ms",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // --- Temp-Root Safe Optimization Card ---
            item {
                SafetyCard(
                    title = "Temp Root Güvenli Bellek Yardımcısı",
                    icon = { Icon(Icons.Rounded.Security, contentDescription = null, tint = GeminiColors.SparklePurple) }
                ) {
                    Text(
                        text = tempRootStatus.detailTr,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (tempRootStatus.rootGranted) GeminiColors.SafeGreen else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Sistem dosyalarına asla yazmaz. Yalnızca çalışma anında :llm_engine için oom_score_adj=+350 ayarlar (böylece LMKD önce AI sürecini kapatır, SystemUI'ye dokunmaz) ve büyük model yüklerken temiz önbelleği açar.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Temp-Root Güvenli Korumaları", modifier = Modifier.weight(1f))
                        Switch(
                            checked = settings.useTempRootGuards,
                            onCheckedChange = onTempRootGuardsChange
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onDropCacheClick,
                            enabled = tempRootStatus.rootGranted,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.CleaningServices, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("RAM Önbelleği Aç")
                        }
                        OutlinedButton(
                            onClick = onRecheckRoot,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null)
                        }
                    }
                }
            }

            // --- Fine-Tuning Sliders ---
            item {
                SafetyCard(
                    title = "İnce Ayarlar (HyperOS & SD 8 Gen 2)",
                    icon = { Icon(Icons.Rounded.Memory, contentDescription = null, tint = GeminiColors.AccentCyan) }
                ) {
                    Text("SystemUI RAM Rezervi: ${String.format("%.1f GB", settings.systemReserveMb / 1024f)}")
                    Slider(
                        value = settings.systemReserveMb.toFloat(),
                        onValueChange = { onReserveChange(it.toLong()) },
                        valueRange = 2048f..4608f,
                        steps = 9
                    )

                    Text("Maksimum CPU Çekirdeği (SD 8 Gen 2 ideal: 4): ${settings.maxThreads}")
                    Slider(
                        value = settings.maxThreads.toFloat(),
                        onValueChange = { onThreadsChange(it.toInt()) },
                        valueRange = 2f..6f,
                        steps = 3
                    )

                    Text("Sıcaklık Koruması Limiti: ${String.format("%.1f°C", settings.thermalCapC)}")
                    Slider(
                        value = settings.thermalCapC,
                        onValueChange = { onThermalCapChange(it) },
                        valueRange = 39f..46f,
                        steps = 13
                    )

                    Text("Boşta Otomatik RAM Boşaltma: ${settings.autoUnloadMinutes} dk")
                    Slider(
                        value = settings.autoUnloadMinutes.toFloat(),
                        onValueChange = { onAutoUnloadChange(it.toInt()) },
                        valueRange = 1f..15f,
                        steps = 13
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("KV Cache Q8_0 Sıkıştırma")
                            Text(
                                text = "Bağlam belleğini yarı yarıya azaltır (Önerilen)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = settings.kvQuantQ8, onCheckedChange = onKvQuantChange)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Koyu Gemini Teması", modifier = Modifier.weight(1f))
                        Switch(checked = settings.darkTheme, onCheckedChange = onDarkThemeChange)
                    }
                }
            }

            if (engineState.nativeSystemInfo.isNotBlank()) {
                item {
                    SafetyCard(
                        title = "Yerel ARM64 Motor Bilgisi (llama.cpp)",
                        icon = {}
                    ) {
                        Text(
                            text = "PID: ${engineState.enginePid} · ${engineState.nativeSystemInfo}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SafetyCard(
    title: String,
    icon: @Composable () -> Unit,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            icon()
            Spacer(Modifier.width(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
        }
        content()
    }
}
