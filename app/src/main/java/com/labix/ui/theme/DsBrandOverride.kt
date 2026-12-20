package com.labix.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Design system brand override — DTCG 2025.10 semantic tokens.
 *
 * Brand choice: [C] Cyan / Steel blue
 * Neutral tone: [1] Slightly cool (default)
 *
 * Only brand and neutral tokens live here. Status colors stay unchanged.
 * Do not edit by hand. Re-run brand onboarding to change the brand.
 */
object DsBrandOverride {
    // Brand identity
    const val BRAND_PRESET = "C" // Cyan / Steel blue
    const val NEUTRAL_TONE = 1 // Slightly cool

    val light = BrandColors(
        actionPrimaryDefault = Color(0xFF0369A1),
        actionPrimaryHover = Color(0xFF075985),
        actionPrimaryActive = Color(0xFF0C4A6E),
        actionPrimaryDisabled = Color(0xFFE2E8F0),
        borderFocus = Color(0xFF0284C7),
        textInverse = Color(0xFFFFFFFF),

        bgCanvas = Color(0xFFF8FAFC),
        bgSurface = Color(0xFFFFFFFF),
        bgSubtle = Color(0xFFF1F5F9),
        bgOverlay = Color(0xFFFFFFFF),
        textPrimary = Color(0xFF0F172A),
        textSecondary = Color(0xFF475569),
        textMuted = Color(0xFF64748B),
        borderSubtle = Color(0xFFE2E8F0),
        borderDefault = Color(0xFFCBD5E1),
        borderStrong = Color(0xFF94A3B8)
    )

    val dark = BrandColors(
        actionPrimaryDefault = Color(0xFF38BDF8),
        actionPrimaryHover = Color(0xFF7DD3FC),
        actionPrimaryActive = Color(0xFFBAE6FD),
        actionPrimaryDisabled = Color(0xFF1E293B),
        borderFocus = Color(0xFF38BDF8),
        textInverse = Color(0xFF082F49),

        bgCanvas = Color(0xFF0B1120),
        bgSurface = Color(0xFF111827),
        bgSubtle = Color(0xFF1E293B),
        bgOverlay = Color(0xFF1E293B),
        textPrimary = Color(0xFFF8FAFC),
        textSecondary = Color(0xFFCBD5E1),
        textMuted = Color(0xFF94A3B8),
        borderSubtle = Color(0xFF1E293B),
        borderDefault = Color(0xFF334155),
        borderStrong = Color(0xFF475569)
    )
}

data class BrandColors(
    val actionPrimaryDefault: Color,
    val actionPrimaryHover: Color,
    val actionPrimaryActive: Color,
    val actionPrimaryDisabled: Color,
    val borderFocus: Color,
    val textInverse: Color,
    val bgCanvas: Color,
    val bgSurface: Color,
    val bgSubtle: Color,
    val bgOverlay: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val borderSubtle: Color,
    val borderDefault: Color,
    val borderStrong: Color
)
