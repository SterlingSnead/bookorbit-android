package com.bookorbit.ui.theme

import androidx.compose.ui.graphics.Color

// Warm paper and brass: flat colours with real edges, so it also reads well on colour e-ink.
val Background = Color(0xFF14120E)
val Surface = Color(0xFF201D17)
val Border = Color(0xFF3B362B)
val TextPrimary = Color(0xFFF7F2E6)
val TextSecondary = Color(0xFFBDB5A3)
val TextMuted = Color(0xFF8A8271)
val Accent = Color(0xFF94701F)
val ErrorRed = Color(0xFFFF6B6B)
val WarningOrange = Color(0xFFFFA94D)
val SuccessGreen = Color(0xFF2F9E44)

// Light-theme neutrals only. Accent/error/warning/success/muted stay the same in both themes (they
// already read fine on either a black or white surface) so only the background/surface/text scale
// that actually needs to flip is duplicated here.
val LightBackground = Color(0xFFF6F1E6)
val LightSurface = Color(0xFFFEFBF4)
val LightBorder = Color(0xFFD6CCB8)
val LightTextPrimary = Color(0xFF14120C)
val LightTextSecondary = Color(0xFF595347)
