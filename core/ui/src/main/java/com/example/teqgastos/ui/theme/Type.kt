package com.example.teqgastos.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private fun texto(
    tamano: Int, alto: Int,
    peso: FontWeight = FontWeight.Normal,
    familia: FontFamily = FontFamily.SansSerif
) = TextStyle(
    fontFamily = familia,
    fontSize = tamano.sp,
    lineHeight = alto.sp,
    fontWeight = peso,
    fontFeatureSettings = "tnum"
)

val Typography = Typography(
    headlineLarge = texto(32, 40, FontWeight.SemiBold),
    headlineMedium = texto(28, 36, FontWeight.Medium),
    headlineSmall = texto(24, 32, FontWeight.Medium, FontFamily.Serif),
    titleLarge = texto(24, 32, FontWeight.Medium, FontFamily.Serif),
    titleMedium = texto(16, 22, FontWeight.SemiBold),
    titleSmall = texto(14, 20, FontWeight.SemiBold),
    bodyLarge = texto(16, 24),
    bodyMedium = texto(14, 20),
    bodySmall = texto(13, 18),
    labelLarge = texto(14, 20, FontWeight.Medium),
    labelMedium = texto(13, 18, FontWeight.Medium),
    labelSmall = texto(12, 16, FontWeight.Medium)
)
