package com.example.biobridge.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.biobridge.ui.theme.AmberBorder
import com.example.biobridge.ui.theme.AmberWash
import com.example.biobridge.ui.theme.BorderMist
import com.example.biobridge.ui.theme.BurntAmber
import com.example.biobridge.ui.theme.ClinicalCrimson
import com.example.biobridge.ui.theme.ForestEmerald
import com.example.biobridge.ui.theme.MintBorder
import com.example.biobridge.ui.theme.MintWash
import com.example.biobridge.ui.theme.MutedStone
import com.example.biobridge.ui.theme.RoseBorder
import com.example.biobridge.ui.theme.RoseWash
import com.example.biobridge.ui.theme.RoyalCobalt
import com.example.biobridge.ui.theme.SkyBorder
import com.example.biobridge.ui.theme.SkyWash
import com.example.biobridge.ui.theme.SoftMist

enum class BadgeType {
    ON_DEVICE_NANO,
    ON_DEVICE_DRAFT,
    IN_CLOUD_GEMINI,
    LOCAL_RULE_FALLBACK,
    LOCAL_RULES,
    WARNING_SCALED_DOWN,
    RED_FLAG_SAFETY_STOP,
    CLOUD_FAILED_TEMPLATE
}

@Composable
fun HybridAiBadge(
    type: BadgeType,
    modifier: Modifier = Modifier,
    customLabel: String? = null
) {
    val style = when (type) {
        BadgeType.ON_DEVICE_NANO -> BadgeStyle(
            MintWash,
            ForestEmerald,
            MintBorder,
            "ON_DEVICE · Gemini Nano"
        )
        BadgeType.ON_DEVICE_DRAFT -> BadgeStyle(
            MintWash,
            ForestEmerald,
            MintBorder,
            "ON_DEVICE · Draft"
        )
        BadgeType.IN_CLOUD_GEMINI -> BadgeStyle(
            SkyWash,
            RoyalCobalt,
            SkyBorder,
            "IN_CLOUD · Gemini"
        )
        BadgeType.LOCAL_RULE_FALLBACK -> BadgeStyle(
            SoftMist,
            MutedStone,
            BorderMist,
            "LOCAL_FALLBACK"
        )
        BadgeType.LOCAL_RULES -> BadgeStyle(
            SoftMist,
            MutedStone,
            BorderMist,
            "LOCAL RULES"
        )
        BadgeType.WARNING_SCALED_DOWN -> BadgeStyle(
            AmberWash,
            BurntAmber,
            AmberBorder,
            "Scaled Down"
        )
        BadgeType.RED_FLAG_SAFETY_STOP -> BadgeStyle(
            RoseWash,
            ClinicalCrimson,
            RoseBorder,
            "BLOCKED · 0B SENT"
        )
        BadgeType.CLOUD_FAILED_TEMPLATE -> BadgeStyle(
            AmberWash,
            BurntAmber,
            AmberBorder,
            "CLOUD_FAILED_TEMPLATE"
        )
    }

    val label = customLabel ?: style.label

    Box(
        modifier = modifier
            .background(style.bg, RoundedCornerShape(8.dp))
            .border(1.dp, style.border, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .background(style.text, RoundedCornerShape(3.dp))
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                color = style.text,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.3.sp,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

private data class BadgeStyle(val bg: androidx.compose.ui.graphics.Color, val text: androidx.compose.ui.graphics.Color, val border: androidx.compose.ui.graphics.Color, val label: String)
