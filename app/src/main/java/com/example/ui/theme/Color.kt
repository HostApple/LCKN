package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Motion Studies Monochrome Tokens
val VoidBlack = Color(0xFF000000)         // --stage
val CardDark = Color(0xFF171717)          // --card (white 9% on black)
val SurfaceDark = Color(0xFF262626)       // --surface
val ObjectDark = Color(0xFF2C2C2C)        // --object (floating capsule/dock)

val Fill1 = Color(0x0DFFFFFF)             // white 5% (tiles, fields)
val Fill2 = Color(0x17FFFFFF)             // white 9% (chips, badges)
val Fill3 = Color(0x24FFFFFF)             // white 14% (tracks, inactive bars)

val PureWhite = Color(0xFFFFFFFF)         // --inverse / --text
val SoftWhite = Color(0xFFC7FFFFFF.toInt()) // --text-2 (white 78%)
val ChipText = Color(0xFFB4B4B4)          // --chip-text
val MutedGray = Color(0xFF9A9A9A)         // --muted
val DimGray = Color(0xFF828282)           // --muted-2

// Legacy aliases kept for smooth token transitions
val TerminalBg = Color(0xFF0A0A0A)
val TerminalSurface = CardDark
val TerminalSurfaceElevated = SurfaceDark
val TerminalBorder = Color(0x1FFFFFFF)    // white 12% (--line)
val TerminalBorderStrong = Color(0x3DFFFFFF)

// Heatmap monochrome intensity levels
val HeatmapLevel0 = Color(0x12FFFFFF)
val HeatmapLevel1 = Color(0x33FFFFFF)
val HeatmapLevel2 = Color(0x66FFFFFF)
val HeatmapLevel3 = Color(0xB3FFFFFF)
val HeatmapLevel4 = PureWhite

// Graph green accent
val GraphGreen = Color(0xFF34D17A)
val GraphGreenText = Color(0xFF3CE085)
val GraphGreenSoft = Color(0x2434D17A)

// NoGn status tokens
val StatusYellow = Color(0xFFFFD23F)
val StatusYellowSoft = Color(0x24FFD23F)
val StatusRed = Color(0xFFFF5A5F)
val StatusRedSoft = Color(0x24FF5A5F)
