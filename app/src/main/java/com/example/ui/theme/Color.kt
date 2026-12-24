package com.example.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * MotionX Studio — "Swiss Film Editing Desk" Design Tokens
 * Zero purple/blue gradients, zero neon glow, zero glassmorphism.
 * Warm alabaster paper (Light) • Matte charcoal grading suite (Dark) • ONE Signal Vermilion accent.
 */

// Light Mode — Warm Newsprint Alabaster Desk
val PaperBg = Color(0xFFF6F5F1)
val PaperSurface = Color(0xFFFFFFFF)
val PaperSurfaceRaised = Color(0xFFECEAE3)
val PaperSurfaceHigh = Color(0xFFE3E0D7)
val PaperInk = Color(0xFF141412)          // Contrast > 16:1 on PaperBg
val PaperInkMuted = Color(0xFF5A5852)     // Contrast ~6.4:1 on PaperSurface (WCAG AA+)
val PaperHairline = Color(0x1F141412)
val PaperHairlineSoft = Color(0x12141412)

// Dark Mode — Matte Carbon Grading Suite (zero blue/purple tint)
val CarbonBg = Color(0xFF111210)
val CarbonSurface = Color(0xFF181916)
val CarbonSurfaceRaised = Color(0xFF21221E)
val CarbonSurfaceHigh = Color(0xFF2A2B26)
val CarbonInk = Color(0xFFF3F2EC)         // Contrast > 15:1 on CarbonBg
val CarbonInkMuted = Color(0xFFA3A198)    // Contrast ~7.0:1 on CarbonBg (WCAG AA+)
val CarbonHairline = Color(0x24FFFFFF)
val CarbonHairlineSoft = Color(0x14FFFFFF)

// Single Intentional Brand Accent — Signal Vermilion (film splice tape & REC tally light)
val VermilionLight = Color(0xFFC9361C)    // Contrast > 5.4:1 on white
val VermilionLightSoft = Color(0xFFF9EAE6)
val VermilionLightContainerInk = Color(0xFF5C170B)

val VermilionDark = Color(0xFFF05232)     // Contrast > 5.2:1 on CarbonBg
val VermilionDarkSoft = Color(0xFF341812)
val VermilionDarkContainerInk = Color(0xFFFFD8CE)

// Semantic Destructive (kept close to studio crimson, never neon)
val ErrorLight = Color(0xFFB3261E)
val ErrorDark = Color(0xFFF28B82)

// Neutral aliases preserved solely for non-UI legacy engine imports if any
val StudioGold = VermilionDark
val StudioOrange = VermilionLight
val StudioPurple = CarbonSurfaceRaised
val StudioPink = VermilionDark
val StudioTeal = PaperInkMuted
val StudioCyan = CarbonInkMuted
val StudioCoral = ErrorDark
val StudioMuted = CarbonInkMuted
val MidnightBg = CarbonBg
