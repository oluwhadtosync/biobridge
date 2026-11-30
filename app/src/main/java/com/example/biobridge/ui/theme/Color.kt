package com.example.biobridge.ui.theme

import androidx.compose.ui.graphics.Color

// Clinical Daylight Palette (WCAG AA >= 4.5:1)
val AlabasterBg = Color(0xFFF6F7F5)
val PureWhite = Color(0xFFFFFFFF)
val BorderMist = Color(0xFFE1E6E3)
val SoftMist = Color(0xFFEDF1EE)

// Typography Palette
val CharcoalInk = Color(0xFF141B18) // Primary text (contrast ratio ~14:1 on white)
val SlateBody = Color(0xFF47554F)   // Secondary body text (contrast ratio ~7:1)
val MutedStone = Color(0xFF64726C)  // Muted label text (contrast ratio ~4.8:1)

// Primary CTA Brand Accent
val DeepTeal = Color(0xFF0F766E)
val DeepTealDark = Color(0xFF115E59)

// Semantic Hybrid Badges & Cards (Dark readable text on soft pastel wash)
// 1. On-Device (Gemini Nano)
val ForestEmerald = Color(0xFF047857)
val MintWash = Color(0xFFE6F6EF)
val MintBorder = Color(0xFFA7F3D0)

// 2. In-Cloud (Cloud Gemini via Firebase AI Logic)
val RoyalCobalt = Color(0xFF1D4ED8)
val SkyWash = Color(0xFFEBF2FE)
val SkyBorder = Color(0xFFBFDBFE)

// 3. Warning / Scaled Down for Recovery
val BurntAmber = Color(0xFFB45309)
val AmberWash = Color(0xFFFEF3C7)
val AmberBorder = Color(0xFFFDE68A)

// 4. Clinical Red-Flag Safety Stop (Circuit Breaker)
val ClinicalCrimson = Color(0xFFB91C1C)
val RoseWash = Color(0xFFFEF2F2)
val RoseBorder = Color(0xFFFECACA)
