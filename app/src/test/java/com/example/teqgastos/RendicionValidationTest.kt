package com.example.teqgastos

import com.example.teqgastos.ui.viewmodel.validateRendicion
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RendicionValidationTest {

    @Test
    fun validSameDayWithoutAdvance() {
        assertTrue(validateRendicion("Visita técnica", 1, "2026-12-01", "2026-12-01", 0.0).isValid)
    }

    @Test
    fun trimsTextAndDates() {
        assertTrue(validateRendicion("  Visita técnica  ", 1, " 2026-12-01 ", "2026-12-02 ", 50000.0).isValid)
    }

    @Test
    fun rejectsMissingFields() {
        val errors = validateRendicion(" ", null, "", "", 0.0)
        assertFalse(errors.isValid)
        assertNotNull(errors.titulo)
        assertNotNull(errors.centro)
        assertNotNull(errors.inicio)
        assertNotNull(errors.fin)
        assertNull(errors.fondo)
    }

    @Test
    fun rejectsReversedDates() {
        val errors = validateRendicion("Visita técnica", 1, "2026-12-02", "2026-12-01", 0.0)
        assertFalse(errors.isValid)
        assertNull(errors.inicio)
        assertNotNull(errors.fin)
    }

    @Test
    fun rejectsImpossibleDate() {
        val errors = validateRendicion("Visita técnica", 1, "2026-02-30", "2026-03-01", 0.0)
        assertFalse(errors.isValid)
        assertNotNull(errors.inicio)
    }

    @Test
    fun rejectsInvalidAmounts() {
        listOf(-1.0, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY).forEach {
            val errors = validateRendicion("Visita técnica", 1, "2026-12-01", "2026-12-02", it)
            assertFalse(errors.isValid)
            assertNotNull(errors.fondo)
        }
    }

    @Test
    fun rejectsInvalidCategoryIdentity() {
        assertNotNull(validateRendicion("Visita técnica", 0, "2026-12-01", "2026-12-02", 0.0).centro)
    }

    @Test
    fun acceptsTitleWithExactMinimumFiveCharacters() {
        assertTrue(validateRendicion("Viaje", 1, "2026-12-01", "2026-12-02", 0.0).isValid)
    }

    @Test
    fun rejectsTitleWithFourCharactersAfterTrim() {
        val errors = validateRendicion("   Test   ", 1, "2026-12-01", "2026-12-02", 0.0)
        assertFalse(errors.isValid)
        assertNotNull(errors.titulo)
    }

    @Test
    fun rejectsNegativeCentroCostoId() {
        val errors = validateRendicion("Mantención UCI", -5L, "2026-12-01", "2026-12-02", 10000.0)
        assertFalse(errors.isValid)
        assertNotNull(errors.centro)
    }

    @Test
    fun acceptsLeapYearDate2028Feb29() {
        assertTrue(validateRendicion("Soporte anual", 2, "2028-02-29", "2028-03-02", 25000.0).isValid)
    }

    @Test
    fun rejectsNonLeapYearDate2026Feb29() {
        val errors = validateRendicion("Soporte anual", 2, "2026-02-29", "2026-03-02", 25000.0)
        assertFalse(errors.isValid)
        assertNotNull(errors.inicio)
    }

    @Test
    fun rejectsInvalidEndDateFormatDdMmYyyy() {
        val errors = validateRendicion("Instalación monitor", 3, "2026-12-01", "05-12-2026", 0.0)
        assertFalse(errors.isValid)
        assertNull(errors.inicio)
        assertNotNull(errors.fin)
    }

    @Test
    fun rejectsInvalidStartDateFormatSlashes() {
        val errors = validateRendicion("Instalación monitor", 3, "2026/12/01", "2026-12-05", 0.0)
        assertFalse(errors.isValid)
        assertNotNull(errors.inicio)
        assertNull(errors.fin)
    }

    @Test
    fun acceptsMultiMonthDateRangeCrossingYear() {
        assertTrue(validateRendicion("Guardia fin de año", 4, "2026-12-28", "2027-01-04", 300000.0).isValid)
    }

    @Test
    fun rejectsMultiYearReversedDates() {
        val errors = validateRendicion("Auditoría clínica", 4, "2027-01-04", "2026-12-28", 50000.0)
        assertFalse(errors.isValid)
        assertNotNull(errors.fin)
    }

    @Test
    fun acceptsLargePositiveAdvanceAmount() {
        assertTrue(validateRendicion("Comisión Macrozona Sur", 6, "2026-11-10", "2026-11-20", 3500000.0).isValid)
    }

    @Test
    fun acceptsDecimalAdvanceAmount() {
        assertTrue(validateRendicion("Calibración equipos", 1, "2026-12-10", "2026-12-11", 12500.50).isValid)
    }

    @Test
    fun rejectsSmallNegativeAdvance() {
        val errors = validateRendicion("Calibración equipos", 1, "2026-12-10", "2026-12-11", -0.01)
        assertFalse(errors.isValid)
        assertNotNull(errors.fondo)
    }

    @Test
    fun accumulatesAllFiveErrorsSimultaneously() {
        val errors = validateRendicion("abc", -1L, "invalida", "mal", -100.0)
        assertFalse(errors.isValid)
        assertNotNull(errors.titulo)
        assertNotNull(errors.centro)
        assertNotNull(errors.inicio)
        assertNotNull(errors.fin)
        assertNotNull(errors.fondo)
    }
}
