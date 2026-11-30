package com.example.biobridge.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.biobridge.data.ai.AiModels
import com.example.biobridge.data.model.MovementConstraintVector
import com.example.biobridge.data.model.WorkoutPlan
import com.example.biobridge.ui.components.BadgeType
import com.example.biobridge.ui.components.HybridAiBadge
import com.example.biobridge.ui.theme.AlabasterBg
import com.example.biobridge.ui.theme.BorderMist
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
import com.example.biobridge.ui.theme.SoftMist
import com.example.biobridge.ui.viewmodel.BioBridgeViewModel
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Composable
fun HealthVaultScreen(
    viewModel: BioBridgeViewModel,
    modifier: Modifier = Modifier
) {
    val healthProfile by viewModel.healthProfile.collectAsState()
    val activeVector by viewModel.activeVector.collectAsState()
    val isScrubbing by viewModel.isScrubbing.collectAsState()
    val isGeneratingPlan by viewModel.isGeneratingPlan.collectAsState()
    val isOffline by viewModel.isOffline.collectAsState()
    val workoutPlan by viewModel.workoutPlan.collectAsState()
    val resolvedCloudModel by viewModel.resolvedCloudModel.collectAsState()

    var rawInput by remember { mutableStateOf(healthProfile.rawHealthNotes) }
    LaunchedEffect(healthProfile.rawHealthNotes) {
        rawInput = healthProfile.rawHealthNotes
    }
    val json = remember { Json { prettyPrint = true; encodeDefaults = true; explicitNulls = true } }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(AlabasterBg)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(8.dp))
            Column {
                Text(
                    text = "Local Health Vault & PHI Firewall",
                    color = CharcoalInk,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Zero-Leak Architecture: Raw health data stays in SQLite on-device",
                    color = SlateBody,
                    fontSize = 12.sp,
                    maxLines = 2,
                    lineHeight = 16.sp
                )
            }
        }

        // Input Card
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PureWhite, RoundedCornerShape(16.dp))
                    .border(1.dp, BorderMist, RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "LOCAL HEALTH CONTEXT",
                        color = DeepTeal,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = SlateBody,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Never Uploaded",
                            color = SlateBody,
                            fontSize = 11.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                OutlinedTextField(
                    value = rawInput,
                    onValueChange = {
                        rawInput = it
                        viewModel.onHealthNotesChanged(it)
                    },
                    placeholder = {
                        Text(
                            "Enter medications, injuries, conditions (e.g. Mild asthma, lisinopril 20mg, left knee clicks on stairs, 5 hrs sleep)...",
                            color = MutedStone
                        )
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = DeepTeal,
                        unfocusedBorderColor = BorderMist,
                        focusedTextColor = CharcoalInk,
                        unfocusedTextColor = CharcoalInk,
                        focusedContainerColor = SoftMist,
                        unfocusedContainerColor = SoftMist
                    ),
                    shape = RoundedCornerShape(12.dp),
                    minLines = 4,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = {
                        viewModel.scrubAndBuildPlan(rawInput)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = DeepTeal,
                        contentColor = PureWhite
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isScrubbing || isGeneratingPlan) {
                        CircularProgressIndicator(
                            color = PureWhite,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Text(
                            text = "Scrub & Build Safe Plan",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        // Clinical Red-Flag Safety Alert (Circuit Breaker)
        activeVector?.let { vector ->
            if (vector.redFlagDetected) {
                item {
                    ClinicalRedFlagAlertCard(vector = vector)
                }
            } else {
                item {
                    PhiFirewallProofCard(
                        rawText = rawInput,
                        vector = vector,
                        vectorJson = json.encodeToString(vector),
                        isOffline = isOffline,
                        workoutPlan = workoutPlan,
                        resolvedCloudModel = resolvedCloudModel
                    )
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@Composable
fun ClinicalRedFlagAlertCard(vector: MovementConstraintVector) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(RoseWash, RoundedCornerShape(16.dp))
            .border(1.dp, RoseBorder, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Full-width clinical section header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.Warning,
                contentDescription = null,
                tint = ClinicalCrimson,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "CLINICAL RED-FLAG CIRCUIT BREAKER",
                color = ClinicalCrimson,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp
            )
        }

        // Clean BLOCKED · 0B SENT badge on its own line
        HybridAiBadge(type = BadgeType.RED_FLAG_SAFETY_STOP)

        Text(
            text = "Rest & Consult a Clinician",
            color = ClinicalCrimson,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold
        )

        Text(
            text = "Acute symptom cues were detected locally by ${vector.detectionSource} (${vector.redFlagReason ?: "Cardiovascular / respiratory distress"}). All workout generation is strictly blocked at the hardware boundary.",
            color = CharcoalInk,
            fontSize = 13.sp,
            lineHeight = 18.sp
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(PureWhite, RoundedCornerShape(10.dp))
                .border(1.dp, BorderMist, RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.Shield,
                        contentDescription = null,
                        tint = ForestEmerald,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Firewall Status:",
                        color = SlateBody,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Text(
                    text = "0 Bytes Sent · Local Stop",
                    color = ForestEmerald,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}

@Composable
fun PhiFirewallProofCard(
    rawText: String,
    vector: MovementConstraintVector,
    vectorJson: String,
    isOffline: Boolean,
    workoutPlan: WorkoutPlan? = null,
    resolvedCloudModel: String = AiModels.DEFAULT_CLOUD_MODEL
) {
    val isNano = vector.detectionSource.contains("Gemini Nano", ignoreCase = true)
    val cloudStateText = when {
        isOffline -> "Queued offline"
        workoutPlan?.isTemplateFallback == true || !workoutPlan?.cloudErrorMessage.isNullOrBlank() -> {
            val shortError = workoutPlan?.cloudErrorMessage?.take(28) ?: "cloud unavailable"
            "Not sent — cloud failed ($shortError)"
        }
        else -> "Sent to $resolvedCloudModel"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(PureWhite, RoundedCornerShape(16.dp))
            .border(1.dp, BorderMist, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    text = "PHI Firewall Proof Diff",
                    color = CharcoalInk,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Side-by-side local verification before cloud dispatch (${vector.localLatencyMs} ms)",
                    color = SlateBody,
                    fontSize = 12.sp,
                    maxLines = 2,
                    lineHeight = 16.sp
                )
            }
            HybridAiBadge(type = if (isNano) BadgeType.ON_DEVICE_NANO else BadgeType.LOCAL_RULES)
        }

        // Side-by-side cards
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Left: Never leaves RAM
            Column(
                modifier = Modifier
                    .weight(1f)
                    .background(SoftMist, RoundedCornerShape(12.dp))
                    .border(1.dp, BorderMist, RoundedCornerShape(12.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "NEVER LEAVES RAM",
                    color = ClinicalCrimson,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    text = "0 Bytes Sent",
                    color = SlateBody,
                    fontSize = 10.sp,
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    text = rawText,
                    color = CharcoalInk,
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Redacted: ${vector.redactedTagCount} entities",
                    color = ForestEmerald,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            // Right: Scrubbed JSON
            Column(
                modifier = Modifier
                    .weight(1f)
                    .background(SoftMist, RoundedCornerShape(12.dp))
                    .border(1.dp, BorderMist, RoundedCornerShape(12.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "SCRUBBED JSON",
                    color = RoyalCobalt,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    text = cloudStateText,
                    color = SlateBody,
                    fontSize = 10.sp,
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    text = vectorJson.take(220) + "...",
                    color = CharcoalInk,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    lineHeight = 13.sp
                )
            }
        }

        // Summary Pill
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(MintWash, RoundedCornerShape(8.dp))
                .border(1.dp, MintBorder, RoundedCornerShape(8.dp))
                .padding(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    tint = ForestEmerald,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "ZERO drug names or diagnoses transmitted. Local latency: ${vector.localLatencyMs} ms.",
                    color = ForestEmerald,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
