package com.example.teqgastos

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.example.teqgastos.ui.theme.PoppinsFontFamily
import com.example.teqgastos.ui.theme.TeqError
import com.example.teqgastos.ui.theme.TeqErrorContainer
import com.example.teqgastos.ui.theme.TeqInk
import com.example.teqgastos.ui.theme.TeqLime
import com.example.teqgastos.ui.theme.TeqLimeSoft
import com.example.teqgastos.ui.theme.TeqLinen
import com.example.teqgastos.ui.theme.TeqNeutral
import com.example.teqgastos.ui.theme.TeqNight
import com.example.teqgastos.ui.theme.TeqNightSurface
import com.example.teqgastos.ui.theme.TeqPaper
import com.example.teqgastos.ui.theme.TeqPrimary
import com.example.teqgastos.ui.theme.TeqSand
import com.example.teqgastos.ui.theme.TeqSecondary
import com.example.teqgastos.ui.theme.TeqSuccess
import com.example.teqgastos.ui.theme.TeqWarning
import com.example.teqgastos.ui.theme.Typography
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ContrasteTemaTest {

    private fun contrasteWcag(texto: Color, fondo: Color): Float {
        val a = texto.luminance()
        val b = fondo.luminance()
        return (maxOf(a, b) + 0.05f) / (minOf(a, b) + 0.05f)
    }

    private val todosLosEstilosTipograficos = listOf(
        Typography.displayLarge,
        Typography.displayMedium,
        Typography.displaySmall,
        Typography.headlineLarge,
        Typography.headlineMedium,
        Typography.headlineSmall,
        Typography.titleLarge,
        Typography.titleMedium,
        Typography.titleSmall,
        Typography.bodyLarge,
        Typography.bodyMedium,
        Typography.bodySmall,
        Typography.labelLarge,
        Typography.labelMedium,
        Typography.labelSmall
    )

    @Test
    fun contrasteWcagAA_papelSobrePrimario() {
        assertTrue(contrasteWcag(TeqPaper, TeqPrimary) >= 4.5f)
    }

    @Test
    fun contrasteWcagAAA_limaSobrePrimario() {
        assertTrue(contrasteWcag(TeqLime, TeqPrimary) >= 7.0f)
    }

    @Test
    fun contrasteWcagAA_arenaSobrePrimario() {
        assertTrue(contrasteWcag(TeqSand, TeqPrimary) >= 4.5f)
    }

    @Test
    fun contrasteWcagAA_primarioSobreLimaSuave() {
        assertTrue(contrasteWcag(TeqPrimary, TeqLimeSoft) >= 4.5f)
    }

    @Test
    fun contrasteWcagAA_tintaSobreArena() {
        assertTrue(contrasteWcag(TeqInk, TeqSand) >= 4.5f)
    }

    @Test
    fun contrasteWcagAAA_tintaSobreNeutral() {
        assertTrue(contrasteWcag(TeqInk, TeqNeutral) >= 7.0f)
    }

    @Test
    fun contrasteWcagAA_errorSobreContenedorError() {
        assertTrue(contrasteWcag(TeqError, TeqErrorContainer) >= 4.5f)
    }

    @Test
    fun contrasteWcagAAA_tintaSobreLino() {
        assertTrue(contrasteWcag(TeqInk, TeqLinen) >= 7.0f)
    }

    @Test
    fun contrasteWcagAAA_tintaSobrePapel() {
        assertTrue(contrasteWcag(TeqInk, TeqPaper) >= 7.0f)
    }

    @Test
    fun contrasteWcagAAA_papelSobreNoche() {
        assertTrue(contrasteWcag(TeqPaper, TeqNight) >= 7.0f)
    }

    @Test
    fun contrasteWcagAAA_papelSobreSuperficieNoche() {
        assertTrue(contrasteWcag(TeqPaper, TeqNightSurface) >= 7.0f)
    }

    @Test
    fun contrasteWcagAAA_limaSobreSuperficieNoche() {
        assertTrue(contrasteWcag(TeqLime, TeqNightSurface) >= 7.0f)
    }

    @Test
    fun contrasteWcagAA_exitoSobrePapelYLino() {
        assertTrue(contrasteWcag(TeqSuccess, TeqPaper) >= 4.5f)
        assertTrue(contrasteWcag(TeqSuccess, TeqLinen) >= 4.5f)
    }

    @Test
    fun contrasteWcagAA_advertenciaSobrePapelYLino() {
        assertTrue(contrasteWcag(TeqWarning, TeqPaper) >= 4.5f)
        assertTrue(contrasteWcag(TeqWarning, TeqLinen) >= 4.5f)
    }

    @Test
    fun contrasteWcagAA_secundarioSobrePapel() {
        assertTrue(contrasteWcag(TeqSecondary, TeqPaper) >= 4.5f)
    }

    @Test
    fun superficiesModoOscuroSonMasOscurasQueModoClaro() {
        assertTrue(TeqNight.luminance() < TeqNightSurface.luminance())
        assertTrue(TeqNightSurface.luminance() < TeqLinen.luminance())
        assertTrue(TeqLinen.luminance() < TeqPaper.luminance())
    }

    @Test
    fun tipografiaUsaPoppinsEnLos15EstilosMaterial3() {
        todosLosEstilosTipograficos.forEach { estilo ->
            assertEquals(PoppinsFontFamily, estilo.fontFamily)
        }
    }

    @Test
    fun tipografiaConfiguraNumerosTabularesEnTodosLosEstilos() {
        todosLosEstilosTipograficos.forEach { estilo ->
            assertEquals("tnum", estilo.fontFeatureSettings)
        }
    }

    @Test
    fun escalaTipograficaMantieneJerarquiaDecreciente() {
        assertTrue(Typography.displayLarge.fontSize > Typography.displayMedium.fontSize)
        assertTrue(Typography.displayMedium.fontSize > Typography.displaySmall.fontSize)
        assertTrue(Typography.displaySmall.fontSize > Typography.headlineLarge.fontSize)
        assertTrue(Typography.headlineLarge.fontSize > Typography.headlineMedium.fontSize)
        assertTrue(Typography.headlineMedium.fontSize > Typography.headlineSmall.fontSize)
        assertTrue(Typography.titleLarge.fontSize > Typography.titleMedium.fontSize)
        assertTrue(Typography.titleMedium.fontSize > Typography.titleSmall.fontSize)
        assertTrue(Typography.bodyLarge.fontSize > Typography.bodyMedium.fontSize)
        assertTrue(Typography.bodyMedium.fontSize > Typography.bodySmall.fontSize)
        assertTrue(Typography.labelLarge.fontSize > Typography.labelMedium.fontSize)
        assertTrue(Typography.labelMedium.fontSize > Typography.labelSmall.fontSize)
    }

    @Test
    fun altoDeLineaSuperaTamanoDeFuenteEnTodosLosEstilos() {
        todosLosEstilosTipograficos.forEach { estilo ->
            assertTrue(
                "lineHeight (${estilo.lineHeight}) debe ser mayor que fontSize (${estilo.fontSize})",
                estilo.lineHeight.value > estilo.fontSize.value
            )
        }
    }
}
