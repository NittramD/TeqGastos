package com.example.teqgastos

import androidx.compose.ui.graphics.luminance
import com.example.teqgastos.ui.theme.*
import org.junit.Assert.assertTrue
import org.junit.Test

class ContrasteTemaTest {
    @Test fun textosDeResumenEstadosYFondosMantienenContraste() {
        val pares = listOf(
            TeqPaper to TeqPrimary, TeqLime to TeqPrimary, TeqSand to TeqPrimary,
            TeqPrimary to TeqLimeSoft, TeqInk to TeqSand, TeqInk to TeqNeutral,
            TeqError to TeqErrorContainer, TeqInk to TeqLinen, TeqInk to TeqPaper,
            TeqPaper to TeqNight, TeqPaper to TeqNightSurface, TeqLime to TeqNightSurface
        )
        for ((texto, fondo) in pares) {
            val a = texto.luminance()
            val b = fondo.luminance()
            val contraste = (maxOf(a, b) + 0.05f) / (minOf(a, b) + 0.05f)
            assertTrue("Contraste de $texto sobre $fondo = $contraste", contraste >= 4.5f)
        }
    }
}
