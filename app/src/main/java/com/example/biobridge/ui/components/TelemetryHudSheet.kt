package com.example.biobridge.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.biobridge.BuildConfig
import com.example.biobridge.data.ai.DiagnosticStatus
import com.example.biobridge.data.model.TelemetryLog
import com.example.biobridge.data.remote.BioBridgeConfigValues
import com.example.biobridge.ui.theme.AlabasterBg
import com.example.biobridge.ui.theme.AmberBorder
import com.example.biobridge.ui.theme.AmberWash
import com.example.biobridge.ui.theme.BorderMist
import com.example.biobridge.ui.theme.BurntAmber
import com.example.biobridge.ui.theme.CharcoalInk
import com.example.biobridge.ui.theme.ClinicalCrimson
import com.example.biobridge.ui.theme.DeepTeal
import com.example.biobridge.ui.theme.ForestEmerald
import com.example.biobridge.ui.theme.MintBorder
import com.example.biobridge.ui.theme.MintWash
import com.example.biobridge.ui.theme.MutedStone
import com.example.biobridge.ui.theme.PureWhite
import com.example.biobridge.ui.theme.RoseBorder
import com.example.biobridge.ui.theme.RoseWash
import com.example.biobridge.ui.theme.RoyalCobalt
import com.example.biobridge.ui.theme.SlateBody
import com.example.biobridge.ui.theme.SkyBorder
import com.example.biobridge.ui.theme.SkyWash
import com.example.biobridge.ui.theme.SoftMist
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TelemetryHudSheet(
    onDismiss: () -> Unit,
    nanoStatus: String,
    nanoModelName: String? = null,
    nanoDownloadProgress: Int? = null,
    onDownloadNano: () -> Unit = {},
    isOffline: Boolean,
    isSimulatedOffline: Boolean,
    onToggleSimulateOffline: (Boolean) -> Unit,
    config: BioBridgeConfigValues,
    onSyncConfig: () -> Unit,
    telemetryLogs: List<TelemetryLog>,
    diagnosticResults: List<com.example.biobridge.data.ai.DiagnosticItem> = emptyList(),
    isRunningDiagnostics: Boolean = false,
    onRunDiagnostics: () -> Unit = {},
    resolvedCloudModel: String? = null,
    modifier: Modifier = Modifier
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = AlabasterBg,
        tonalElevation = 8.dp,
        modifier = modifier
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "Hybrid AI Telemetry HUD",
                            color = CharcoalInk,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                        Text(
                            text = "Runtime Diagnostics · #BuildHybridAI 2026",
                            color = SlateBody,
                            fontSize = 12.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Box(
                        modifier = Modifier
                            .background(if (isOffline) AmberWash else MintWash, RoundedCornerShape(8.dp))
                            .border(1.dp, if (isOffline) AmberBorder else MintBorder, RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (isOffline) "OFFLINE" else "ONLINE",
                            color = if (isOffline) BurntAmber else ForestEmerald,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            // 1. Hardware & Security Engine Card
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PureWhite, RoundedCornerShape(14.dp))
                        .border(1.dp, BorderMist, RoundedCornerShape(14.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "HARDWARE & SECURITY ENGINE",
                        color = DeepTeal,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    )

                    HudRow(
                        label = "On-Device AICore Status",
                        value = nanoStatus,
                        valueColor = when {
                            nanoStatus == "AVAILABLE" -> ForestEmerald
                            nanoStatus.startsWith("DOWNLOADING") -> ForestEmerald
                            nanoStatus == "DOWNLOADABLE" -> BurntAmber
                            else -> ClinicalCrimson
                        }
                    )

                    HudRow(
                        label = "On-Device Model Name",
                        value = if (!nanoModelName.isNullOrBlank()) "Gemini Nano ($nanoModelName)" else "AICore Gemini Nano",
                        valueColor = if (nanoStatus == "AVAILABLE") ForestEmerald else SlateBody
                    )

                    // Download Progress Row (when downloading)
                    if (nanoStatus.startsWith("DOWNLOADING") || nanoDownloadProgress != null) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Downloading Gemini Nano…",
                                    color = ForestEmerald,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${nanoDownloadProgress ?: 0}%",
                                    color = ForestEmerald,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            LinearProgressIndicator(
                                progress = { (nanoDownloadProgress ?: 0) / 100f },
                                modifier = Modifier.fillMaxWidth().height(4.dp),
                                color = ForestEmerald,
                                trackColor = SoftMist
                            )
                        }
                    }

                    // Retry / Download Gemini Nano Button
                    OutlinedButton(
                        onClick = onDownloadNano,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, DeepTeal),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = DeepTeal
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CloudDownload,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (nanoStatus.startsWith("DOWNLOADING")) "Downloading Model…" else "Retry / Download Gemini Nano",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            maxLines = 1
                        )
                    }

                    HudRow(
                        label = "Firebase App Check",
                        value = if (BuildConfig.DEBUG) "Debug Provider" else "Play Integrity",
                        valueColor = if (BuildConfig.DEBUG) RoyalCobalt else ForestEmerald
                    )

                    HudRow(
                        label = "Cloud Inference Endpoint",
                        value = if (!resolvedCloudModel.isNullOrBlank()) {
                            "$resolvedCloudModel (active)"
                        } else {
                            config.cloudModelName
                        },
                        valueColor = CharcoalInk
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = "Simulate Airplane Mode",
                                color = CharcoalInk,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Forces offline queueing & honest local execution",
                                color = SlateBody,
                                fontSize = 11.sp
                            )
                        }
                        Switch(
                            checked = isSimulatedOffline,
                            onCheckedChange = onToggleSimulateOffline,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = PureWhite,
                                checkedTrackColor = DeepTeal,
                                uncheckedThumbColor = SlateBody,
                                uncheckedTrackColor = SoftMist
                            )
                        )
                    }
                }
            }

            // 2. Firebase Remote Config Live Policies Card
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PureWhite, RoundedCornerShape(14.dp))
                        .border(1.dp, BorderMist, RoundedCornerShape(14.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "REMOTE CONFIG POLICY TABLE",
                            color = RoyalCobalt,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        Box(
                            modifier = Modifier
                                .background(DeepTeal, RoundedCornerShape(12.dp))
                                .clickable(onClick = onSyncConfig)
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "Sync Now",
                                color = PureWhite,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    HudRow("readiness_scale_down_threshold", "${config.readinessScaleDownThreshold}", ForestEmerald)
                    HudRow("cloud_model_name", config.cloudModelName, RoyalCobalt)
                    HudRow("enable_search_grounding", "${config.enableSearchGrounding}", ForestEmerald)
                    HudRow("on_device_model_option", config.onDeviceModelOption, RoyalCobalt)
                    HudRow("default_weekly_days", "${config.defaultWeeklyDays} days", CharcoalInk)
                }
            }

            // 3. System & Firebase Runtime Diagnostics Card
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PureWhite, RoundedCornerShape(14.dp))
                        .border(1.dp, BorderMist, RoundedCornerShape(14.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "RUNTIME SETUP DIAGNOSTICS",
                            color = DeepTeal,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        OutlinedButton(
                            onClick = onRunDiagnostics,
                            enabled = !isRunningDiagnostics,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, DeepTeal),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = DeepTeal)
                        ) {
                            Text(
                                text = if (isRunningDiagnostics) "Testing…" else "Run Diagnostics",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (diagnosticResults.isEmpty()) {
                        Text(
                            text = "Tap 'Run Diagnostics' to verify Firebase Core, App Check token exchange, 1-token Cloud Gemini ping, and AICore Nano status.",
                            color = SlateBody,
                            fontSize = 11.sp,
                            lineHeight = 15.sp
                        )
                    } else {
                        diagnosticResults.forEach { item ->
                            val badgeBg = when (item.status) {
                                DiagnosticStatus.PASS -> MintWash
                                DiagnosticStatus.WARN -> AmberWash
                                DiagnosticStatus.FAIL -> RoseWash
                            }
                            val badgeBorder = when (item.status) {
                                DiagnosticStatus.PASS -> MintBorder
                                DiagnosticStatus.WARN -> AmberBorder
                                DiagnosticStatus.FAIL -> RoseBorder
                            }
                            val textCol = when (item.status) {
                                DiagnosticStatus.PASS -> ForestEmerald
                                DiagnosticStatus.WARN -> BurntAmber
                                DiagnosticStatus.FAIL -> ClinicalCrimson
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(badgeBg, RoundedCornerShape(8.dp))
                                    .border(1.dp, badgeBorder, RoundedCornerShape(8.dp))
                                    .padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = item.title,
                                        color = CharcoalInk,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = item.status.name,
                                        color = textCol,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = item.detail,
                                    color = CharcoalInk,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    lineHeight = 14.sp
                                )
                            }
                        }
                    }
                }
            }

            // 4. Rolling Telemetry Stream
            item {
                Text(
                    text = "ROLLING INFERENCE STREAM (${telemetryLogs.size})",
                    color = CharcoalInk,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp
                )
            }

            if (telemetryLogs.isEmpty()) {
                item {
                    Text(
                        text = "No inferences logged yet. Perform a check-in or vault scrub to view live telemetry.",
                        color = SlateBody,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                }
            } else {
                items(telemetryLogs) { log ->
                    TelemetryItemCard(log = log)
                }
            }

            item {
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
fun HudRow(label: String, value: String, valueColor: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = SlateBody,
            fontSize = 12.sp,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.weight(1f).padding(end = 8.dp)
        )
        Text(
            text = value,
            color = valueColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = FontFamily.Monospace,
            textAlign = TextAlign.End,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
fun TelemetryItemCard(log: TelemetryLog) {
    val isLocal = log.actualInferenceSource == "ON_DEVICE"
    val isFallback = log.actualInferenceSource == "LOCAL_FALLBACK" || log.actualInferenceSource.contains("FALLBACK")
    val isCloudFailed = log.actualInferenceSource == "CLOUD_FAILED_TEMPLATE"

    val (badgeText, iconVector, badgeBg, badgeTextCol, badgeBorder) = when {
        isLocal -> TelemetryBadgeConfig("ON_DEVICE", Icons.Outlined.Bolt, MintWash, ForestEmerald, MintBorder)
        isFallback -> TelemetryBadgeConfig(
            if (log.actualInferenceSource.contains("PARSE")) "PARSE_FALLBACK" else "LOCAL_FALLBACK",
            Icons.Outlined.Settings, SoftMist, MutedStone, BorderMist
        )
        isCloudFailed -> TelemetryBadgeConfig("CLOUD_FAILED_TEMPLATE", Icons.Outlined.CloudOff, AmberWash, BurntAmber, AmberBorder)
        else -> TelemetryBadgeConfig("IN_CLOUD", Icons.Outlined.Cloud, SkyWash, RoyalCobalt, SkyBorder)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(PureWhite, RoundedCornerShape(12.dp))
            .border(1.dp, BorderMist, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Row 1: Task Type (generous width) + Latency (right-aligned)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = log.taskType,
                color = CharcoalInk,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.weight(1f).padding(end = 8.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${log.latencyMs} ms",
                color = if (log.latencyMs < 100) ForestEmerald else RoyalCobalt,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false
            )
        }

        // Row 2: Semantic Badge with Vector Icon + Egress
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .background(badgeBg, RoundedCornerShape(6.dp))
                    .border(1.dp, badgeBorder, RoundedCornerShape(6.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = iconVector,
                        contentDescription = null,
                        tint = badgeTextCol,
                        modifier = Modifier.size(11.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = badgeText,
                        color = badgeTextCol,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            Text(
                text = "Egress: ${log.bytesSentToCloud} B",
                color = when {
                    log.bytesSentToCloud == 0L -> ForestEmerald
                    isCloudFailed -> BurntAmber
                    else -> RoyalCobalt
                },
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                softWrap = false
            )
        }

        // Row 3: Model Name
        Text(
            text = "Model: ${log.modelName}",
            color = SlateBody,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        // Row 4: Snippet with clean 2-line overflow ellipsis
        Text(
            text = "Snippet: ${log.outputSnippet}",
            color = SlateBody,
            fontSize = 11.sp,
            lineHeight = 15.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private data class TelemetryBadgeConfig(
    val text: String,
    val icon: ImageVector,
    val bg: Color,
    val textCol: Color,
    val border: Color
)
