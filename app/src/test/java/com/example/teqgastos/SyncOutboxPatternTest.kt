package com.example.teqgastos

import com.example.teqgastos.data.datastore.UserPreferences
import com.example.teqgastos.data.local.Converters
import com.example.teqgastos.data.local.entity.GastoEntity
import com.example.teqgastos.data.local.entity.RendicionConGastos
import com.example.teqgastos.data.local.entity.RendicionEntity
import com.example.teqgastos.data.remote.api.GastoDto
import com.example.teqgastos.data.remote.api.RendicionDto
import com.example.teqgastos.data.remote.api.toSyncRequest
import com.example.teqgastos.data.repository.OrdenBandeja
import com.example.teqgastos.data.repository.PaginaLista
import com.example.teqgastos.data.security.PasswordHasher
import com.example.teqgastos.model.EstadoGasto
import com.example.teqgastos.model.EstadoRendicion
import com.example.teqgastos.model.FormaPago
import com.example.teqgastos.model.SyncStatus
import com.example.teqgastos.model.TipoMoneda
import com.example.teqgastos.model.UserRole
import com.example.teqgastos.sync.SyncEngineState
import com.example.teqgastos.sync.SyncSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

/**
 * Pruebas unitarias para persistencia y sincronización robusta offline-first.
 * Verifica Outbox Pattern, idempotencia mediante UUIDs, TypeConverters, paginación y agregaciones.
 */
class SyncOutboxPatternTest {

    private val converters = Converters()

    @Test
    fun testSyncStatusTypeConverters() {
        for (status in SyncStatus.entries) {
            val serialized = converters.fromSyncStatus(status)
            assertEquals(status.name, serialized)
            assertEquals(status, converters.toSyncStatus(serialized))
        }
        assertEquals(SyncStatus.SYNCED, converters.toSyncStatus("UNKNOWN_STATUS_XYZ"))
    }

    @Test
    fun testGastoEntityOutboxDefaults() {
        val gasto1 = sampleGasto(nroComprobante = "FAC-12345", montoClp = 25000.0)
        val gasto2 = sampleGasto(nroComprobante = "FAC-12346", montoClp = 15000.0)

        assertEquals(SyncStatus.SYNCED, gasto1.syncStatus)
        assertNotNull(gasto1.idempotencyKey)
        assertTrue(gasto1.lastModified > 0L)
        assertNotEquals(gasto1.idempotencyKey, gasto2.idempotencyKey)
        UUID.fromString(gasto1.idempotencyKey)
    }

    @Test
    fun testRendicionEntityOutboxDefaults() {
        val rendicion = sampleRendicion(fondoInicial = 60000.0)

        assertEquals(SyncStatus.SYNCED, rendicion.syncStatus)
        assertNotNull(rendicion.idempotencyKey)
        assertTrue(rendicion.lastModified > 0L)
        UUID.fromString(rendicion.idempotencyKey)
    }

    @Test
    fun testSyncEngineStateAndSummary() {
        val summary = SyncSummary(
            gastosSincronizados = 3,
            rendicionesSincronizadas = 1,
            gastosEliminados = 1,
            indicadoresActualizados = true,
            timestamp = System.currentTimeMillis()
        )

        assertEquals(3, summary.gastosSincronizados)
        assertEquals(1, summary.rendicionesSincronizadas)
        assertEquals(1, summary.gastosEliminados)
        assertTrue(summary.indicadoresActualizados)

        val successState = SyncEngineState.Success(summary.timestamp, summary)
        assertEquals(summary, successState.summary)

        val syncingState = SyncEngineState.Syncing("Gasto #12345", 0.5f)
        assertEquals(0.5f, syncingState.progress, 0.001f)
        assertEquals("Gasto #12345", syncingState.item)
    }

    @Test
    fun testRestDtoMappersAndBaseUrlNormalization() {
        assertEquals("http://10.0.2.2:3000/", UserPreferences.normalizeBaseUrl("10.0.2.2:3000"))
        assertEquals("https://api.teqmed.cl/", UserPreferences.normalizeBaseUrl("https://api.teqmed.cl"))

        val rendDto = RendicionDto(
            id = 12L,
            titulo = "Calibración UCI Temuco",
            fechaInicio = "2026-11-20",
            fechaFin = "2026-11-22",
            tecnicoNombre = "Gerardo Galán",
            tecnicoRut = "17.482.913-K",
            centroCostoId = 6L,
            centroCostoNombre = "Hospital Regional Temuco",
            fondoInicial = 100000.0,
            estado = "APROBADA_JEFATURA",
            idempotencyKey = "uuid-rend-test-01"
        )
        val rendEntity = rendDto.toEntity(existingLocalId = 5L)
        assertEquals(5L, rendEntity.id)
        assertEquals(EstadoRendicion.APROBADA_JEFATURA, rendEntity.estado)

        val gastoDto = GastoDto(
            id = 44L,
            rendicionId = 12L,
            categoriaId = 1L,
            categoriaNombre = "Combustible",
            fechaGasto = "2026-11-21",
            rutProveedor = "99.520.000-7",
            nombreProveedor = "Copec Temuco",
            nroComprobante = "FAC-99120",
            montoClp = 35700.0,
            formaPago = "REEMBOLSO_PROPIO",
            estado = "APROBADO",
            idempotencyKey = "uuid-gasto-test-01"
        )
        val gastoEntity = gastoDto.toEntity(localRendicionId = 5L, existingLocalId = 9L)
        assertEquals(9L, gastoEntity.id)
        assertEquals(FormaPago.REEMBOLSO_PROPIO, gastoEntity.formaPago)

        val syncReq = gastoEntity.toSyncRequest(rendicionIdempotencyKey = rendEntity.idempotencyKey)
        assertEquals("uuid-rend-test-01", syncReq.rendicionIdempotencyKey)
        assertTrue(syncReq.esFacturaAfecta)
    }

    @Test
    fun testPasswordHasherAndUserRoleConverters() {
        val hash1 = PasswordHasher.hashPassword("miClave2026!")
        val hash2 = PasswordHasher.hashPassword("miClave2026!")
        assertNotEquals(hash1, hash2)
        assertTrue(PasswordHasher.verifyPassword("miClave2026!", hash1))
        assertFalse(PasswordHasher.verifyPassword("claveIncorrecta", hash1))
        assertEquals("17482913K", PasswordHasher.normalizeRutKey("17.482.913-k"))

        for (role in UserRole.entries) {
            assertEquals(role, converters.toUserRole(converters.fromUserRole(role)))
        }
    }

    @Test
    fun converters_estadoRendicionRoundTripYFallbackBorrador() {
        for (estado in EstadoRendicion.entries) {
            assertEquals(estado, converters.toEstadoRendicion(converters.fromEstadoRendicion(estado)))
        }
        assertEquals(EstadoRendicion.BORRADOR, converters.toEstadoRendicion("DESCONOCIDO"))
    }

    @Test
    fun converters_estadoGastoRoundTripYFallbackRegistrado() {
        for (estado in EstadoGasto.entries) {
            assertEquals(estado, converters.toEstadoGasto(converters.fromEstadoGasto(estado)))
        }
        assertEquals(EstadoGasto.REGISTRADO, converters.toEstadoGasto("INEXISTENTE"))
    }

    @Test
    fun converters_formaPagoRoundTripYFallbackReembolsoPropio() {
        for (forma in FormaPago.entries) {
            assertEquals(forma, converters.toFormaPago(converters.fromFormaPago(forma)))
        }
        assertEquals(FormaPago.REEMBOLSO_PROPIO, converters.toFormaPago("CHEQUE"))
    }

    @Test
    fun converters_tipoMonedaRoundTripYFallbackClp() {
        for (moneda in TipoMoneda.entries) {
            assertEquals(moneda, converters.toTipoMoneda(converters.fromTipoMoneda(moneda)))
        }
        assertEquals(TipoMoneda.CLP, converters.toTipoMoneda("JPY"))
    }

    @Test
    fun converters_userRoleFallbackTecnicoParaValorInvalido() {
        assertEquals(UserRole.TECNICO, converters.toUserRole("ADMIN_EXTERNO"))
        assertEquals(UserRole.TECNICO, converters.toUserRole(""))
    }

    @Test
    fun normalizeBaseUrl_vacioOEspaciosRetornaUrlPorDefectoDelEmulador() {
        assertEquals(UserPreferences.DEFAULT_API_BASE_URL, UserPreferences.normalizeBaseUrl(""))
        assertEquals(UserPreferences.DEFAULT_API_BASE_URL, UserPreferences.normalizeBaseUrl("   "))
    }

    @Test
    fun normalizeBaseUrl_agregaHttpYBarraFinalEnIpLan() {
        assertEquals("http://192.168.1.50:3000/", UserPreferences.normalizeBaseUrl("  192.168.1.50:3000  "))
    }

    @Test
    fun normalizeBaseUrl_noDuplicaBarraFinalExistente() {
        assertEquals("https://api.teqmed.cl/", UserPreferences.normalizeBaseUrl("https://api.teqmed.cl/"))
        assertEquals("http://127.0.0.1:3000/", UserPreferences.normalizeBaseUrl("http://127.0.0.1:3000/"))
    }

    @Test
    fun rendicionConGastos_calculaTotalesPorFormaDePagoYSaldoFondo() {
        val conjunto = RendicionConGastos(
            rendicion = sampleRendicion(fondoInicial = 150000.0),
            gastos = listOf(
                sampleGasto(montoClp = 40000.0, formaPago = FormaPago.FONDO_POR_RENDIR),
                sampleGasto(montoClp = 25000.0, formaPago = FormaPago.REEMBOLSO_PROPIO),
                sampleGasto(montoClp = 60000.0, formaPago = FormaPago.TARJETA_CORPORATIVA),
                sampleGasto(montoClp = 15000.0, formaPago = FormaPago.FONDO_POR_RENDIR)
            )
        )

        assertEquals(140000.0, conjunto.totalRendidoClp, 0.01)
        assertEquals(55000.0, conjunto.totalFondoRendirClp, 0.01)
        assertEquals(25000.0, conjunto.totalReembolsoTecnicoClp, 0.01)
        assertEquals(60000.0, conjunto.totalTarjetaCorporativaClp, 0.01)
        assertEquals(95000.0, conjunto.saldoFondoPorRendir, 0.01)
    }

    @Test
    fun rendicionConGastos_saldoFondoEsNegativoCuandoExcedeElAnticipo() {
        val conjunto = RendicionConGastos(
            rendicion = sampleRendicion(fondoInicial = 50000.0),
            gastos = listOf(
                sampleGasto(montoClp = 72000.0, formaPago = FormaPago.FONDO_POR_RENDIR)
            )
        )

        assertEquals(-22000.0, conjunto.saldoFondoPorRendir, 0.01)
    }

    @Test
    fun rendicionConGastos_cuentaObservacionesYPendientesSincronizar() {
        val conjunto = RendicionConGastos(
            rendicion = sampleRendicion(fondoInicial = 100000.0),
            gastos = listOf(
                sampleGasto(estadoGasto = EstadoGasto.APROBADO, isSynced = true),
                sampleGasto(estadoGasto = EstadoGasto.OBSERVADO, isSynced = false),
                sampleGasto(estadoGasto = EstadoGasto.OBSERVADO, isSynced = false)
            )
        )

        assertTrue(conjunto.tieneObservaciones)
        assertEquals(2, conjunto.cantidadGastosObservados)
        assertEquals(2, conjunto.gastosPendientesSincronizar)
    }

    @Test
    fun rendicionConGastos_sinGastosRetornaCerosYSaldoIgualAlFondoInicial() {
        val conjunto = RendicionConGastos(
            rendicion = sampleRendicion(fondoInicial = 80000.0),
            gastos = emptyList()
        )

        assertEquals(0.0, conjunto.totalRendidoClp, 0.01)
        assertEquals(80000.0, conjunto.saldoFondoPorRendir, 0.01)
        assertFalse(conjunto.tieneObservaciones)
        assertEquals(0, conjunto.gastosPendientesSincronizar)
    }

    @Test
    fun syncSummary_defaultsYEstadoErrorEnSyncEngineState() {
        val defaultSummary = SyncSummary()
        assertEquals(0, defaultSummary.gastosSincronizados)
        assertEquals(0, defaultSummary.rendicionesSincronizadas)
        assertFalse(defaultSummary.backendConectado)

        val err = SyncEngineState.Error("Sin conexión al servidor")
        assertEquals("Sin conexión al servidor", err.reason)
        assertTrue(err.lastAttemptTime > 0L)
    }

    @Test
    fun paginaLista_paginacionYClampingDeIndiceYOrdenesBandeja() {
        val items = (1..25).toList()

        assertEquals(0, PaginaLista.ultimoIndice(0))
        assertEquals(0, PaginaLista.ultimoIndice(10))
        assertEquals(1, PaginaLista.ultimoIndice(11))
        assertEquals(2, PaginaLista.ultimoIndice(25))

        val pag0 = PaginaLista.deLista(items, -3)
        assertEquals(0, pag0.indice)
        assertEquals((1..10).toList(), pag0.filas)

        val pagUltima = PaginaLista.deLista(items, 99)
        assertEquals(2, pagUltima.indice)
        assertEquals((21..25).toList(), pagUltima.filas)
        assertEquals(5, OrdenBandeja.entries.size)
    }

    private fun sampleRendicion(fondoInicial: Double = 60000.0) = RendicionEntity(
        titulo = "Mantención Hospital Clínico del Sur",
        fechaInicio = "2026-11-15",
        fechaFin = "2026-11-17",
        tecnicoNombre = "Gerardo Galán",
        tecnicoRut = "17.482.913-K",
        centroCostoId = 4L,
        centroCostoNombre = "Hospital Clínico del Sur",
        fondoInicial = fondoInicial,
        estado = EstadoRendicion.BORRADOR
    )

    private fun sampleGasto(
        nroComprobante: String = "FAC-100",
        montoClp: Double = 25000.0,
        formaPago: FormaPago = FormaPago.REEMBOLSO_PROPIO,
        estadoGasto: EstadoGasto = EstadoGasto.REGISTRADO,
        isSynced: Boolean = true
    ) = GastoEntity(
        rendicionId = 1L,
        categoriaId = 1L,
        categoriaNombre = "Combustible",
        montoOriginal = montoClp,
        montoClp = montoClp,
        formaPago = formaPago,
        rutProveedor = "99.520.000-7",
        nombreProveedor = "Copec S.A.",
        nroComprobante = nroComprobante,
        fechaGasto = "2026-11-17",
        estadoGasto = estadoGasto,
        isSynced = isSynced
    )
}
