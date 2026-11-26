package com.example.biobridge.ui.components

import android.app.Activity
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.biobridge.ui.theme.BorderMist
import com.example.biobridge.ui.theme.CharcoalInk
import com.example.biobridge.ui.theme.ClinicalCrimson
import com.example.biobridge.ui.theme.DeepTeal
import com.example.biobridge.ui.theme.ForestEmerald
import com.example.biobridge.ui.theme.PureWhite
import com.example.biobridge.ui.theme.SlateBody
import com.example.biobridge.ui.theme.SoftMist

@Composable
fun AuthUpgradeDialog(
    onDismiss: () -> Unit,
    onContinueWithGoogle: (Activity) -> Unit,
    onCreateAccountWithEmail: (String, String) -> Unit,
    onSignInWithEmail: (String, String) -> Unit,
    onSignOut: () -> Unit,
    isAnonymous: Boolean,
    currentEmail: String?,
    isLoading: Boolean,
    errorMessage: String?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Create Account, 1 = Log In
    var emailInput by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }

    val modalTitle = if (isAnonymous) {
        if (selectedTab == 0) "Link & Upgrade Account" else "Log In to BioBridge"
    } else {
        "Account Profile"
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = PureWhite,
            border = androidx.compose.foundation.BorderStroke(1.dp, BorderMist),
            modifier = modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header
                Column {
                    Text(
                        text = modalTitle,
                        color = CharcoalInk,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = if (isAnonymous) "Sync workout plans across web & phone" else "Authenticated session",
                        color = SlateBody,
                        fontSize = 12.sp,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                if (!isAnonymous && !currentEmail.isNullOrBlank()) {
                    // Logged in state
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(SoftMist, RoundedCornerShape(12.dp))
                            .border(1.dp, BorderMist, RoundedCornerShape(12.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "SIGNED IN AS",
                            color = ForestEmerald,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = currentEmail,
                            color = CharcoalInk,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Button(
                        onClick = onSignOut,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SoftMist,
                            contentColor = ClinicalCrimson
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Sign Out & Return to Guest Mode",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                } else {
                    // Google Sign-In Button
                    Button(
                        onClick = {
                            (context as? Activity)?.let { onContinueWithGoogle(it) }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SoftMist,
                            contentColor = CharcoalInk
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, BorderMist, RoundedCornerShape(12.dp))
                    ) {
                        Text(
                            text = "Continue with Google",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    // Divider
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(1.dp)
                                .background(BorderMist)
                        )
                        Text(
                            text = "  OR WITH EMAIL  ",
                            color = SlateBody,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(1.dp)
                                .background(BorderMist)
                        )
                    }

                    // Tabs: Create Account vs Log In
                    TabRow(
                        selectedTabIndex = selectedTab,
                        containerColor = PureWhite,
                        contentColor = DeepTeal,
                        indicator = { tabPositions ->
                            TabRowDefaults.SecondaryIndicator(
                                Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                                color = DeepTeal
                            )
                        }
                    ) {
                        Tab(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            text = {
                                Text(
                                    "Create Account",
                                    color = if (selectedTab == 0) DeepTeal else SlateBody,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        )
                        Tab(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            text = {
                                Text(
                                    "Log In",
                                    color = if (selectedTab == 1) DeepTeal else SlateBody,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        )
                    }

                    OutlinedTextField(
                        value = emailInput,
                        onValueChange = { emailInput = it },
                        label = { Text("Email Address") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = DeepTeal,
                            unfocusedBorderColor = BorderMist,
                            focusedTextColor = CharcoalInk,
                            unfocusedTextColor = CharcoalInk,
                            focusedContainerColor = SoftMist,
                            unfocusedContainerColor = SoftMist
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = passwordInput,
                        onValueChange = { passwordInput = it },
                        label = { Text("Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = DeepTeal,
                            unfocusedBorderColor = BorderMist,
                            focusedTextColor = CharcoalInk,
                            unfocusedTextColor = CharcoalInk,
                            focusedContainerColor = SoftMist,
                            unfocusedContainerColor = SoftMist
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (!errorMessage.isNullOrBlank()) {
                        Text(
                            text = errorMessage,
                            color = ClinicalCrimson,
                            fontSize = 12.sp
                        )
                    }

                    Button(
                        onClick = {
                            if (emailInput.isNotBlank() && passwordInput.isNotBlank()) {
                                if (selectedTab == 0) {
                                    onCreateAccountWithEmail(emailInput.trim(), passwordInput.trim())
                                } else {
                                    onSignInWithEmail(emailInput.trim(), passwordInput.trim())
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = DeepTeal,
                            contentColor = PureWhite
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                color = PureWhite,
                                strokeWidth = 2.dp,
                                modifier = Modifier.height(20.dp)
                            )
                        } else {
                            Text(
                                text = if (selectedTab == 0) "Create & Link Account" else "Sign In",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                // Close Action
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onDismiss)
                        .padding(vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Dismiss",
                        color = SlateBody,
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}
