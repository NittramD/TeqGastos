package com.example.teqgastos.model

enum class DriverTrackingStatus(val label: String) {
    EN_RUTA("En Ruta"),
    EN_PEAJE("Cruce Peaje TAG"),
    EN_HOSPITAL("En Destino Hospitalario"),
    DETENIDO("Detenido / Pausa")
}

data class ConductorFlota(
    val id: String,
    val nombre: String,
    val rut: String,
    val vehiculo: String,
    val patente: String,
    val tramoId: String,
    val status: DriverTrackingStatus,
    val velocidadPromedioKmh: Int,
    val progresoInicial: Float,
    val especialidad: String
)
