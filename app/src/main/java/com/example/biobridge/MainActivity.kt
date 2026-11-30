package com.example.biobridge

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.biobridge.ui.components.AuthUpgradeDialog
import com.example.biobridge.ui.components.ProfilePill
import com.example.biobridge.ui.components.TelemetryHudSheet
import com.example.biobridge.ui.components.TelemetryPill
import com.example.biobridge.ui.screens.HealthVaultScreen
import com.example.biobridge.ui.screens.TodayReadinessScreen
import com.example.biobridge.ui.screens.WeeklyPlanScreen
import com.example.biobridge.ui.theme.AlabasterBg
import com.example.biobridge.ui.theme.BioBridgeTheme
import com.example.biobridge.ui.theme.BorderMist
import com.example.biobridge.ui.theme.CharcoalInk
import com.example.biobridge.ui.theme.DeepTeal
import com.example.biobridge.ui.theme.MintWash
import com.example.biobridge.ui.theme.MutedStone
import com.example.biobridge.ui.theme.PureWhite
import com.example.biobridge.ui.theme.SlateBody
import com.example.biobridge.ui.viewmodel.BioBridgeViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: BioBridgeViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            BioBridgeTheme {
                MainAppScaffold(viewModel = viewModel)
            }
        }
    }
}

@Composable
fun MainAppScaffold(viewModel: BioBridgeViewModel) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Today, 1 = Vault, 2 = Plan
    var showHudSheet by remember { mutableStateOf(false) }
    var showAuthDialog by remember { mutableStateOf(false) }

    val currentUser by viewModel.currentUser.collectAsState()
    val localCount by viewModel.localInferenceCount.collectAsState()
    val cloudCount by viewModel.cloudInferenceCount.collectAsState()
    val isOffline by viewModel.isOffline.collectAsState()
    val isSimulatedOffline by viewModel.isSimulatedOffline.collectAsState()
    val nanoStatus by viewModel.nanoStatus.collectAsState()
    val nanoModelName by viewModel.nanoModelName.collectAsState()
    val nanoDownloadProgress by viewModel.nanoDownloadProgress.collectAsState()
    val remoteConfig by viewModel.remoteConfig.collectAsState()
    val telemetryLogs by viewModel.telemetryLogs.collectAsState()
    val diagnosticResults by viewModel.diagnosticResults.collectAsState()
    val isRunningDiagnostics by viewModel.isRunningDiagnostics.collectAsState()
    val authLoading by viewModel.authLoading.collectAsState()
    val authError by viewModel.authErrorMessage.collectAsState()
    val resolvedCloudModel by viewModel.resolvedCloudModel.collectAsState()

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = AlabasterBg,
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(AlabasterBg)
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f).padding(end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_biobridge_brand_logo),
                            contentDescription = "BioBridge Logo",
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(7.dp))
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "BioBridge",
                                color = CharcoalInk,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                            Text(
                                text = "Zero-Leak Adaptive Fitness",
                                color = SlateBody,
                                fontSize = 10.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ProfilePill(
                            email = currentUser?.email,
                            isAnonymous = currentUser?.isAnonymous ?: true,
                            onClick = { showAuthDialog = true }
                        )

                        TelemetryPill(
                            localCount = localCount,
                            cloudCount = cloudCount,
                            isOffline = isOffline,
                            onClick = { showHudSheet = true }
                        )
                    }
                }
            }
        },
        bottomBar = {
            NavigationBar(
                containerColor = PureWhite,
                tonalElevation = 8.dp,
                modifier = Modifier.border(
                    width = 1.dp,
                    color = BorderMist,
                    shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
                )
            ) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = {
                        Icon(
                            imageVector = Icons.Outlined.Bolt,
                            contentDescription = "Today",
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    label = {
                        Text(
                            "Today / Readiness",
                            fontSize = 11.sp,
                            fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = DeepTeal,
                        selectedTextColor = DeepTeal,
                        indicatorColor = MintWash,
                        unselectedIconColor = MutedStone,
                        unselectedTextColor = MutedStone
                    )
                )

                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = "Health Vault",
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    label = {
                        Text(
                            "Health Vault",
                            fontSize = 11.sp,
                            fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = DeepTeal,
                        selectedTextColor = DeepTeal,
                        indicatorColor = MintWash,
                        unselectedIconColor = MutedStone,
                        unselectedTextColor = MutedStone
                    )
                )

                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = {
                        Icon(
                            imageVector = Icons.Outlined.CalendarMonth,
                            contentDescription = "Weekly Plan",
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    label = {
                        Text(
                            "Weekly Plan",
                            fontSize = 11.sp,
                            fontWeight = if (selectedTab == 2) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = DeepTeal,
                        selectedTextColor = DeepTeal,
                        indicatorColor = MintWash,
                        unselectedIconColor = MutedStone,
                        unselectedTextColor = MutedStone
                    )
                )
            }
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            when (selectedTab) {
                0 -> TodayReadinessScreen(
                    viewModel = viewModel,
                    onNavigateToVault = { selectedTab = 1 }
                )
                1 -> HealthVaultScreen(
                    viewModel = viewModel
                )
                2 -> WeeklyPlanScreen(
                    viewModel = viewModel,
                    onNavigateToVault = { selectedTab = 1 }
                )
            }
        }

        // Hybrid Telemetry HUD Bottom Sheet
        if (showHudSheet) {
            TelemetryHudSheet(
                onDismiss = { showHudSheet = false },
                nanoStatus = nanoStatus,
                nanoModelName = nanoModelName,
                nanoDownloadProgress = nanoDownloadProgress,
                onDownloadNano = { viewModel.retryOrDownloadNano() },
                isOffline = isOffline,
                isSimulatedOffline = isSimulatedOffline,
                onToggleSimulateOffline = { viewModel.toggleSimulateOffline(it) },
                config = remoteConfig,
                onSyncConfig = { viewModel.syncRemoteConfig() },
                telemetryLogs = telemetryLogs,
                diagnosticResults = diagnosticResults,
                isRunningDiagnostics = isRunningDiagnostics,
                onRunDiagnostics = { viewModel.runDiagnostics() },
                resolvedCloudModel = resolvedCloudModel
            )
        }

        // Auth Upgrade Dialog
        if (showAuthDialog) {
            AuthUpgradeDialog(
                onDismiss = { showAuthDialog = false },
                onContinueWithGoogle = { activity -> viewModel.signInWithGoogle(activity) },
                onCreateAccountWithEmail = { email, pass -> viewModel.createAccountWithEmail(email, pass) },
                onSignInWithEmail = { email, pass -> viewModel.signInWithEmail(email, pass) },
                onSignOut = {
                    viewModel.signOut()
                    showAuthDialog = false
                },
                isAnonymous = currentUser?.isAnonymous ?: true,
                currentEmail = currentUser?.email,
                isLoading = authLoading,
                errorMessage = authError
            )
        }
    }
}
