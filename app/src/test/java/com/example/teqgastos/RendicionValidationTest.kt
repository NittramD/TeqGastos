package com.example.teqgastos

import com.example.teqgastos.ui.viewmodel.validateRendicion
import org.junit.Assert.*
import org.junit.Test

class RendicionValidationTest {
    @Test fun validSameDayWithoutAdvance() {
        assertTrue(validateRendicion("Visita técnica", 1, "2026-12-01", "2026-12-01", 0.0).isValid)
    }
    @Test fun trimsTextAndDates() {
        assertTrue(validateRendicion("  Visita técnica  ", 1, " 2026-12-01 ", "2026-12-02 ", 50000.0).isValid)
    }
    @Test fun rejectsMissingFields() {
        val errors = validateRendicion(" ", null, "", "", 0.0)
        assertNotNull(errors.titulo)
        assertNotNull(errors.centro)
        assertNotNull(errors.inicio)
        assertNotNull(errors.fin)
    }
    @Test fun rejectsReversedDates() {
        assertNotNull(validateRendicion("Visita técnica", 1, "2026-12-02", "2026-12-01", 0.0).fin)
    }
    @Test fun rejectsImpossibleDate() {
        assertNotNull(validateRendicion("Visita técnica", 1, "2026-02-30", "2026-03-01", 0.0).inicio)
    }
    @Test fun rejectsInvalidAmounts() {
        listOf(-1.0, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY).forEach {
            assertNotNull(validateRendicion("Visita técnica", 1, "2026-12-01", "2026-12-02", it).fondo)
        }
    }
    @Test fun rejectsInvalidCategoryIdentity() {
        assertNotNull(validateRendicion("Visita técnica", 0, "2026-12-01", "2026-12-02", 0.0).centro)
    }
}
