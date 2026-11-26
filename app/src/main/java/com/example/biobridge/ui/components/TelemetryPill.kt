package com.example.biobridge.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.biobridge.ui.theme.BorderMist
import com.example.biobridge.ui.theme.CharcoalInk
import com.example.biobridge.ui.theme.DeepTeal
import com.example.biobridge.ui.theme.ForestEmerald
import com.example.biobridge.ui.theme.MutedStone
import com.example.biobridge.ui.theme.RoyalCobalt
import com.example.biobridge.ui.theme.SoftMist

@Composable
fun TelemetryPill(
    localCount: Long,
    cloudCount: Long,
    isOffline: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .background(SoftMist, RoundedCornerShape(20.dp))
            .border(1.dp, BorderMist, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Outlined.Bolt,
            contentDescription = "On-Device Inference",
            tint = ForestEmerald,
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = "$localCount",
            color = ForestEmerald,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false
        )
        Text(
            text = "|",
            color = MutedStone.copy(alpha = 0.6f),
            fontSize = 11.sp,
            maxLines = 1,
            softWrap = false
        )
        Icon(
            imageVector = Icons.Outlined.Cloud,
            contentDescription = "Cloud Inference",
            tint = if (isOffline) MutedStone else RoyalCobalt,
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = if (isOffline) "0" else "$cloudCount",
            color = if (isOffline) MutedStone else RoyalCobalt,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
fun ProfilePill(
    email: String?,
    isAnonymous: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val label = when {
        isAnonymous -> "Guest"
        !email.isNullOrBlank() -> email.substringBefore("@").take(10)
        else -> "Athlete"
    }

    Row(
        modifier = modifier
            .background(SoftMist, RoundedCornerShape(20.dp))
            .border(1.dp, BorderMist, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Outlined.Person,
            contentDescription = "User Profile",
            tint = DeepTeal,
            modifier = Modifier.size(13.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            color = CharcoalInk,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false
        )
    }
}
