package com.example.teqgastos.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.teqgastos.core.ui.R

val PoppinsFontFamily = FontFamily(
    Font(R.font.poppins_regular, FontWeight.Normal),
    Font(R.font.poppins_medium, FontWeight.Medium),
    Font(R.font.poppins_semibold, FontWeight.SemiBold),
    Font(R.font.poppins_bold, FontWeight.Bold),
    Font(R.font.poppins_extrabold, FontWeight.ExtraBold)
)

private fun texto(
    tamano: Int, alto: Int,
    peso: FontWeight = FontWeight.Normal,
    familia: FontFamily = PoppinsFontFamily
) = TextStyle(
    fontFamily = familia,
    fontSize = tamano.sp,
    lineHeight = alto.sp,
    fontWeight = peso,
    fontFeatureSettings = "tnum"
)

val Typography = Typography(
    displayLarge = texto(44, 52, FontWeight.Bold),
    displayMedium = texto(38, 46, FontWeight.Bold),
    displaySmall = texto(34, 42, FontWeight.SemiBold),
    headlineLarge = texto(32, 40, FontWeight.SemiBold),
    headlineMedium = texto(28, 36, FontWeight.Medium),
    headlineSmall = texto(24, 32, FontWeight.SemiBold),
    titleLarge = texto(22, 30, FontWeight.SemiBold),
    titleMedium = texto(16, 22, FontWeight.SemiBold),
    titleSmall = texto(14, 20, FontWeight.SemiBold),
    bodyLarge = texto(16, 24),
    bodyMedium = texto(14, 20),
    bodySmall = texto(13, 18),
    labelLarge = texto(14, 20, FontWeight.Medium),
    labelMedium = texto(13, 18, FontWeight.Medium),
    labelSmall = texto(12, 16, FontWeight.Medium)
)
