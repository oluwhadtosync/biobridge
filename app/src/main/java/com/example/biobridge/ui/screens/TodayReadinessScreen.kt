package com.example.biobridge.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.biobridge.data.model.DailyCheckIn
import com.example.biobridge.data.model.ExerciseItem
import com.example.biobridge.data.model.JudgePreset
import com.example.biobridge.data.model.WorkoutDay
import com.example.biobridge.ui.components.BadgeType
import com.example.biobridge.ui.components.HybridAiBadge
import com.example.biobridge.ui.theme.AlabasterBg
import com.example.biobridge.ui.theme.AmberBorder
import com.example.biobridge.ui.theme.AmberWash
import com.example.biobridge.ui.theme.BorderMist
import com.example.biobridge.ui.theme.BurntAmber
import com.example.biobridge.ui.theme.CharcoalInk
import com.example.biobridge.ui.theme.DeepTeal
import com.example.biobridge.ui.theme.ForestEmerald
import com.example.biobridge.ui.theme.MintBorder
import com.example.biobridge.ui.theme.MintWash
import com.example.biobridge.ui.theme.MutedStone
import com.example.biobridge.ui.theme.PureWhite
import com.example.biobridge.ui.theme.RoyalCobalt
import com.example.biobridge.ui.theme.SkyBorder
import com.example.biobridge.ui.theme.SkyWash
import com.example.biobridge.ui.theme.SlateBody
import com.example.biobridge.ui.theme.SoftMist
import com.example.biobridge.ui.viewmodel.BioBridgeViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TodayReadinessScreen(
    viewModel: BioBridgeViewModel,
    onNavigateToVault: () -> Unit,
    modifier: Modifier = Modifier
) {
    val checkIn by viewModel.latestCheckIn.collectAsState()
    val todayDay by viewModel.todayAdaptedDay.collectAsState()
    val isEvaluating by viewModel.isEvaluatingReadiness.collectAsState()
    val nanoStatus by viewModel.nanoStatus.collectAsState()
    val nanoDownloadProgress by viewModel.nanoDownloadProgress.collectAsState()
    val coachExplanation by viewModel.coachExplanation.collectAsState()
    val isGeneratingCoach by viewModel.isGeneratingCoachExplanation.collectAsState()

    var sleepHours by remember { mutableFloatStateOf(checkIn?.sleepHours ?: 7.0f) }
    var sorenessLevel by remember { mutableIntStateOf(checkIn?.sorenessLevel ?: 3) }
    var energyLevel by remember { mutableIntStateOf(checkIn?.energyLevel ?: 7) }
    var flareNote by remember { mutableStateOf(checkIn?.flareNote ?: "") }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(AlabasterBg)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(8.dp))
            DisclaimerCard()
        }

        // Gemini Nano Model Download Banner (when downloading)
        if (nanoStatus.startsWith("DOWNLOADING")) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MintWash, RoundedCornerShape(12.dp))
                        .border(1.dp, MintBorder, RoundedCornerShape(12.dp))
                        .padding(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f).padding(end = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = ForestEmerald
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Downloading Gemini Nano… on-device AI available soon",
                                    color = ForestEmerald,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = nanoDownloadProgress?.let { "$it%" } ?: "",
                                color = ForestEmerald,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        nanoDownloadProgress?.let { progress ->
                            LinearProgressIndicator(
                                progress = { progress / 100f },
                                modifier = Modifier.fillMaxWidth().height(4.dp),
                                color = ForestEmerald,
                                trackColor = BorderMist
                            )
                        }
                    }
                }
            }
        }

        // Judge Quick-Fill Chips
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "JUDGE QUICK-FILL TEST PRESETS",
                        color = DeepTeal,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    )
                    Text(
                        text = "1-Tap Evaluation",
                        color = SlateBody,
                        fontSize = 11.sp
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    JudgePreset.PRESETS.forEach { preset ->
                        Box(
                            modifier = Modifier
                                .background(PureWhite, RoundedCornerShape(10.dp))
                                .border(1.dp, BorderMist, RoundedCornerShape(10.dp))
                                .clickable {
                                    viewModel.applyJudgePreset(preset)
                                    if (preset.title == "Low Sleep Flare") {
                                        sleepHours = 4.0f
                                        sorenessLevel = 8
                                        energyLevel = 3
                                        flareNote = "Full body stiffness and chronic fatigue"
                                        viewModel.submitDailyCheckIn(4.0f, 8, 3, flareNote)
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Outlined.Science,
                                    contentDescription = null,
                                    tint = DeepTeal,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = preset.title,
                                    color = CharcoalInk,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }

        // Morning Readiness Check-In Card (Brain 1B · ONLY_ON_DEVICE)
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
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "Morning Readiness Gatekeeper",
                            color = CharcoalInk,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            lineHeight = 20.sp
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Brain 1B · Evaluates recovery score completely offline",
                            color = SlateBody,
                            fontSize = 12.sp,
                            maxLines = 2,
                            lineHeight = 16.sp
                        )
                    }
                    HybridAiBadge(type = BadgeType.ON_DEVICE_NANO)
                }

                // Sleep Slider
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Sleep Duration", color = CharcoalInk, fontSize = 13.sp)
                        Text(
                            text = "${String.format("%.1f", sleepHours)} hrs",
                            color = DeepTeal,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Slider(
                        value = sleepHours,
                        onValueChange = { sleepHours = it },
                        valueRange = 3f..10f,
                        steps = 13,
                        thumb = {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .background(DeepTeal, CircleShape)
                                    .border(2.dp, PureWhite, CircleShape)
                            )
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = DeepTeal,
                            activeTrackColor = DeepTeal,
                            inactiveTrackColor = SoftMist
                        )
                    )
                }

                // Soreness Slider
                Column {
                    val sorenessColor = if (sorenessLevel > 6) BurntAmber else DeepTeal
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Muscle & Joint Soreness", color = CharcoalInk, fontSize = 13.sp)
                        Text(
                            text = "$sorenessLevel / 10",
                            color = sorenessColor,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Slider(
                        value = sorenessLevel.toFloat(),
                        onValueChange = { sorenessLevel = it.toInt() },
                        valueRange = 1f..10f,
                        steps = 8,
                        thumb = {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .background(sorenessColor, CircleShape)
                                    .border(2.dp, PureWhite, CircleShape)
                            )
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = sorenessColor,
                            activeTrackColor = sorenessColor,
                            inactiveTrackColor = SoftMist
                        )
                    )
                }

                // Energy Slider
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Morning Energy", color = CharcoalInk, fontSize = 13.sp)
                        Text(
                            text = "$energyLevel / 10",
                            color = DeepTeal,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Slider(
                        value = energyLevel.toFloat(),
                        onValueChange = { energyLevel = it.toInt() },
                        valueRange = 1f..10f,
                        steps = 8,
                        thumb = {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .background(DeepTeal, CircleShape)
                                    .border(2.dp, PureWhite, CircleShape)
                            )
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = DeepTeal,
                            activeTrackColor = DeepTeal,
                            inactiveTrackColor = SoftMist
                        )
                    )
                }

                // Optional Flare Note
                OutlinedTextField(
                    value = flareNote,
                    onValueChange = { flareNote = it },
                    placeholder = {
                        Text(
                            "Optional symptom note (e.g. knee feels stiff today)...",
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
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 2
                )

                // Log Check-In CTA Button
                Button(
                    onClick = {
                        viewModel.submitDailyCheckIn(sleepHours, sorenessLevel, energyLevel, flareNote)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = DeepTeal,
                        contentColor = PureWhite
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isEvaluating) {
                        CircularProgressIndicator(
                            color = PureWhite,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Text(
                            text = "Compute Local Readiness",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                // Current Check-In Result
                checkIn?.let { current ->
                    ReadinessResultBadge(checkIn = current)
                }
            }
        }

        // Today's Dynamically Scaled Workout Card
        item {
            todayDay?.let { day ->
                TodayWorkoutCard(day = day, checkIn = checkIn)
            }
        }

        // Coach Explanation Card (Non-PHI · PREFER_ON_DEVICE)
        item {
            CoachExplanationCard(
                explanation = coachExplanation,
                isLoading = isGeneratingCoach,
                onGenerate = { viewModel.generateCoachExplanation() }
            )
        }

        item {
            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@Composable
fun DisclaimerCard() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(AmberWash, RoundedCornerShape(12.dp))
            .border(1.dp, AmberBorder, RoundedCornerShape(12.dp))
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = null,
                tint = BurntAmber,
                modifier = Modifier.size(18.dp).padding(top = 1.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "NON-MEDICAL FITNESS DISCLAIMER",
                    color = BurntAmber,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp
                )
                Text(
                    text = "BioBridge is an adaptive movement coach and privacy firewall, not a clinical diagnostic tool. Movement constraints are dynamically derived to minimize joint and respiratory strain; consult your healthcare provider before physical activity.",
                    color = CharcoalInk,
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )
            }
        }
    }
}

@Composable
fun ReadinessResultBadge(checkIn: DailyCheckIn) {
    val isScaled = checkIn.isScaledDown
    val scoreColor = if (checkIn.readinessScore < 60) BurntAmber else ForestEmerald

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(SoftMist, RoundedCornerShape(12.dp))
            .border(1.dp, BorderMist, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "TODAY'S READINESS SCORE",
                color = SlateBody,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${checkIn.readinessScore} / 100",
                color = scoreColor,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }
        Text(
            text = checkIn.scaleReason,
            color = CharcoalInk,
            fontSize = 12.sp
        )
        if (isScaled) {
            Text(
                text = "✓ Brain 1B has dynamically scaled down today's workout in RAM.",
                color = ForestEmerald,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun TodayWorkoutCard(day: WorkoutDay, checkIn: DailyCheckIn?) {
    val isScaled = checkIn?.isScaledDown == true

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
            Text(
                text = "Today's Adaptive Routine",
                color = CharcoalInk,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                lineHeight = 20.sp,
                modifier = Modifier.weight(1f).padding(end = 8.dp)
            )
            Box(
                modifier = Modifier
                    .background(if (isScaled) AmberWash else MintWash, RoundedCornerShape(8.dp))
                    .border(1.dp, if (isScaled) AmberBorder else MintBorder, RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = if (isScaled) "${day.adaptedDurationMinutes} min (Scaled Down)" else "${day.adaptedDurationMinutes} min",
                    color = if (isScaled) BurntAmber else ForestEmerald,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        Text(
            text = day.dayName,
            color = DeepTeal,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            lineHeight = 18.sp
        )

        Text(
            text = day.focus,
            color = SlateBody,
            fontSize = 13.sp
        )

        // Exercise Items
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            day.exercises.forEach { ex ->
                ExerciseRowItem(exercise = ex)
            }
        }

        // Safety Adaptations
        if (day.safetyAdaptations.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SoftMist, RoundedCornerShape(10.dp))
                    .border(1.dp, BorderMist, RoundedCornerShape(10.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "SAFETY CONSTRAINTS ENFORCED:",
                    color = SlateBody,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
                day.safetyAdaptations.forEach { adapt ->
                    Text(
                        text = "• $adapt",
                        color = CharcoalInk,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}

@Composable
fun ExerciseRowItem(exercise: ExerciseItem) {
    val setLabel = if (exercise.sets == 1) "1 set" else "${exercise.sets} sets"

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(PureWhite, RoundedCornerShape(10.dp))
            .border(1.dp, BorderMist, RoundedCornerShape(10.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Exercise name on top row
        Text(
            text = exercise.name,
            color = CharcoalInk,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2
        )

        // Sets / Reps Pill on dedicated sub-row
        val formattedDuration = exercise.repsOrDuration.replace("mins", "min")
        Box(
            modifier = Modifier
                .background(MintWash, RoundedCornerShape(6.dp))
                .border(1.dp, MintBorder, RoundedCornerShape(6.dp))
                .padding(horizontal = 8.dp, vertical = 2.dp)
        ) {
            Text(
                text = "$setLabel × $formattedDuration",
                color = ForestEmerald,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false
            )
        }

        // Safety Note
        Row(verticalAlignment = Alignment.Top) {
            Icon(
                imageVector = Icons.Outlined.Shield,
                contentDescription = null,
                tint = SlateBody,
                modifier = Modifier.size(14.dp).padding(top = 1.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = exercise.jointSafetyNote,
                color = SlateBody,
                fontSize = 11.sp
            )
        }

        // Recovery Tip
        if (exercise.recoveryTip.isNotBlank()) {
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    imageVector = Icons.Outlined.Lightbulb,
                    contentDescription = null,
                    tint = SlateBody,
                    modifier = Modifier.size(14.dp).padding(top = 1.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = exercise.recoveryTip,
                    color = SlateBody,
                    fontSize = 11.sp
                )
            }
        }
    }
}

@Composable
fun CoachExplanationCard(
    explanation: String?,
    isLoading: Boolean,
    onGenerate: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(PureWhite, RoundedCornerShape(16.dp))
            .border(1.dp, BorderMist, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    text = "Coach Insight",
                    color = CharcoalInk,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Text(
                    text = "Brain 3 · PREFER_ON_DEVICE (SDK Auto-Select)",
                    color = SlateBody,
                    fontSize = 11.sp,
                    maxLines = 1
                )
            }
            Box(
                modifier = Modifier
                    .background(SkyWash, RoundedCornerShape(6.dp))
                    .border(1.dp, SkyBorder, RoundedCornerShape(6.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "PREFER_ON_DEVICE",
                    color = RoyalCobalt,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (explanation != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SoftMist, RoundedCornerShape(10.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Outlined.Lightbulb,
                    contentDescription = null,
                    tint = DeepTeal,
                    modifier = Modifier.size(18.dp).padding(top = 1.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = explanation,
                    color = CharcoalInk,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
            }
        }

        Button(
            onClick = onGenerate,
            colors = ButtonDefaults.buttonColors(
                containerColor = DeepTeal,
                contentColor = PureWhite
            ),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    color = PureWhite,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(16.dp)
                )
            } else {
                Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (explanation == null) "Ask Coach AI (PREFER_ON_DEVICE)" else "Refresh Coach Insight",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            }
        }
    }
}
