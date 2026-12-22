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
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import com.localgem.app.ui.i18n.AppLanguage
import com.localgem.app.ui.i18n.LocalStrings
import com.localgem.app.ui.i18n.localizedLabel
import com.localgem.app.ui.theme.GeminiColors

@Composable
fun SafetyScreen(
    telemetry: DeviceTelemetry?,
    settings: AppSettings,
    tempRootStatus: TempRootStatus,
    engineState: EngineConnectionState,
    onBack: () -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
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
    val s = LocalStrings.current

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
                    contentDescription = s.back,
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
            Column {
                Text(
                    text = s.safetyTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                val deviceLabel = remember { com.localgem.app.safety.DeviceGuard.deviceDisplayName() }
                val totalRamStr = telemetry?.let { String.format("%.1f GB RAM", it.totalRamMb / 1024f) }
                val cores = remember { Runtime.getRuntime().availableProcessors() }
                Text(
                    text = if (totalRamStr != null) "$deviceLabel · $totalRamStr · ${cores}C" else s.safetySubtitle,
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
            // --- App Language Selector Card (Instant Switch — No Restart) ---
            item {
                SafetyCard(
                    title = s.languageCardTitle,
                    icon = { Icon(Icons.Rounded.Language, contentDescription = null, tint = GeminiColors.SparkleBlue) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = settings.appLanguage == AppLanguage.SYSTEM,
                            onClick = { onLanguageChange(AppLanguage.SYSTEM) },
                            label = { Text(s.langSystem) }
                        )
                        FilterChip(
                            selected = settings.appLanguage == AppLanguage.TR,
                            onClick = { onLanguageChange(AppLanguage.TR) },
                            label = { Text(s.langTurkish) }
                        )
                        FilterChip(
                            selected = settings.appLanguage == AppLanguage.EN,
                            onClick = { onLanguageChange(AppLanguage.EN) },
                            label = { Text(s.langEnglish) }
                        )
                    }
                }
            }

            // --- Live RAM Card ---
            item {
                val totalGb = (telemetry?.totalRamMb ?: 8192L) / 1024f
                val availGb = (telemetry?.availableRamMb ?: 0L) / 1024f
                val usedGb = (telemetry?.usedByAndroidMb ?: 0L) / 1024f
                val reserveGb = settings.systemReserveMb / 1024f
                val aiBudgetGb = (availGb - reserveGb).coerceAtLeast(0f)
                val targetFraction = if (totalGb > 0f) (usedGb / totalGb).coerceIn(0f, 1f) else 0f
                val usedFraction by androidx.compose.animation.core.animateFloatAsState(
                    targetValue = targetFraction,
                    animationSpec = androidx.compose.animation.core.tween(450),
                    label = "ram_meter"
                )

                SafetyCard(
                    title = s.ramCardTitle,
                    icon = { Icon(Icons.Rounded.Memory, contentDescription = null, tint = GeminiColors.SparkleBlue) }
                ) {
                    Text(
                        text = String.format(s.ramSummaryFormat, totalGb, usedGb, availGb),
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
                        text = String.format(s.ramReserveSummaryFormat, reserveGb, aiBudgetGb),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (aiBudgetGb >= 2.5f) GeminiColors.SafeGreen else GeminiColors.WarnAmber
                    )
                    Text(
                        text = s.ramSafetyBullets,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (engineState.loadedModelPath != null) {
                        Button(
                            onClick = onUnloadModelNow,
                            colors = ButtonDefaults.buttonColors(containerColor = GeminiColors.DangerRed),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(s.unloadActiveModelBtn)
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
                    title = s.thermalCardTitle,
                    icon = { Icon(Icons.Rounded.Thermostat, contentDescription = null, tint = thermalColor) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = telemetry?.let { String.format(s.batteryTempFormat, it.batteryTempC) } ?: "--",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            telemetry?.socTempC?.let { soc ->
                                Text(
                                    text = String.format("SoC / CPU: %.1f°C", soc),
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
                                text = telemetry?.thermalState?.localizedLabel(s.isEnglish)
                                    ?: if (s.isEnglish) "Ready" else "Hazır",
                                style = MaterialTheme.typography.labelMedium,
                                color = thermalColor,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    Text(
                        text = String.format(
                            s.threadCooldownFormat,
                            telemetry?.recommendedThreads ?: settings.maxThreads,
                            telemetry?.recommendedCooldownMs ?: 0
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // --- Temp-Root Safe Optimization Card ---
            item {
                SafetyCard(
                    title = s.tempRootCardTitle,
                    icon = { Icon(Icons.Rounded.Security, contentDescription = null, tint = GeminiColors.SparklePurple) }
                ) {
                    Text(
                        text = tempRootStatus.detailTr,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (tempRootStatus.rootGranted) GeminiColors.SafeGreen else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = s.tempRootDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(s.tempRootSwitchLabel, modifier = Modifier.weight(1f))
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
                            Text(s.dropCacheBtn)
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
                    title = s.tuningCardTitle,
                    icon = { Icon(Icons.Rounded.Memory, contentDescription = null, tint = GeminiColors.AccentCyan) }
                ) {
                    Text(String.format(s.systemReserveSliderFormat, settings.systemReserveMb / 1024f))
                    Slider(
                        value = settings.systemReserveMb.toFloat().coerceIn(1024f, 4608f),
                        onValueChange = { onReserveChange(it.toLong()) },
                        valueRange = 1024f..4608f,
                        steps = 13
                    )

                    Text(String.format(s.maxThreadsSliderFormat, settings.maxThreads))
                    Slider(
                        value = settings.maxThreads.toFloat().coerceIn(2f, 8f),
                        onValueChange = { onThreadsChange(it.toInt()) },
                        valueRange = 2f..8f,
                        steps = 5
                    )

                    Text(String.format(s.thermalCapSliderFormat, settings.thermalCapC))
                    Slider(
                        value = settings.thermalCapC,
                        onValueChange = { onThermalCapChange(it) },
                        valueRange = 39f..46f,
                        steps = 13
                    )

                    Text(String.format(s.autoUnloadSliderFormat, settings.autoUnloadMinutes))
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
                            Text(s.kvQuantTitle)
                            Text(
                                text = s.kvQuantSub,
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
                        Text(s.darkThemeLabel, modifier = Modifier.weight(1f))
                        Switch(checked = settings.darkTheme, onCheckedChange = onDarkThemeChange)
                    }
                }
            }

            if (engineState.nativeSystemInfo.isNotBlank()) {
                item {
                    SafetyCard(
                        title = s.nativeInfoTitle,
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
