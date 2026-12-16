package com.example.teqgastos.model

data class CoordenadaGps(
    val lat: Double,
    val lng: Double,
    val etiqueta: String? = null
)

data class TrasladoTeqRuta(
    val id: String,
    val tramo: String,
    val kilometros: Double,
    val peajesClp: Double,
    val combustibleClp: Double,
    val fecha: String,
    val origenNombre: String = "",
    val origenLat: Double = 0.0,
    val origenLng: Double = 0.0,
    val destinoNombre: String = "",
    val destinoLat: Double = 0.0,
    val destinoLng: Double = 0.0,
    val puntosRuta: List<CoordenadaGps> = emptyList(),
    val peajesDetalle: List<String> = emptyList(),
    val tiempoEstimado: String = ""
)
