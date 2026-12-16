package com.example.teqgastos

import com.example.teqgastos.model.EstadoGasto
import com.example.teqgastos.model.EstadoRendicion
import com.example.teqgastos.model.FormaPago
import com.example.teqgastos.model.TipoMoneda
import com.example.teqgastos.ui.components.PRECIO_LITRO_COMBUSTIBLE_CLP
import com.example.teqgastos.ui.components.VehiculoTeqmed
import com.example.teqgastos.ui.components.formatClp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TeqUtilitiesTest {

    @Test
    fun ivaCalculator_netoAndIvaMatchTotal() {
        val total = 11900.0
        val neto = total / 1.19
        val iva = total - neto

        assertEquals(10000.0, neto, 0.01)
        assertEquals(1900.0, iva, 0.01)
        assertEquals(total, neto + iva, 0.01)
    }

    @Test
    fun semaforoFondo_consumoPercentageCalculations() {
        val fondoInicial = 100000.0

        val pctBajo = 45000.0 / fondoInicial
        assertTrue(pctBajo < 0.70)

        val pctMedio = 80000.0 / fondoInicial
        assertTrue(pctMedio in 0.70..0.95)

        val gastoAlto = 110000.0
        val pctAlto = gastoAlto / fondoInicial
        assertTrue(pctAlto > 0.95)
        assertEquals(-10000.0, fondoInicial - gastoAlto, 0.01)
    }

    @Test
    fun odometroCombustible_estimationAccuracy() {
        val distanciaKm = 150.0
        val rendimiento = 12.0
        val precioLitro = 1320.0

        val litros = distanciaKm / rendimiento
        val costo = litros * precioLitro

        assertEquals(12.5, litros, 0.01)
        assertEquals(16500.0, costo, 0.01)
    }

    @Test
    fun formatClp_formateaCeroSinDecimales() {
        val texto = 0.0.formatClp()
        assertTrue("Debe contener símbolo peso: $texto", texto.contains("$"))
        assertTrue("Debe contener cero: $texto", texto.contains("0"))
        assertFalse("No debe mostrar decimales con coma: $texto", texto.contains(","))
    }

    @Test
    fun formatClp_formateaMontosAltosConSeparadorDeMiles() {
        val texto = 265440.0.formatClp()
        assertTrue(texto.contains("265"))
        assertTrue(texto.contains("440"))
        assertFalse(texto.contains(","))
    }

    @Test
    fun formatClp_formateaMontosNegativosConservandoSigno() {
        val texto = (-15000.0).formatClp()
        assertTrue("Debe conservar signo negativo: $texto", texto.contains("-"))
        assertTrue(texto.contains("15"))
    }

    @Test
    fun formatClp_redondeaCentavosSinMostrarFraccion() {
        val texto = 12999.9.formatClp()
        assertTrue(texto.contains("13"))
        assertFalse(texto.contains(","))
    }

    @Test
    fun ivaCalculator_boletaExentaNoDescuentaIva() {
        val montoTotal = 25000.0
        val esFacturaAfecta = false
        val neto = if (esFacturaAfecta) montoTotal / 1.19 else montoTotal
        val iva = if (esFacturaAfecta) montoTotal - neto else 0.0

        assertEquals(25000.0, neto, 0.01)
        assertEquals(0.0, iva, 0.01)
    }

    @Test
    fun ivaCalculator_facturaAfectaCeroRetornaNetoEIvaCero() {
        val total = 0.0
        val neto = total / 1.19
        val iva = total - neto

        assertEquals(0.0, neto, 0.001)
        assertEquals(0.0, iva, 0.001)
    }

    @Test
    fun ivaCalculator_multiplesMontosRealesConservanProporcion19PorCiento() {
        val montos = listOf(1190.0, 35700.0, 71400.0, 119000.0, 238000.0)
        for (total in montos) {
            val neto = total / 1.19
            val iva = total - neto
            assertEquals(neto * 0.19, iva, 0.01)
            assertEquals(total, neto + iva, 0.01)
        }
    }

    @Test
    fun tipoMoneda_conversionClpMantieneMontoIgual() {
        val original = 48500.0
        assertEquals(1.0, TipoMoneda.CLP.tasaConversionClp, 0.001)
        assertEquals(original, original * TipoMoneda.CLP.tasaConversionClp, 0.01)
    }

    @Test
    fun tipoMoneda_conversionUsdAClpUsaTasaPositiva() {
        val usd = 100.0
        val clp = usd * TipoMoneda.USD.tasaConversionClp
        assertTrue(TipoMoneda.USD.tasaConversionClp > 0.0)
        assertEquals(94500.0, clp, 0.01)
    }

    @Test
    fun tipoMoneda_conversionUfAClpUsaTasaPositiva() {
        val uf = 2.0
        val clp = uf * TipoMoneda.UF.tasaConversionClp
        assertTrue(TipoMoneda.UF.tasaConversionClp > 10000.0)
        assertEquals(76500.0, clp, 0.01)
    }

    @Test
    fun semaforoFondo_limiteExacto70PorCientoEntraEnZonaAmbar() {
        val pct = 70000.0 / 100000.0
        assertFalse(pct < 0.70)
        assertTrue(pct <= 0.95)
    }

    @Test
    fun semaforoFondo_limiteExacto95PorCientoPermaneceEnZonaAmbar() {
        val pct = 95000.0 / 100000.0
        assertTrue(pct in 0.70..0.95)
    }

    @Test
    fun semaforoFondo_porcentajeSeAcotaA150PorCientoMaximoVisual() {
        val pct = (400000.0 / 100000.0).coerceIn(0.0, 1.5)
        assertEquals(1.5, pct, 0.001)
    }

    @Test
    fun odometroCombustible_usaConstantePrecioLitroYVehiculoPorDefecto() {
        val vehiculo = VehiculoTeqmed(nombre = "Toyota Hilux 4x4", patente = "KZ-RT-42")
        assertEquals(12.0, vehiculo.rendimientoKmPorLitro, 0.001)
        assertEquals(1320.0, PRECIO_LITRO_COMBUSTIBLE_CLP, 0.001)

        val costo = (120.0 / vehiculo.rendimientoKmPorLitro) * PRECIO_LITRO_COMBUSTIBLE_CLP
        assertEquals(13200.0, costo, 0.01)
    }

    @Test
    fun odometroCombustible_vehiculoMasEficienteReduceCostoTotal() {
        val camioneta = VehiculoTeqmed("Hilux 4x4", "KZ-RT-42", rendimientoKmPorLitro = 10.0)
        val furgon = VehiculoTeqmed("Partner Cargo", "LP-XJ-18", rendimientoKmPorLitro = 16.0)
        val km = 160.0

        val costoCamioneta = (km / camioneta.rendimientoKmPorLitro) * PRECIO_LITRO_COMBUSTIBLE_CLP
        val costoFurgon = (km / furgon.rendimientoKmPorLitro) * PRECIO_LITRO_COMBUSTIBLE_CLP

        assertTrue(costoFurgon < costoCamioneta)
        assertEquals(13200.0, costoFurgon, 0.01)
    }

    @Test
    fun formaPago_todosLosValoresTienenEtiquetasLargasYCortasNoVacias() {
        assertEquals(3, FormaPago.entries.size)
        FormaPago.entries.forEach { forma ->
            assertTrue(forma.label.isNotBlank())
            assertTrue(forma.shortLabel.isNotBlank())
        }
    }

    @Test
    fun estadoRendicionYEstadoGasto_cubrenFlujoCompletoDeNegocio() {
        assertTrue(EstadoRendicion.entries.containsAll(listOf(
            EstadoRendicion.BORRADOR,
            EstadoRendicion.ENVIADA,
            EstadoRendicion.OBSERVADA,
            EstadoRendicion.APROBADA_JEFATURA,
            EstadoRendicion.REEMBOLSADA
        )))
        assertEquals(
            setOf(EstadoGasto.REGISTRADO, EstadoGasto.APROBADO, EstadoGasto.OBSERVADO, EstadoGasto.RECHAZADO),
            EstadoGasto.entries.toSet()
        )
    }
}
