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

object TeqRutaFleetCatalog {
    val CONDUCTORES: List<ConductorFlota> = listOf(
        ConductorFlota(
            id = "DRV-01",
            nombre = "Gerardo Galán",
            rut = "17.482.913-K",
            vehiculo = "Toyota Hilux 4x4",
            patente = "KZ-RT-42",
            tramoId = "TR-01",
            status = DriverTrackingStatus.EN_RUTA,
            velocidadPromedioKmh = 92,
            progresoInicial = 0.28f,
            especialidad = "Pabellón Quirúrgico y Anestesia"
        ),
        ConductorFlota(
            id = "DRV-02",
            nombre = "Carlos Mendoza",
            rut = "15.420.913-7",
            vehiculo = "Peugeot Partner Cargo",
            patente = "LP-XJ-18",
            tramoId = "TR-02",
            status = DriverTrackingStatus.EN_RUTA,
            velocidadPromedioKmh = 88,
            progresoInicial = 0.52f,
            especialidad = "Imagenología y Ecógrafos"
        ),
        ConductorFlota(
            id = "DRV-03",
            nombre = "Matías Rojas",
            rut = "18.312.509-2",
            vehiculo = "Nissan NP300 Navara",
            patente = "RT-GH-91",
            tramoId = "TR-04",
            status = DriverTrackingStatus.EN_PEAJE,
            velocidadPromedioKmh = 76,
            progresoInicial = 0.42f,
            especialidad = "Monitores Multiparámetro UCI"
        )
    )
}
