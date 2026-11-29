package com.example.biobridge.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.biobridge.data.model.ExerciseItem
import com.example.biobridge.data.model.GroundingSource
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
import com.example.biobridge.ui.theme.PureWhite
import com.example.biobridge.ui.theme.RoyalCobalt
import com.example.biobridge.ui.theme.SkyBorder
import com.example.biobridge.ui.theme.SkyWash
import com.example.biobridge.ui.theme.SlateBody
import com.example.biobridge.ui.theme.SoftMist
import com.example.biobridge.ui.viewmodel.BioBridgeViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WeeklyPlanScreen(
    viewModel: BioBridgeViewModel,
    onNavigateToVault: () -> Unit,
    modifier: Modifier = Modifier
) {
    val plan by viewModel.workoutPlan.collectAsState()
    val isOffline by viewModel.isOffline.collectAsState()
    val context = LocalContext.current

    val isActuallyDraft = plan?.isOnDeviceDraft == true ||
        plan?.cloudModelUsed?.contains("draft", ignoreCase = true) == true
    val isActuallyFallback = plan?.isTemplateFallback == true ||
        plan?.cloudModelUsed?.contains("Template", ignoreCase = true) == true ||
        plan?.cloudModelUsed?.contains("Cloud call failed", ignoreCase = true) == true

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(AlabasterBg)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(8.dp))
            // Screen Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = "Grounded Adaptive Plan",
                        color = CharcoalInk,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = when {
                            isActuallyDraft -> "Brain 2 · On-Device Gemini Nano Draft"
                            isActuallyFallback -> "Brain 2 · Offline Template (Cloud call failed)"
                            else -> "Brain 2 · Cloud Gemini + Google Search Grounding"
                        },
                        color = SlateBody,
                        fontSize = 12.sp,
                        maxLines = 2,
                        lineHeight = 16.sp
                    )
                }
                when {
                    isActuallyDraft -> HybridAiBadge(type = BadgeType.ON_DEVICE_DRAFT)
                    isActuallyFallback -> HybridAiBadge(type = BadgeType.CLOUD_FAILED_TEMPLATE)
                    else -> HybridAiBadge(type = BadgeType.IN_CLOUD_GEMINI)
                }
            }
        }

        // Offline Cached Indicator
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (isOffline) AmberWash else MintWash, RoundedCornerShape(10.dp))
                    .border(1.dp, if (isOffline) AmberBorder else MintBorder, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CloudDone,
                            contentDescription = null,
                            tint = if (isOffline) BurntAmber else ForestEmerald,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isOffline) "Offline Persistent Cache Active" else "Cached locally · Airplane Mode Ready",
                            color = if (isOffline) BurntAmber else ForestEmerald,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                    Box(
                        modifier = Modifier
                            .background(PureWhite, RoundedCornerShape(6.dp))
                            .border(1.dp, if (isOffline) AmberBorder else MintBorder, RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = if (isOffline) "Offline" else "Synced",
                            color = if (isOffline) BurntAmber else ForestEmerald,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        // Plan Summary Card
        plan?.let { currentPlan ->
            val isCurrentDraft = currentPlan.isOnDeviceDraft ||
                currentPlan.cloudModelUsed.contains("draft", ignoreCase = true)
            val isCurrentFallback = currentPlan.isTemplateFallback ||
                currentPlan.cloudModelUsed.contains("Template", ignoreCase = true) ||
                currentPlan.cloudModelUsed.contains("Cloud call failed", ignoreCase = true)

            if (isCurrentDraft) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MintWash, RoundedCornerShape(10.dp))
                            .border(1.dp, MintBorder, RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.Bolt,
                                contentDescription = null,
                                tint = ForestEmerald,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "On-device draft · will be re-grounded online",
                                color = ForestEmerald,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            } else if (isCurrentFallback) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(AmberWash, RoundedCornerShape(10.dp))
                            .border(1.dp, AmberBorder, RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Warning,
                                    contentDescription = null,
                                    tint = BurntAmber,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Template plan — cloud unavailable",
                                    color = BurntAmber,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (!currentPlan.cloudErrorMessage.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = currentPlan.cloudErrorMessage,
                                    color = BurntAmber,
                                    fontSize = 11.sp,
                                    lineHeight = 15.sp
                                )
                            }
                        }
                    }
                }
            } else if (currentPlan.isUngrounded) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(AmberWash, RoundedCornerShape(10.dp))
                            .border(1.dp, AmberBorder, RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Warning,
                                contentDescription = null,
                                tint = BurntAmber,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Ungrounded plan — Google Search grounding unavailable",
                                color = BurntAmber,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PureWhite, RoundedCornerShape(16.dp))
                        .border(1.dp, BorderMist, RoundedCornerShape(16.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = currentPlan.weekTitle,
                        color = CharcoalInk,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = currentPlan.summary,
                        color = SlateBody,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                    Text(
                        text = "Engine / Model: ${currentPlan.cloudModelUsed}",
                        color = SlateBody,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )

                    // Clickable Google Search Grounding Sources (or explicit absence)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "CLINICAL EXERCISE-SCIENCE CITATIONS (GROUNDING):",
                        color = if (currentPlan.groundingSources.isNotEmpty()) RoyalCobalt else SlateBody,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    )

                    if (currentPlan.groundingSources.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            currentPlan.groundingSources.forEach { source ->
                                GroundingSourceChip(source = source) {
                                    try {
                                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(source.uri))
                                        context.startActivity(intent)
                                    } catch (e: Exception) {
                                        // Ignore if no browser intent handler
                                    }
                                }
                            }
                        }
                    } else {
                        Text(
                            text = "No grounding citations returned",
                            color = SlateBody,
                            fontSize = 12.sp,
                            fontStyle = FontStyle.Italic
                        )
                    }

                    if (!currentPlan.searchEntryPointContent.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(SkyWash, RoundedCornerShape(8.dp))
                                .border(1.dp, SkyBorder, RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Outlined.Search,
                                    contentDescription = null,
                                    tint = RoyalCobalt,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Google Search Suggestions: ${currentPlan.searchEntryPointContent}",
                                    color = RoyalCobalt,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }

            // Routine Days
            items(currentPlan.days) { day ->
                PlanDayCard(day = day)
            }
        } ?: run {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PureWhite, RoundedCornerShape(16.dp))
                        .border(1.dp, BorderMist, RoundedCornerShape(16.dp))
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "No Plan Generated Yet",
                        color = CharcoalInk,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Visit the Health Vault tab and tap 'Scrub & Build Safe Plan' to generate your grounded 4-day adaptive routine.",
                        color = SlateBody,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 18.sp
                    )
                    Button(
                        onClick = onNavigateToVault,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = DeepTeal,
                            contentColor = PureWhite
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = "Open Health Vault",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@Composable
fun GroundingSourceChip(source: GroundingSource, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .background(SkyWash, RoundedCornerShape(8.dp))
            .border(1.dp, SkyBorder, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Outlined.OpenInNew,
                contentDescription = null,
                tint = RoyalCobalt,
                modifier = Modifier.size(12.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = source.title.take(30) + if (source.title.length > 30) "..." else "",
                color = RoyalCobalt,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
fun PlanDayCard(day: WorkoutDay) {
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
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    text = day.dayName,
                    color = CharcoalInk,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    lineHeight = 19.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = day.focus,
                    color = SlateBody,
                    fontSize = 12.sp,
                    maxLines = 2,
                    lineHeight = 16.sp
                )
            }
            Box(
                modifier = Modifier
                    .background(MintWash, RoundedCornerShape(8.dp))
                    .border(1.dp, MintBorder, RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "${day.originalDurationMinutes} min · ${day.intensity}",
                    color = ForestEmerald,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            day.exercises.forEach { ex ->
                PlanExerciseRowItem(exercise = ex)
            }
        }
    }
}

@Composable
fun PlanExerciseRowItem(exercise: ExerciseItem) {
    val setLabel = if (exercise.sets == 1) "1 set" else "${exercise.sets} sets"
    val formattedDuration = exercise.repsOrDuration.replace("mins", "min")

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(PureWhite, RoundedCornerShape(10.dp))
            .border(1.dp, BorderMist, RoundedCornerShape(10.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Exercise name
        Text(
            text = exercise.name,
            color = CharcoalInk,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2
        )

        // Sets / Reps Pill on dedicated sub-row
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
