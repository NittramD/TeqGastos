package com.example.teqgastos

import com.example.teqgastos.feature.mapa.DriverLiveTelemetry
import com.example.teqgastos.feature.mapa.DriverTrackingEngine
import com.example.teqgastos.feature.mapa.MapTileStyle
import com.example.teqgastos.model.ConductorFlota
import com.example.teqgastos.model.CoordenadaGps
import com.example.teqgastos.model.DriverTrackingStatus
import com.example.teqgastos.model.TrasladoTeqRuta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TeqRutaMapViewerTest {

    @Test
    fun trasladoTeqRuta_construyePolilineaYCoordenadasEnChile() {
        val tramo = sampleTramoConcepcionLosAngeles()

        val ruta = DriverTrackingEngine.buildRouteWaypoints(tramo)
        assertEquals(4, ruta.size)
        assertTrue(tramo.kilometros > 0)
        assertTrue(tramo.combustibleClp > 0)
        assertTrue(tramo.peajesClp >= 0)
        for (punto in ruta) {
            assertTrue("Latitud válida en Chile (${punto.lat})", punto.lat in -45.0..-30.0)
            assertTrue("Longitud válida en Chile (${punto.lng})", punto.lng in -76.0..-69.0)
        }
    }

    @Test
    fun driverTrackingEngine_interpolaProgresoYDistancia() {
        val tramo = sampleTramoConcepcionChillan()
        val conductor = sampleConductor(tramo.id, velocidad = 80)

        val telemetry = DriverTrackingEngine.computeTelemetry(
            traslado = tramo,
            conductor = conductor,
            progress = 0.5f,
            isPlaying = true
        )
        assertEquals(50.0, telemetry.kmRecorridos, 1.0)
        assertEquals(50.0, telemetry.kmRestantes, 1.0)
        assertTrue(telemetry.velocidadActualKmh > 0)
    }

    @Test
    fun coordenadaGps_dataClassEqualityAndLabel() {
        val coord1 = CoordenadaGps(-36.8270, -73.0503, "TEQMED")
        val coord2 = CoordenadaGps(-36.8270, -73.0503, "TEQMED")
        val coord3 = CoordenadaGps(-37.4697, -72.3537, "Los Ángeles")
        assertEquals(coord1, coord2)
        assertNotEquals(coord1, coord3)
        assertEquals("TEQMED", coord1.etiqueta)
    }

    @Test
    fun buildRouteWaypoints_sinPuntosIntermediosContieneSoloOrigenYDestino() {
        val tramo = sampleTramoDirecto(
            origenLat = -36.8270, origenLng = -73.0503,
            destinoLat = -36.7262, destinoLng = -73.1166
        )

        val waypoints = DriverTrackingEngine.buildRouteWaypoints(tramo)

        assertEquals(2, waypoints.size)
        assertEquals(tramo.origenNombre, waypoints.first().etiqueta)
        assertEquals(tramo.destinoNombre, waypoints.last().etiqueta)
    }

    @Test
    fun computeTelemetry_progresoCeroUbicaEnOrigenYKmRecorridosCero() {
        val tramo = sampleTramoConcepcionLosAngeles()
        val telemetry = DriverTrackingEngine.computeTelemetry(tramo, sampleConductor(tramo.id), 0f, true)

        assertEquals(tramo.origenLat, telemetry.lat, 0.0001)
        assertEquals(tramo.origenLng, telemetry.lng, 0.0001)
        assertEquals(0.0, telemetry.kmRecorridos, 0.01)
        assertEquals(tramo.kilometros, telemetry.kmRestantes, 0.01)
        assertEquals(DriverTrackingStatus.EN_RUTA, telemetry.status)
    }

    @Test
    fun computeTelemetry_progresoUnoMarcaEstadoEnHospitalYVelocidadCero() {
        val tramo = sampleTramoConcepcionLosAngeles()
        val telemetry = DriverTrackingEngine.computeTelemetry(tramo, sampleConductor(tramo.id), 1.0f, true)

        assertEquals(tramo.destinoLat, telemetry.lat, 0.0001)
        assertEquals(tramo.destinoLng, telemetry.lng, 0.0001)
        assertEquals(0, telemetry.velocidadActualKmh)
        assertEquals(0, telemetry.etaMinutos)
        assertEquals(DriverTrackingStatus.EN_HOSPITAL, telemetry.status)
        assertEquals("Llegando", telemetry.etaFormateado)
    }

    @Test
    fun computeTelemetry_enPausaMarcaDetenidoYVelocidadCero() {
        val tramo = sampleTramoConcepcionLosAngeles()
        val telemetry = DriverTrackingEngine.computeTelemetry(tramo, sampleConductor(tramo.id), 0.4f, isPlaying = false)

        assertEquals(DriverTrackingStatus.DETENIDO, telemetry.status)
        assertEquals(0, telemetry.velocidadActualKmh)
        assertTrue(telemetry.etaMinutos > 0)
    }

    @Test
    fun computeTelemetry_progresoNegativoSeAcotaACero() {
        val tramo = sampleTramoConcepcionChillan()
        val telemetry = DriverTrackingEngine.computeTelemetry(tramo, sampleConductor(tramo.id), -0.35f, true)

        assertEquals(0f, telemetry.progress, 0.0001f)
        assertEquals(tramo.origenLat, telemetry.lat, 0.0001)
    }

    @Test
    fun computeTelemetry_progresoMayorAUnoSeAcotaAUno() {
        val tramo = sampleTramoConcepcionChillan()
        val telemetry = DriverTrackingEngine.computeTelemetry(tramo, sampleConductor(tramo.id), 1.75f, true)

        assertEquals(1f, telemetry.progress, 0.0001f)
        assertEquals(DriverTrackingStatus.EN_HOSPITAL, telemetry.status)
        assertEquals(0.0, telemetry.kmRestantes, 0.01)
    }

    @Test
    fun computeTelemetry_cercaDePeajeCambiaEstadoAEnPeajeYReduceVelocidad() {
        val tramo = TrasladoTeqRuta(
            id = "TR-PEAJE",
            tramo = "A -> B",
            kilometros = 100.0,
            peajesClp = 3000.0,
            combustibleClp = 12000.0,
            fecha = "2026-12-01",
            origenNombre = "Origen",
            origenLat = -36.0,
            origenLng = -73.0,
            destinoNombre = "Hospital",
            destinoLat = -38.0,
            destinoLng = -73.0,
            puntosRuta = listOf(CoordenadaGps(-37.0, -73.0, "Peaje Sur")),
            tiempoEstimado = "1h 15m"
        )
        // Mitad del tramo está en -37.0 (50%); en 0.47 localT = 0.94 (> 0.85) acercándose al Peaje Sur
        val conductor = sampleConductor(tramo.id, velocidad = 100)
        val telemetry = DriverTrackingEngine.computeTelemetry(tramo, conductor, 0.47f, isPlaying = true)

        assertEquals(DriverTrackingStatus.EN_PEAJE, telemetry.status)
        assertEquals("Peaje Sur", telemetry.proximoHito)
        assertEquals(65, telemetry.velocidadActualKmh)
    }

    @Test
    fun computeTelemetry_conductorNuloUsaVelocidadBase88Kmh() {
        val tramo = sampleTramoDirecto(-36.0, -73.0, -37.0, -73.0)
        val telemetry = DriverTrackingEngine.computeTelemetry(tramo, conductor = null, progress = 0.3f, isPlaying = true)

        assertTrue(telemetry.velocidadActualKmh in 80..96)
        assertEquals(DriverTrackingStatus.EN_RUTA, telemetry.status)
    }

    @Test
    fun computeTelemetry_rumboHaciaElNorteEsCercanoACeroGrados() {
        val tramo = sampleTramoDirecto(origenLat = -37.0, origenLng = -73.0, destinoLat = -36.0, destinoLng = -73.0)
        val telemetry = DriverTrackingEngine.computeTelemetry(tramo, null, 0.5f, true)

        assertTrue("Rumbo norte debe ser ~0° o ~360° (fue ${telemetry.headingDegrees})",
            telemetry.headingDegrees < 1.0 || telemetry.headingDegrees > 359.0)
    }

    @Test
    fun computeTelemetry_rumboHaciaElEsteEsCercanoA90Grados() {
        val tramo = sampleTramoDirecto(origenLat = -37.0, origenLng = -73.0, destinoLat = -37.0, destinoLng = -72.0)
        val telemetry = DriverTrackingEngine.computeTelemetry(tramo, null, 0.5f, true)

        assertEquals(90.0, telemetry.headingDegrees, 1.5)
    }

    @Test
    fun computeTelemetry_rumboHaciaElSurEsCercanoA180Grados() {
        val tramo = sampleTramoDirecto(origenLat = -36.0, origenLng = -73.0, destinoLat = -37.0, destinoLng = -73.0)
        val telemetry = DriverTrackingEngine.computeTelemetry(tramo, null, 0.5f, true)

        assertEquals(180.0, telemetry.headingDegrees, 1.0)
    }

    @Test
    fun computeTelemetry_rumboHaciaElOesteEsCercanoA270Grados() {
        val tramo = sampleTramoDirecto(origenLat = -37.0, origenLng = -72.0, destinoLat = -37.0, destinoLng = -73.0)
        val telemetry = DriverTrackingEngine.computeTelemetry(tramo, null, 0.5f, true)

        assertEquals(270.0, telemetry.headingDegrees, 1.5)
    }

    @Test
    fun etaFormateado_muestraLlegandoCuandoQuedaUnMinutoOMenos() {
        assertEquals("Llegando", sampleTelemetry(etaMinutos = 0).etaFormateado)
        assertEquals("Llegando", sampleTelemetry(etaMinutos = 1).etaFormateado)
    }

    @Test
    fun etaFormateado_muestraSoloMinutosCuandoEsMenorA60() {
        assertEquals("12 min", sampleTelemetry(etaMinutos = 12).etaFormateado)
        assertEquals("59 min", sampleTelemetry(etaMinutos = 59).etaFormateado)
    }

    @Test
    fun etaFormateado_muestraHorasYMinutosCuandoEs60OMas() {
        assertEquals("1h 0m", sampleTelemetry(etaMinutos = 60).etaFormateado)
        assertEquals("2h 15m", sampleTelemetry(etaMinutos = 135).etaFormateado)
    }

    @Test
    fun mapTileStyle_contieneCuatroCapasConClavesJsUnicas() {
        val estilos = MapTileStyle.entries
        assertEquals(4, estilos.size)
        assertEquals(4, estilos.map { it.jsKey }.toSet().size)
        assertTrue(estilos.any { it == MapTileStyle.OFFLINE_VECTOR && it.jsKey == "offline" })
    }

    @Test
    fun driverTrackingStatus_todosLosEstadosTienenEtiquetaLegible() {
        assertEquals(4, DriverTrackingStatus.entries.size)
        DriverTrackingStatus.entries.forEach { estado ->
            assertTrue(estado.label.isNotBlank())
        }
    }

    private fun sampleTramoConcepcionLosAngeles() = TrasladoTeqRuta(
        id = "TR-TEST-01",
        tramo = "Concepción ➔ Los Ángeles",
        kilometros = 132.5,
        peajesClp = 4900.0,
        combustibleClp = 23800.0,
        fecha = "2026-12-01",
        origenNombre = "Base Concepción",
        origenLat = -36.8270,
        origenLng = -73.0503,
        destinoNombre = "Hospital Los Ángeles",
        destinoLat = -37.4697,
        destinoLng = -72.3537,
        puntosRuta = listOf(
            CoordenadaGps(-36.8850, -72.8250, "Peaje Chaimávida"),
            CoordenadaGps(-37.0340, -72.4040, "Enlace Cabrero")
        ),
        peajesDetalle = listOf("Peaje Chaimávida", "Peaje Cabrero"),
        tiempoEstimado = "1h 45m"
    )

    private fun sampleTramoConcepcionChillan() = TrasladoTeqRuta(
        id = "TR-TEST-02",
        tramo = "Concepción ➔ Chillán",
        kilometros = 100.0,
        peajesClp = 4700.0,
        combustibleClp = 18000.0,
        fecha = "2026-12-01",
        origenNombre = "Origen",
        origenLat = -36.8270,
        origenLng = -73.0503,
        destinoNombre = "Destino",
        destinoLat = -36.6066,
        destinoLng = -72.1034,
        puntosRuta = listOf(CoordenadaGps(-36.7450, -72.7630, "Peaje Agua Amarilla")),
        peajesDetalle = listOf("Peaje Agua Amarilla"),
        tiempoEstimado = "1h 15m"
    )

    private fun sampleTramoDirecto(
        origenLat: Double,
        origenLng: Double,
        destinoLat: Double,
        destinoLng: Double
    ) = TrasladoTeqRuta(
        id = "TR-DIRECTO",
        tramo = "Origen -> Destino",
        kilometros = 90.0,
        peajesClp = 0.0,
        combustibleClp = 10000.0,
        fecha = "2026-12-01",
        origenNombre = "Origen",
        origenLat = origenLat,
        origenLng = origenLng,
        destinoNombre = "Destino",
        destinoLat = destinoLat,
        destinoLng = destinoLng
    )

    private fun sampleConductor(tramoId: String, velocidad: Int = 80) = ConductorFlota(
        id = "DRV-TEST",
        nombre = "Conductor Prueba",
        rut = "11.111.111-1",
        vehiculo = "Vehículo Servicio",
        patente = "AA-BB-11",
        tramoId = tramoId,
        status = DriverTrackingStatus.EN_RUTA,
        velocidadPromedioKmh = velocidad,
        progresoInicial = 0.5f,
        especialidad = "Servicio Técnico"
    )

    private fun sampleTelemetry(etaMinutos: Int) = DriverLiveTelemetry(
        lat = -36.8270,
        lng = -73.0503,
        headingDegrees = 120.0,
        progress = 0.5f,
        kmRecorridos = 50.0,
        kmRestantes = 50.0,
        velocidadActualKmh = 80,
        etaMinutos = etaMinutos,
        proximoHito = "Destino",
        status = DriverTrackingStatus.EN_RUTA
    )
}
