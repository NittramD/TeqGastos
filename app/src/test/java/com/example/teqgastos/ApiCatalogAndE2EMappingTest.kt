package com.example.teqgastos

import com.example.teqgastos.data.remote.api.CategoriaGastoDto
import com.example.teqgastos.data.remote.api.CentroCostoDto
import com.example.teqgastos.data.remote.api.ConductorFlotaDto
import com.example.teqgastos.data.remote.api.GastoDto
import com.example.teqgastos.data.remote.api.RendicionDto
import com.example.teqgastos.data.remote.api.toSyncRequest
import com.example.teqgastos.model.DriverTrackingStatus
import com.example.teqgastos.model.EstadoGasto
import com.example.teqgastos.model.EstadoRendicion
import com.example.teqgastos.model.FormaPago
import com.example.teqgastos.model.SyncStatus
import com.example.teqgastos.model.TipoMoneda
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas unitarias de integración de catálogos de Combo Boxes y mapeo End-to-End con la API REST.
 */
class ApiCatalogAndE2EMappingTest {

    @Test
    fun centroCostoDto_toEntity_preservaIdCodigoNombreYCiudadDesdeApi() {
        val dto = CentroCostoDto(
            id = 7L,
            codigo = "CC-ET-07",
            nombre = "Clínica Universitaria Concepción",
            ciudad = "Hualpén",
            presupuestoClp = 4200000.0
        )

        val entity = dto.toEntity()

        assertEquals(7L, entity.id)
        assertEquals("CC-ET-07", entity.codigo)
        assertEquals("Clínica Universitaria Concepción", entity.nombre)
        assertEquals("Hualpén", entity.ciudad)
    }

    @Test
    fun categoriaGastoDto_toEntity_preservaTopeComprobanteEIconoPorDefecto() {
        val dtoSinIcono = CategoriaGastoDto(
            id = 9L,
            codigo = "TRASLADO",
            nombre = "Traslado Aeropuerto",
            topeMaximoClp = 35000.0,
            requiereComprobante = false,
            icono = null
        )

        val entity = dtoSinIcono.toEntity()

        assertEquals(9L, entity.id)
        assertEquals("Traslado Aeropuerto", entity.nombre)
        assertEquals(35000.0, entity.topeMaximoClp, 0.01)
        assertFalse(entity.requiereComprobante)
        assertEquals("receipt", entity.icono)
    }

    @Test
    fun rendicionDto_y_toSyncRequest_mantienenConsistenciaEndToEnd() {
        val dto = RendicionDto(
            id = 42L,
            titulo = "Mantención Preventiva Resonador",
            fechaInicio = "2026-12-10",
            fechaFin = "2026-12-12",
            tecnicoNombre = "Gerardo Galán",
            tecnicoRut = "17.482.913-K",
            centroCostoId = 2L,
            centroCostoNombre = "Hospital Las Higueras",
            fondoInicial = 120000.0,
            estado = "APROBADA_JEFATURA",
            idempotencyKey = "uuid-rend-42"
        )

        val entity = dto.toEntity(existingLocalId = 10L)
        assertEquals(10L, entity.id)
        assertEquals(EstadoRendicion.APROBADA_JEFATURA, entity.estado)
        assertEquals(SyncStatus.SYNCED, entity.syncStatus)

        val syncReq = entity.toSyncRequest()
        assertEquals("Mantención Preventiva Resonador", syncReq.titulo)
        assertEquals(2L, syncReq.centroCostoId)
        assertEquals("APROBADA_JEFATURA", syncReq.estado)
        assertEquals("uuid-rend-42", syncReq.idempotencyKey)
    }

    @Test
    fun gastoDto_toEntity_convierteMonedaFormaPagoYEstadoCorrectamente() {
        val dto = GastoDto(
            id = 101L,
            rendicionId = 42L,
            categoriaId = 1L,
            categoriaNombre = "Combustible",
            fechaGasto = "2026-12-10",
            rutProveedor = "99.520.000-7",
            nombreProveedor = "COPEC S.A.",
            nroComprobante = "998811",
            montoClp = 47250.0,
            tipoMoneda = "USD",
            montoOriginal = 50.0,
            tasaConversion = 945.0,
            formaPago = "TARJETA_CORPORATIVA",
            estado = "APROBADO",
            fotoComprobanteUrl = "http://10.0.2.2:3000/uploads/boleta_998811.jpg",
            idempotencyKey = "uuid-gasto-101"
        )

        val entity = dto.toEntity(localRendicionId = 10L)

        assertEquals(10L, entity.rendicionId)
        assertEquals(TipoMoneda.USD, entity.moneda)
        assertEquals(FormaPago.TARJETA_CORPORATIVA, entity.formaPago)
        assertEquals(EstadoGasto.APROBADO, entity.estadoGasto)
        assertTrue(entity.isSynced)
        assertEquals("http://10.0.2.2:3000/uploads/boleta_998811.jpg", entity.fotoComprobanteUri)
    }

    @Test
    fun conductorFlotaDto_toDomain_mapeaTelemetriaDesdeApi() {
        val dto = ConductorFlotaDto(
            id = "DRV-01",
            nombre = "Gerardo Galán",
            rut = "17.482.913-K",
            vehiculo = "Toyota Hilux 4x4",
            patente = "KZ-RT-42",
            tramoId = "TR-01",
            estado = "EN_PEAJE",
            lat = -36.885,
            lng = -72.825,
            velocidadKmh = 78.0,
            progreso = 0.45,
            especialidad = "Pabellón Quirúrgico",
            ultimaActualizacion = 1732550000000L
        )

        val domain = dto.toDomain()

        assertEquals("DRV-01", domain.id)
        assertEquals(DriverTrackingStatus.EN_PEAJE, domain.status)
        assertEquals(78, domain.velocidadPromedioKmh)
        assertEquals(0.45f, domain.progresoInicial, 0.001f)
    }
}
