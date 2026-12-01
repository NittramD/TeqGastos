package com.example.teqgastos.ui.viewmodel

import java.time.LocalDate

data class RendicionErrors(
    val titulo: String? = null,
    val centro: String? = null,
    val inicio: String? = null,
    val fin: String? = null,
    val fondo: String? = null
) {
    val isValid: Boolean get() = listOf(titulo, centro, inicio, fin, fondo).all { it == null }
}

/** Shared by the form and ViewModel so navigation cannot bypass validation. */
fun validateRendicion(titulo: String, centroId: Long?, inicio: String, fin: String, fondo: Double): RendicionErrors {
    val start = runCatching { LocalDate.parse(inicio.trim()) }.getOrNull()
    val end = runCatching { LocalDate.parse(fin.trim()) }.getOrNull()
    return RendicionErrors(
        titulo = if (titulo.trim().length < 5) "Describe el motivo con al menos 5 caracteres." else null,
        centro = if (centroId == null || centroId <= 0) "Selecciona un centro de costo." else null,
        inicio = if (start == null) "Usa una fecha válida: AAAA-MM-DD." else null,
        fin = when {
            end == null -> "Usa una fecha válida: AAAA-MM-DD."
            start != null && end.isBefore(start) -> "El término no puede ser anterior al inicio."
            else -> null
        },
        fondo = if (!fondo.isFinite() || fondo < 0) "Ingresa un fondo válido, mayor o igual a $0." else null
    )
}
