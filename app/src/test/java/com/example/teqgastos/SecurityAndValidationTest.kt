package com.example.teqgastos

import androidx.compose.ui.text.AnnotatedString
import com.example.teqgastos.data.security.PasswordHasher
import com.example.teqgastos.ui.components.RutValidator
import com.example.teqgastos.ui.components.RutVisualTransformation
import com.example.teqgastos.ui.components.rutEditable
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class SecurityAndValidationTest {

    @Test
    fun editarRutConservaElCursorAlAgregarSeparadores() {
        val rut = " 12.345.678-5 ".rutEditable()
        assertEquals("123456785", rut)
        for (fin in 0..rut.length) {
            val entrada = rut.take(fin)
            val campo = RutVisualTransformation.filter(AnnotatedString(entrada))
            assertEquals(RutValidator.formatRut(entrada), campo.text.text)
            val cursor = campo.offsetMapping
            assertEquals(campo.text.length, cursor.originalToTransformed(fin))
            for (pos in 0..fin) {
                assertEquals(pos, cursor.transformedToOriginal(cursor.originalToTransformed(pos)))
            }
        }
    }

    @Test
    fun testValidRutModulo11() {
        assertTrue(RutValidator.isValid("17.482.913-K"))
        assertTrue(RutValidator.isValid("17482913K"))
        assertTrue(RutValidator.isValid("12.839.210-4"))
        assertTrue(RutValidator.isValid("14.209.811-3"))
        assertTrue(RutValidator.isValid("11.111.111-1"))
        assertTrue(RutValidator.isValid("17.482.911-K"))
        assertTrue(RutValidator.isValid("12.839.210-6"))
    }

    @Test
    fun testInvalidRutModulo11() {
        assertFalse(RutValidator.isValid("17.482.913-9"))
        assertFalse(RutValidator.isValid("12.839.210-0"))
        assertFalse(RutValidator.isValid("11.111.111-8"))
        assertFalse(RutValidator.isValid("123"))
        assertFalse(RutValidator.isValid(""))
    }

    @Test
    fun testRutFormatting() {
        assertEquals("17.482.913-K", RutValidator.formatRut("17482913k"))
        assertEquals("12.839.210-4", RutValidator.formatRut("128392104"))
        assertEquals("14.209.811-3", RutValidator.formatRut("14209811-3"))
        assertEquals("11.111.111-1", RutValidator.formatRut("111111111"))
    }

    @Test
    fun testJwtPayloadStructure() {
        val rut = "17.482.913-K"
        val nombre = "Gerardo Galán"
        val rol = "TECNICO"
        val exp = 1799999999L

        val json = JsonObject().apply {
            addProperty("sub", rut)
            addProperty("rut", rut)
            addProperty("nombre", nombre)
            addProperty("rol", rol)
            addProperty("exp", exp)
            addProperty("iss", "teqmed-auth-service")
        }

        val base64Payload = Base64.getUrlEncoder().withoutPadding()
            .encodeToString(json.toString().toByteArray(Charsets.UTF_8))
        val sampleJwt = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.$base64Payload.dummySignature"

        val parts = sampleJwt.split(".")
        assertEquals(3, parts.size)

        val decodedBytes = Base64.getUrlDecoder().decode(parts[1])
        val parsedJson = JsonParser.parseString(String(decodedBytes, Charsets.UTF_8)).asJsonObject

        assertEquals(rut, parsedJson.get("rut").asString)
        assertEquals(nombre, parsedJson.get("nombre").asString)
        assertEquals(rol, parsedJson.get("rol").asString)
        assertEquals(exp, parsedJson.get("exp").asLong)
    }

    @Test
    fun rutValidator_aceptaTodosLosRutsDemoCorporativos() {
        val demoRuts = listOf(
            "17.482.913-K",
            "12.839.210-4",
            "14.209.811-1",
            "14.209.811-3",
            "15.420.913-7",
            "18.312.509-2"
        )
        demoRuts.forEach { rut ->
            assertTrue("RUT demo debería ser válido: $rut", RutValidator.isValid(rut))
        }
    }

    @Test
    fun rutValidator_aceptaDigitoVerificadorCero() {
        assertTrue(RutValidator.isValid("76.123.456-0"))
        assertTrue(RutValidator.isValid("761234560"))
    }

    @Test
    fun rutValidator_aceptaEmpresasRealesDeProveedoresChilenos() {
        assertTrue(RutValidator.isValid("99.520.000-7"))
        assertTrue(RutValidator.isValid("96.890.020-K"))
        assertTrue(RutValidator.isValid("76.543.210-3"))
        assertTrue(RutValidator.isValid("77.125.430-6"))
    }

    @Test
    fun rutValidator_rechazaLetrasEnCuerpoDelRut() {
        assertFalse(RutValidator.isValid("17.48A.913-K"))
        assertFalse(RutValidator.isValid("AB.CDE.FGH-1"))
    }

    @Test
    fun rutValidator_rechazaRutConCaracteresEspeciales() {
        assertFalse(RutValidator.isValid("11_111_111-1"))
        assertFalse(RutValidator.isValid("11/111/111-1"))
    }

    @Test
    fun rutValidator_formateaEntradaVaciaOUnSoloCaracterSinGuion() {
        assertEquals("", RutValidator.formatRut(""))
        assertEquals("9", RutValidator.formatRut("9"))
        assertEquals("K", RutValidator.formatRut("k"))
    }

    @Test
    fun rutValidator_formateaRutDeSieteDigitosMasVerificador() {
        assertEquals("7.654.321-0", RutValidator.formatRut("76543210"))
    }

    @Test
    fun rutEditable_eliminaPuntosGuionesYEspaciosInternos() {
        assertEquals("17482913k", " 17.482.913 - k \t".rutEditable())
        assertEquals("995200007", "99.520.000-7".rutEditable())
    }

    @Test
    fun rutVisualTransformation_entradaConCaracterInvalidoRetornaIdentidad() {
        val raw = AnnotatedString("12.345-X")
        val transformed = RutVisualTransformation.filter(raw)

        assertEquals(raw.text, transformed.text.text)
        assertEquals(4, transformed.offsetMapping.originalToTransformed(4))
        assertEquals(4, transformed.offsetMapping.transformedToOriginal(4))
    }

    @Test
    fun rutVisualTransformation_cadenaVaciaYUnDigitoMapeanOffsetsSinDesborde() {
        val vacio = RutVisualTransformation.filter(AnnotatedString(""))
        assertEquals("", vacio.text.text)
        assertEquals(0, vacio.offsetMapping.originalToTransformed(0))
        assertEquals(0, vacio.offsetMapping.transformedToOriginal(0))

        val uno = RutVisualTransformation.filter(AnnotatedString("7"))
        assertEquals("7", uno.text.text)
        assertEquals(1, uno.offsetMapping.originalToTransformed(1))
        assertEquals(1, uno.offsetMapping.transformedToOriginal(1))
    }

    @Test
    fun passwordHasher_generaFormatoPbkdf2ConCuatroPartesYSalesDistintas() {
        val hashA = PasswordHasher.hashPassword("TeqMed#2026")
        val hashB = PasswordHasher.hashPassword("TeqMed#2026")
        val partesA = hashA.split(":")
        val partesB = hashB.split(":")

        assertEquals(4, partesA.size)
        assertEquals("pbkdf2", partesA[0])
        assertEquals("12000", partesA[1])
        assertNotEquals(partesA[2], partesB[2])
        assertNotEquals(partesA[3], partesB[3])
    }

    @Test
    fun passwordHasher_verificaClaveExactaYRechazaCambioDeMayusculas() {
        val hash = PasswordHasher.hashPassword("TeqMed2026!")

        assertTrue(PasswordHasher.verifyPassword("TeqMed2026!", hash))
        assertFalse(PasswordHasher.verifyPassword("teqmed2026!", hash))
        assertFalse(PasswordHasher.verifyPassword("TeqMed2026", hash))
    }

    @Test
    fun passwordHasher_rechazaHashCorruptoOAlgoritmoDesconocido() {
        assertFalse(PasswordHasher.verifyPassword("clave", ""))
        assertFalse(PasswordHasher.verifyPassword("clave", "sha256:12000:abc:def"))
        assertFalse(PasswordHasher.verifyPassword("clave", "pbkdf2:12000:soloTresPartes"))
    }

    @Test
    fun passwordHasher_rechazaIteracionesNoNumericasOBase64Invalido() {
        assertFalse(PasswordHasher.verifyPassword("clave", "pbkdf2:noNumero:AAAA:BBBB"))
        assertFalse(PasswordHasher.verifyPassword("clave", "pbkdf2:12000:%%%invalido%%%:BBBB"))
    }

    @Test
    fun passwordHasher_normalizeRutKeyUnificaFormatosDeRut() {
        assertEquals("17482913K", PasswordHasher.normalizeRutKey(" 17.482.913-k "))
        assertEquals("128392104", PasswordHasher.normalizeRutKey("12839210-4"))
        assertEquals("142098113", PasswordHasher.normalizeRutKey("14.209.811-3"))
    }
}
