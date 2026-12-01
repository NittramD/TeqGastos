package com.example.teqgastos.feature.mapa

import com.example.teqgastos.model.CoordenadaGps
import com.example.teqgastos.model.ConductorFlota
import com.example.teqgastos.model.DriverTrackingStatus
import com.example.teqgastos.model.TrasladoTeqRuta
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

enum class MapTileStyle(val label: String, val jsKey: String) {
    VOYAGER("Mapa", "voyager"),
    DARK("Nocturno", "dark"),
    SATELLITE("Satélite", "satellite"),
    OFFLINE_VECTOR("Offline", "offline")
}

data class DriverLiveTelemetry(
    val lat: Double,
    val lng: Double,
    val headingDegrees: Double,
    val progress: Float,
    val kmRecorridos: Double,
    val kmRestantes: Double,
    val velocidadActualKmh: Int,
    val etaMinutos: Int,
    val proximoHito: String,
    val status: DriverTrackingStatus
) {
    val etaFormateado: String
        get() = when {
            etaMinutos <= 1 -> "Llegando"
            etaMinutos < 60 -> "${etaMinutos} min"
            else -> "${etaMinutos / 60}h ${etaMinutos % 60}m"
        }
}

object DriverTrackingEngine {

    fun buildRouteWaypoints(traslado: TrasladoTeqRuta): List<CoordenadaGps> {
        val list = mutableListOf(
            CoordenadaGps(traslado.origenLat, traslado.origenLng, traslado.origenNombre)
        )
        list.addAll(traslado.puntosRuta)
        list.add(
            CoordenadaGps(traslado.destinoLat, traslado.destinoLng, traslado.destinoNombre)
        )
        return list
    }

    /**
     * Interpola posición, rumbo, velocidad simulada, ETA y próximo hito sobre la polilínea de ruta.
     */
    fun computeTelemetry(
        traslado: TrasladoTeqRuta,
        conductor: ConductorFlota?,
        progress: Float,
        isPlaying: Boolean
    ): DriverLiveTelemetry {
        val clamped = progress.coerceIn(0f, 1f)
        val waypoints = buildRouteWaypoints(traslado)

        if (waypoints.size < 2) {
            return DriverLiveTelemetry(
                lat = traslado.origenLat,
                lng = traslado.origenLng,
                headingDegrees = 0.0,
                progress = clamped,
                kmRecorridos = 0.0,
                kmRestantes = traslado.kilometros,
                velocidadActualKmh = 0,
                etaMinutos = 0,
                proximoHito = traslado.destinoNombre,
                status = DriverTrackingStatus.DETENIDO
            )
        }

        // Calcular longitudes acumuladas en espacio de coordenadas para interpolación proporcional
        val segmentLengths = DoubleArray(waypoints.size - 1)
        var totalLength = 0.0
        for (i in 0 until waypoints.size - 1) {
            val dLat = waypoints[i + 1].lat - waypoints[i].lat
            val dLng = waypoints[i + 1].lng - waypoints[i].lng
            val len = hypot(dLat, dLng)
            segmentLengths[i] = len
            totalLength += len
        }

        val targetDist = clamped.toDouble() * totalLength
        var accumulated = 0.0
        var activeSegIndex = 0
        var localT = 0.0

        for (i in segmentLengths.indices) {
            val segLen = segmentLengths[i]
            if (accumulated + segLen >= targetDist || i == segmentLengths.lastIndex) {
                activeSegIndex = i
                localT = if (segLen > 0.0) ((targetDist - accumulated) / segLen).coerceIn(0.0, 1.0) else 0.0
                break
            }
            accumulated += segLen
        }

        val p1 = waypoints[activeSegIndex]
        val p2 = waypoints[activeSegIndex + 1]
        val lat = p1.lat + (p2.lat - p1.lat) * localT
        val lng = p1.lng + (p2.lng - p1.lng) * localT

        // Rumbo (bearing) en grados
        val heading = computeBearing(p1.lat, p1.lng, p2.lat, p2.lng)

        val kmRecorridos = (traslado.kilometros * clamped * 10.0).roundToInt() / 10.0
        val kmRestantes = ((traslado.kilometros - kmRecorridos).coerceAtLeast(0.0) * 10.0).roundToInt() / 10.0

        val baseSpeed = conductor?.velocidadPromedioKmh ?: 88
        val nearCheckpoint = localT > 0.85 && activeSegIndex < waypoints.lastIndex - 1
        val velocidadActual = when {
            clamped >= 0.995f -> 0
            !isPlaying -> 0
            nearCheckpoint -> (baseSpeed * 0.65).roundToInt()
            else -> baseSpeed + (sin(clamped * 35.0) * 6.0).roundToInt()
        }

        val effectiveSpeed = (if (velocidadActual > 20) velocidadActual else baseSpeed).coerceAtLeast(45)
        val etaMinutos = if (clamped >= 0.995f) 0 else ((kmRestantes / effectiveSpeed.toDouble()) * 60.0).roundToInt()

        val nextLabel = p2.etiqueta ?: traslado.destinoNombre
        val status = when {
            clamped >= 0.995f -> DriverTrackingStatus.EN_HOSPITAL
            !isPlaying -> DriverTrackingStatus.DETENIDO
            nearCheckpoint && nextLabel.contains("Peaje", ignoreCase = true) -> DriverTrackingStatus.EN_PEAJE
            else -> DriverTrackingStatus.EN_RUTA
        }

        return DriverLiveTelemetry(
            lat = lat,
            lng = lng,
            headingDegrees = heading,
            progress = clamped,
            kmRecorridos = kmRecorridos,
            kmRestantes = kmRestantes,
            velocidadActualKmh = velocidadActual,
            etaMinutos = etaMinutos,
            proximoHito = nextLabel,
            status = status
        )
    }

    private fun computeBearing(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val phi1 = Math.toRadians(lat1)
        val phi2 = Math.toRadians(lat2)
        val dLambda = Math.toRadians(lng2 - lng1)
        val y = sin(dLambda) * cos(phi2)
        val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(dLambda)
        return (Math.toDegrees(atan2(y, x)) + 360.0) % 360.0
    }
}
