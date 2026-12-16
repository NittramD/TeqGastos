package com.example.teqgastos

import com.example.teqgastos.util.camera.ReceiptOcrScanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReceiptOcrScannerTest {

    @Test
    fun parseVisionText_boletaCopecCombustible_extraeDatosCorrectos() {
        val sampleCopecText = """
            COPEC S.A.
            ESTACION DE SERVICIO RUTA 5 SUR KM 480
            R.U.T.: 99.520.000-7
            BOLETA ELECTRONICA N°: 849201
            FECHA: 15/11/2026 14:32

            DIESEL ULTRA GRADO 2
            45.2 LITROS X $1.150

            TOTAL: $51.980
            FORMA DE PAGO: TARJETA DEBITO
        """.trimIndent()

        val result = ReceiptOcrScanner.parseVisionText(sampleCopecText)

        assertEquals("99.520.000-7", result.rutProveedor)
        assertTrue(result.nombreProveedor?.contains("COPEC") == true)
        assertEquals("849201", result.nroComprobante)
        assertEquals(51980.0, result.montoClp ?: 0.0, 0.01)
        assertEquals("2026-11-15", result.fechaGasto)
    }

    @Test
    fun parseVisionText_peajeAutopista_extraeFolioYMonto() {
        val samplePeajeText = """
            AUTOPISTA DEL ITATA S.A.
            RUT: 96.845.210-3
            PLAZA AGUA AMARILLA
            FOLIO: 1948203
            FECHA: 14-11-2026
            CATEGORIA 1 VEHICULO LIVIANO
            TOTAL A PAGAR: $4.850
            GRACIAS POR SU PREFERENCIA
        """.trimIndent()

        val result = ReceiptOcrScanner.parseVisionText(samplePeajeText)

        assertEquals("96.845.210-3", result.rutProveedor)
        assertTrue(result.nombreProveedor?.contains("AUTOPISTA") == true)
        assertEquals("1948203", result.nroComprobante)
        assertEquals(4850.0, result.montoClp ?: 0.0, 0.01)
        assertEquals("2026-11-14", result.fechaGasto)
    }

    @Test
    fun parseVisionText_almuerzoClinico_extraeFechaYTotal() {
        val sampleRestaurant = """
            RESTAURANT EL TABLON BIOBIO
            RUT 76.123.456-K
            BOLETA N: 48120
            FECHA: 2026-11-12
            1 MENU EJECUTIVO CLINICO
            TOTAL $ 18.500
        """.trimIndent()

        val result = ReceiptOcrScanner.parseVisionText(sampleRestaurant)

        assertEquals("76.123.456-K", result.rutProveedor)
        assertEquals("48120", result.nroComprobante)
        assertEquals(18500.0, result.montoClp ?: 0.0, 0.01)
        assertEquals("2026-11-12", result.fechaGasto)
    }

    @Test
    fun parseVisionText_textoVacioOEnBlancoRetornaTodosLosCamposNulos() {
        val vacio = ReceiptOcrScanner.parseVisionText("")
        val espacios = ReceiptOcrScanner.parseVisionText("   \n\t  ")

        assertNull(vacio.rutProveedor)
        assertNull(vacio.nombreProveedor)
        assertNull(vacio.nroComprobante)
        assertNull(vacio.montoClp)
        assertNull(vacio.fechaGasto)
        assertEquals("", vacio.rawText)
        assertNull(espacios.montoClp)
    }

    @Test
    fun parseVisionText_descartaRutDeTeqmedComoEmisorYUsaSegundoRutValido() {
        val text = """
            PETROBRAS CONCEPCION
            CLIENTE TEQMED SPA RUT 76.845.120-2
            EMISOR RUT 99.520.000-7
            FOLIO: 77412
            TOTAL: $32.400
        """.trimIndent()

        val result = ReceiptOcrScanner.parseVisionText(text)

        assertEquals("99.520.000-7", result.rutProveedor)
    }

    @Test
    fun parseVisionText_rutSinPuntosNiPrefijoSeFormateaCorrectamente() {
        val text = """
            COPEC TALCAHUANO
            99520000-7
            TOTAL: $15.000
        """.trimIndent()

        val result = ReceiptOcrScanner.parseVisionText(text)

        assertEquals("99.520.000-7", result.rutProveedor)
    }

    @Test
    fun parseVisionText_rutConDigitoVerificadorKMinusculaSeNormalizaAMayuscula() {
        val text = """
            AUTOPISTA CENTRAL
            RUT 96890020-k
            FOLIO 30210
            TOTAL $5.200
        """.trimIndent()

        val result = ReceiptOcrScanner.parseVisionText(text)

        assertEquals("96.890.020-K", result.rutProveedor)
    }

    @Test
    fun parseVisionText_fechaConPuntosSeNormalizaAFormatoIso() {
        val text = """
            SHELL BIOBIO
            FECHA EMISION 05.08.2026
            TOTAL: $24.900
        """.trimIndent()

        val result = ReceiptOcrScanner.parseVisionText(text)

        assertEquals("2026-08-05", result.fechaGasto)
    }

    @Test
    fun parseVisionText_fechaSinCerosInicialesSeNormalizaConCeros() {
        val text = """
            ENEX RUTA 5
            FECHA: 3/4/2026
            TOTAL: $19.990
        """.trimIndent()

        val result = ReceiptOcrScanner.parseVisionText(text)

        assertEquals("2026-04-03", result.fechaGasto)
    }

    @Test
    fun parseVisionText_fechaImposibleRetornaNull() {
        val text = """
            COPEC LOS ANGELES
            FECHA: 31/02/2026
            TOTAL: $12.000
        """.trimIndent()

        val result = ReceiptOcrScanner.parseVisionText(text)

        assertNull(result.fechaGasto)
    }

    @Test
    fun parseVisionText_totalEnLineaSiguienteALaPalabraClave() {
        val text = """
            HOTEL FRONTERA TEMUCO
            RUT: 76.412.890-7
            FOLIO: 6621
            TOTAL A PAGAR
            $68.500
        """.trimIndent()

        val result = ReceiptOcrScanner.parseVisionText(text)

        assertEquals(68500.0, result.montoClp ?: 0.0, 0.01)
    }

    @Test
    fun parseVisionText_variantesTotalClpYValorTotal() {
        val casoClp = ReceiptOcrScanner.parseVisionText("JUMBO CONCEPCION\nTOTAL CLP 21.450")
        val casoValor = ReceiptOcrScanner.parseVisionText("LIDER CHILLAN\nVALOR TOTAL: $14.300")

        assertEquals(21450.0, casoClp.montoClp ?: 0.0, 0.01)
        assertEquals(14300.0, casoValor.montoClp ?: 0.0, 0.01)
    }

    @Test
    fun parseVisionText_fallbackSinPalabraTotalTomaMontoMayorConSignoPeso() {
        val text = """
            CAFE DEL SUR
            1 CAFE $2.500
            1 SANDWICH $6.900
            SUB $9.400
            PROPINA $940
            FINAL $10.340
        """.trimIndent()

        val result = ReceiptOcrScanner.parseVisionText(text)

        assertEquals(10340.0, result.montoClp ?: 0.0, 0.01)
    }

    @Test
    fun parseVisionText_fallbackIgnoraMontosFueraDeRangoRazonable() {
        val text = """
            COMPROBANTE SIN PALABRA CLAVE
            DESCUENTO $100
            CODIGO INTERNO $9.500.000
        """.trimIndent()

        val result = ReceiptOcrScanner.parseVisionText(text)

        assertNull(result.montoClp)
    }

    @Test
    fun parseVisionText_folioEnLineaSiguienteConPalabraFolio() {
        val text = """
            PRONTO COPEC
            FOLIO
            778899
            TOTAL $8.900
        """.trimIndent()

        val result = ReceiptOcrScanner.parseVisionText(text)

        assertEquals("778899", result.nroComprobante)
    }

    @Test
    fun parseVisionText_facturaElectronicaExtraeFolioYMarcaSodimac() {
        val text = """
            SODIMAC S.A.
            FACTURA ELECTRONICA N° 509123
            RUT: 96.792.430-K
            FECHA: 2026-12-01
            MONTO TOTAL: $119.000
        """.trimIndent()

        val result = ReceiptOcrScanner.parseVisionText(text)

        assertTrue(result.nombreProveedor?.contains("SODIMAC") == true)
        assertEquals("509123", result.nroComprobante)
        assertEquals(119000.0, result.montoClp ?: 0.0, 0.01)
        assertEquals("2026-12-01", result.fechaGasto)
    }

    @Test
    fun parseVisionText_reconoceFarmaciaCruzVerdeYHotel() {
        val farmacia = ReceiptOcrScanner.parseVisionText("FARMACIAS CRUZ VERDE\nTOTAL $11.200")
        val hotel = ReceiptOcrScanner.parseVisionText("HOTEL DIEGO DE ALMAGRO\nTOTAL $74.000")

        assertTrue(farmacia.nombreProveedor?.contains("CRUZ VERDE") == true)
        assertTrue(hotel.nombreProveedor?.contains("HOTEL") == true)
    }

    @Test
    fun parseVisionText_proveedorDesconocidoOmiteEncabezadosGenericosSii() {
        val text = """
            S.I.I. CONCEPCION
            BOLETA ELECTRONICA
            R.U.T. 77.125.430-6
            BIOMEDICA DEL SUR SPA
            TOTAL $45.000
        """.trimIndent()

        val result = ReceiptOcrScanner.parseVisionText(text)

        assertEquals("BIOMEDICA DEL SUR SPA", result.nombreProveedor)
        assertEquals("77.125.430-6", result.rutProveedor)
    }

    @Test
    fun parseVisionText_textoConRuidoOcrPreservaRawTextSinFallar() {
        val ruido = "@@@ ### --- ???\n12345"

        val result = ReceiptOcrScanner.parseVisionText(ruido)

        assertEquals(ruido, result.rawText)
        assertNull(result.rutProveedor)
        assertNull(result.fechaGasto)
        assertNull(result.montoClp)
    }

    @Test
    fun parseVisionText_comprobanteShellConMontoSinPuntosDeMiles() {
        val text = """
            SHELL CHILE S.A.
            NRO: 334455
            FECHA: 20/12/2026
            TOTAL BOLETA 42500
        """.trimIndent()

        val result = ReceiptOcrScanner.parseVisionText(text)

        assertTrue(result.nombreProveedor?.contains("SHELL") == true)
        assertEquals("334455", result.nroComprobante)
        assertEquals(42500.0, result.montoClp ?: 0.0, 0.01)
        assertEquals("2026-12-20", result.fechaGasto)
    }
}
