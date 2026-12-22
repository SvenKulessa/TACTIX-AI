package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Approved Universe 7 Soccer Tokens — U7S_03 Quantum Performance Lab (+ U7S_01 Nebula hero complement)
// Source: docs/e08_universe7/design-tokens.json (Revision E08-r1, APPROVED by OWNER)
val U7Background = Color(0xFF060B14)
val U7Surface = Color(0xFF0F172A)
val U7SurfaceGlass = U7Surface.copy(alpha = 0.70f) // token tile_opacity: 0.70
val U7TextPrimary = Color(0xFFF8FAFC)
val U7TextSecondary = Color(0xFF94A3B8)

val U7Gold = Color(0xFFEAB308)         // ATLAS / SCOUT (9.31:1 on #0F172A)
val U7Emerald = Color(0xFF22C55E)      // AEGIS (7.83:1 on #0F172A)
val U7ElectricBlue = Color(0xFF3B82F6) // FORGE / DATA_SCIENCE (4.85:1 on #0F172A)
val U7Purple = Color(0xFFA855F7)       // PIXEL / QUANTUM / U7S_01 Nebula (4.51:1 on #0F172A)
val U7Cyan = Color(0xFF06B6D4)         // SENTINEL / VISION / U7S_03 Primary (7.35:1 on #0F172A)
val U7Orange = Color(0xFFF97316)       // PULSE (6.37:1 on #0F172A)
val U7Magenta = Color(0xFFEC4899)      // KICK Specialists (5.06:1 on #0F172A)

const val U7_NEBULA_INTENSITY = 0.40f

// Accessible 3-color specialist triads (color is never the sole indicator: pair with shape, icon & label)
enum class SpecialistTriad(
    val code: String,
    val labelDe: String,
    val primary: Color,
    val secondary: Color,
    val textSafeTint: Color,
    val shapeKind: String
) {
    KICK("KICK", "KICK", Color(0xFFEC4899), Color(0xFFF472B6), Color(0xFFFBCFE8), "circle_ring"),
    VISION("VISION", "VISION", Color(0xFF06B6D4), Color(0xFF38BDF8), Color(0xFFBAE6FD), "diamond"),
    SCOUT("SCOUT", "SCOUT", Color(0xFFEAB308), Color(0xFFFBBF24), Color(0xFFFEF08A), "hexagon"),
    DATA_SCIENCE("DATA", "DATA", Color(0xFF3B82F6), Color(0xFF818CF8), Color(0xFFC7D2FE), "square_rounded"),
    QUANTUM("QUANTUM", "QUANTUM", Color(0xFFA855F7), Color(0xFF2DD4BF), Color(0xFFE9D5FF), "triangle")
}

// Semantic aliases preserved across all 12 screens (mapped to approved U7S_03 palette)
val TactixBackground = U7Background
val TactixSurface = U7Surface
val TactixSurfaceVariant = Color(0xFF162138)
val TactixSurfaceElevated = Color(0xFF1E2D4A)
val TactixOutline = Color(0xFF263855)
val TactixOutlineSubtle = Color(0xFF1A2842)

val TactixPrimary = U7Cyan
val TactixOnPrimary = Color(0xFF041D24)
val TactixPrimaryContainer = Color(0xFF0B3240)
val TactixOnPrimaryContainer = Color(0xFFBAE6FD)

val TactixSecondary = U7ElectricBlue
val TactixOnSecondary = Color(0xFF061633)
val TactixSecondaryContainer = Color(0xFF172C54)
val TactixOnSecondaryContainer = Color(0xFFC7D2FE)

val TactixAnalytics = U7Purple
val TactixAnalyticsContainer = Color(0xFF2B1C45)

val TactixMarket = U7Gold
val TactixMarketContainer = Color(0xFF3B2E09)

val TactixWarning = Color(0xFFFF7187)
val TactixWarningContainer = Color(0xFF4A1824)

val TactixTextPrimary = U7TextPrimary
val TactixTextSecondary = U7TextSecondary
val TactixTextMuted = Color(0xFF94A3B8) // Upgraded to WCAG AA 6.96:1 on #0F172A

// Pitch colors (non-trademark clean tactical surface aligned with U7S_03)
val PitchBase = Color(0xFF081421)
val PitchStripe = Color(0xFF0C1C2E)
val PitchLine = Color(0x6606B6D4)
