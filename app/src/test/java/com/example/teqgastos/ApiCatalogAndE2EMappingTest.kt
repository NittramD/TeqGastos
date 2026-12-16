package com.example.teqgastos

import com.example.teqgastos.data.local.entity.GastoEntity
import com.example.teqgastos.data.local.entity.RendicionEntity
import com.example.teqgastos.data.remote.api.AuditoriaDto
import com.example.teqgastos.data.remote.api.CategoriaGastoDto
import com.example.teqgastos.data.remote.api.CentroCostoDto
import com.example.teqgastos.data.remote.api.ConductorFlotaDto
import com.example.teqgastos.data.remote.api.CoordenadaGpsDto
import com.example.teqgastos.data.remote.api.GastoDto
import com.example.teqgastos.data.remote.api.RendicionDto
import com.example.teqgastos.data.remote.api.TrasladoTeqRutaDto
import com.example.teqgastos.data.remote.api.toSyncRequest
import com.example.teqgastos.model.DriverTrackingStatus
import com.example.teqgastos.model.EstadoGasto
import com.example.teqgastos.model.EstadoRendicion
import com.example.teqgastos.model.FormaPago
import com.example.teqgastos.model.SyncStatus
import com.example.teqgastos.model.TipoMoneda
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
    fun centroCostoDto_presupuestoPorDefectoEsCero() {
        val dto = CentroCostoDto(
            id = 1L,
            codigo = "CC-01",
            nombre = "Hospital Base",
            ciudad = "Concepción"
        )

        assertEquals(0.0, dto.presupuestoClp, 0.001)
        assertEquals("CC-01", dto.toEntity().codigo)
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
    fun categoriaGastoDto_toEntity_preservaIconoPersonalizadoYRequiereComprobante() {
        val dto = CategoriaGastoDto(
            id = 1L,
            codigo = "COMB",
            nombre = "Combustible",
            topeMaximoClp = 60000.0,
            requiereComprobante = true,
            icono = "local_gas_station"
        )

        val entity = dto.toEntity()

        assertTrue(entity.requiereComprobante)
        assertEquals("local_gas_station", entity.icono)
        assertEquals(60000.0, entity.topeMaximoClp, 0.01)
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
    fun rendicionDto_toEntity_estadoDesconocidoRetornaBorrador() {
        val dto = sampleRendicionDto(estado = "ESTADO_INEXISTENTE")

        val entity = dto.toEntity()

        assertEquals(EstadoRendicion.BORRADOR, entity.estado)
        assertEquals(0L, entity.id)
    }

    @Test
    fun rendicionDto_toEntity_estadoEnMinusculasSeNormaliza() {
        val dto = sampleRendicionDto(estado = "reembolsada")

        val entity = dto.toEntity()

        assertEquals(EstadoRendicion.REEMBOLSADA, entity.estado)
    }

    @Test
    fun rendicionDto_toEntity_todosLosEstadosValidosSeMapeanExactamente() {
        for (estado in EstadoRendicion.entries) {
            val entity = sampleRendicionDto(estado = estado.name).toEntity()
            assertEquals(estado, entity.estado)
            assertEquals(SyncStatus.SYNCED, entity.syncStatus)
        }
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
    fun gastoDto_toEntity_monedaInvalidaRetornaClpPorDefecto() {
        val entity = sampleGastoDto(tipoMoneda = "EUR").toEntity(localRendicionId = 3L)

        assertEquals(TipoMoneda.CLP, entity.moneda)
    }

    @Test
    fun gastoDto_toEntity_monedaUfEnMinusculasSeConvierteAUf() {
        val entity = sampleGastoDto(
            tipoMoneda = "uf",
            montoOriginal = 2.0,
            tasaConversion = 38250.0,
            montoClp = 76500.0
        ).toEntity(localRendicionId = 3L)

        assertEquals(TipoMoneda.UF, entity.moneda)
        assertEquals(2.0, entity.montoOriginal, 0.001)
        assertEquals(38250.0, entity.tipoCambio, 0.01)
    }

    @Test
    fun gastoDto_toEntity_aliasTarjetaEmpresaMapeaATarjetaCorporativa() {
        val entity = sampleGastoDto(formaPago = "tarjeta_empresa").toEntity(localRendicionId = 5L)

        assertEquals(FormaPago.TARJETA_CORPORATIVA, entity.formaPago)
    }

    @Test
    fun gastoDto_toEntity_formaPagoDesconocidaRetornaReembolsoPropio() {
        val entity = sampleGastoDto(formaPago = "EFECTIVO_EXTERNO").toEntity(localRendicionId = 5L)

        assertEquals(FormaPago.REEMBOLSO_PROPIO, entity.formaPago)
    }

    @Test
    fun gastoDto_toEntity_estadosObservadoRechazadoYFallbackRegistrado() {
        assertEquals(EstadoGasto.OBSERVADO, sampleGastoDto(estado = "OBSERVADO").toEntity(1L).estadoGasto)
        assertEquals(EstadoGasto.RECHAZADO, sampleGastoDto(estado = "rechazado").toEntity(1L).estadoGasto)
        assertEquals(EstadoGasto.REGISTRADO, sampleGastoDto(estado = "PENDIENTE_OTRO").toEntity(1L).estadoGasto)
    }

    @Test
    fun gastoDto_toEntity_priorizaFotoUrlSobreFotoUriLocal() {
        val dto = sampleGastoDto(
            fotoComprobanteUri = "content://local/boleta.jpg",
            fotoComprobanteUrl = "http://10.0.2.2:3000/uploads/boleta.jpg"
        )

        val entity = dto.toEntity(localRendicionId = 2L)

        assertEquals("http://10.0.2.2:3000/uploads/boleta.jpg", entity.fotoComprobanteUri)
    }

    @Test
    fun gastoDto_toSyncRequest_detectaFacturaAfectaPorPrefijoFac() {
        val entity = sampleGastoEntity(nroComprobante = "fac-55102")

        val req = entity.toSyncRequest(rendicionIdempotencyKey = "rend-key-1")

        assertTrue(req.esFacturaAfecta)
        assertEquals("rend-key-1", req.rendicionIdempotencyKey)
    }

    @Test
    fun gastoDto_toSyncRequest_noMarcaFacturaAfectaEnBoletasOTag() {
        val boletaReq = sampleGastoEntity(nroComprobante = "BOL-9012").toSyncRequest("rend-key-1")
        val tagReq = sampleGastoEntity(nroComprobante = "TAG-4401").toSyncRequest("rend-key-1")

        assertFalse(boletaReq.esFacturaAfecta)
        assertFalse(tagReq.esFacturaAfecta)
    }

    @Test
    fun gastoEntity_toSyncRequest_omiteContentUriComoFotoUrlSiNoSeSubio() {
        val localOnly = sampleGastoEntity(fotoComprobanteUri = "content://media/external/images/12")
            .toSyncRequest("rend-key-2")
        val uploaded = sampleGastoEntity(fotoComprobanteUri = "content://media/external/images/12")
            .toSyncRequest("rend-key-2", uploadedComprobanteUrl = "https://api.teqmed.cl/uploads/12.jpg")

        assertNull(localOnly.fotoComprobanteUrl)
        assertEquals("https://api.teqmed.cl/uploads/12.jpg", uploaded.fotoComprobanteUrl)
    }

    @Test
    fun auditoriaDto_toEntity_reasignaLocalRendicionIdYReseteaIdLocal() {
        val dto = AuditoriaDto(
            id = 88L,
            rendicionId = 42L,
            usuarioNombre = "Dra. Marcela Fuentes",
            usuarioRut = "12.839.210-4",
            accion = "APROBACION_JEFE",
            detalle = "Aprobada sin observaciones.",
            fechaHora = "2026-12-12 11:30:00",
            timestamp = 1797080000000L
        )

        val entity = dto.toEntity(localRendicionId = 9L)

        assertEquals(0L, entity.id)
        assertEquals(9L, entity.rendicionId)
        assertEquals("APROBACION_JEFE", entity.accion)
        assertEquals("12.839.210-4", entity.usuarioRut)
    }

    @Test
    fun trasladoYConductorDto_toDomain_mapeanWaypointsYFallbackDeEstado() {
        val tramoDto = TrasladoTeqRutaDto(
            id = "TR-01",
            tramo = "Concepción -> Los Ángeles",
            kilometros = 132.5,
            peajesClp = 4900.0,
            combustibleClp = 23800.0,
            fecha = "2026-12-10",
            origenNombre = "Base Concepción",
            origenLat = -36.8270,
            origenLng = -73.0503,
            destinoNombre = "Hospital Los Ángeles",
            destinoLat = -37.4697,
            destinoLng = -72.3537,
            puntosRuta = listOf(CoordenadaGpsDto(-36.8850, -72.8250, "Peaje Chaimávida")),
            peajesDetalle = listOf("Peaje Chaimávida")
        )
        val tramo = tramoDto.toDomain()
        assertEquals(1, tramo.puntosRuta.size)
        assertEquals("Peaje Chaimávida", tramo.puntosRuta.first().etiqueta)

        val conductorInvalido = ConductorFlotaDto(
            id = "DRV-01",
            nombre = "Gerardo Galán",
            rut = "17.482.913-K",
            vehiculo = "Toyota Hilux 4x4",
            patente = "KZ-RT-42",
            tramoId = "TR-01",
            estado = "ESTADO_DESCONOCIDO",
            lat = -36.885,
            lng = -72.825,
            velocidadKmh = 78.0,
            progreso = 0.45,
            especialidad = "Pabellón Quirúrgico",
            ultimaActualizacion = 1732550000000L
        ).toDomain()

        assertEquals(DriverTrackingStatus.EN_RUTA, conductorInvalido.status)
        assertEquals(78, conductorInvalido.velocidadPromedioKmh)
        assertEquals(0.45f, conductorInvalido.progresoInicial, 0.001f)
    }

    private fun sampleRendicionDto(estado: String = "BORRADOR") = RendicionDto(
        id = 1L,
        titulo = "Comisión Técnica",
        fechaInicio = "2026-12-10",
        fechaFin = "2026-12-11",
        tecnicoNombre = "Gerardo Galán",
        tecnicoRut = "17.482.913-K",
        centroCostoId = 1L,
        centroCostoNombre = "Hospital Regional",
        fondoInicial = 100000.0,
        estado = estado,
        idempotencyKey = "key-rend-sample"
    )

    private fun sampleGastoDto(
        tipoMoneda: String = "CLP",
        montoOriginal: Double = 10000.0,
        tasaConversion: Double = 1.0,
        montoClp: Double = 10000.0,
        formaPago: String = "REEMBOLSO_PROPIO",
        estado: String = "REGISTRADO",
        fotoComprobanteUri: String? = null,
        fotoComprobanteUrl: String? = null
    ) = GastoDto(
        id = 10L,
        rendicionId = 1L,
        categoriaId = 1L,
        categoriaNombre = "Combustible",
        fechaGasto = "2026-12-10",
        rutProveedor = "99.520.000-7",
        nombreProveedor = "COPEC S.A.",
        nroComprobante = "BOL-100",
        montoClp = montoClp,
        tipoMoneda = tipoMoneda,
        montoOriginal = montoOriginal,
        tasaConversion = tasaConversion,
        formaPago = formaPago,
        estado = estado,
        fotoComprobanteUri = fotoComprobanteUri,
        fotoComprobanteUrl = fotoComprobanteUrl,
        idempotencyKey = "key-gasto-sample"
    )

    private fun sampleGastoEntity(
        nroComprobante: String = "BOL-100",
        fotoComprobanteUri: String? = null
    ) = GastoEntity(
        id = 1L,
        rendicionId = 2L,
        categoriaId = 1L,
        categoriaNombre = "Combustible",
        montoOriginal = 20000.0,
        montoClp = 20000.0,
        formaPago = FormaPago.FONDO_POR_RENDIR,
        rutProveedor = "99.520.000-7",
        nombreProveedor = "COPEC S.A.",
        nroComprobante = nroComprobante,
        fechaGasto = "2026-12-10",
        fotoComprobanteUri = fotoComprobanteUri
    )
}
