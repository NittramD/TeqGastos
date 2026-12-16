package com.example.teqgastos

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.WorkManager
import com.example.teqgastos.data.local.AppDatabase
import com.example.teqgastos.data.local.entity.GastoEntity
import com.example.teqgastos.data.local.entity.RendicionEntity
import com.example.teqgastos.data.remote.RetrofitClient
import com.example.teqgastos.data.remote.api.LoginRequest
import com.example.teqgastos.model.FormaPago
import com.example.teqgastos.model.SyncStatus
import com.example.teqgastos.model.UserRole
import com.example.teqgastos.sync.SyncEngine
import com.example.teqgastos.sync.SyncEngineState
import com.example.teqgastos.sync.SyncWorker
import java.io.File
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Utiliza exclusivamente la variante -PteqRestTest=true y una API de pruebas desechable. */
@RunWith(AndroidJUnit4::class)
class SyncRestIntegrationTest {
    @Test fun idaYVueltaConDesconexionYReintentos() = runBlocking<Unit> {
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as TeqGastosApp
        assumeTrue(app.packageName == "com.example.teqgastos.tematest")
        val work = WorkManager.getInstance(app)
        // Solo este ensayo debe consumir las operaciones que estamos contando.
        work.cancelUniqueWork(SyncWorker.WORK_NAME).result.get()
        work.cancelUniqueWork(SyncWorker.ONE_TIME_WORK_NAME).result.get()
        val prefs = app.userPreferences
        val url = "http://10.0.2.2:3098/"
        prefs.setApiBaseUrl(url)
        RetrofitClient.setBaseUrl(url)
        val health = RetrofitClient.publicApiService.getHealth().body()
        check(health?.entorno == "test" && health.status == "online") { "Se requiere una API con NODE_ENV=test" }
        val testRut = "17.482.913-K"
        val testClave = "teqmed2026"
        val login = checkNotNull(RetrofitClient.authApiService.login(LoginRequest(testRut, testClave)).body())
        val userNombre = login.usuario?.nombre ?: "Técnico QA"
        val userRut = login.usuario?.rut ?: testRut
        app.tokenManager.saveTokens(login.accessToken, login.refreshToken, login.expiresIn)
        prefs.saveUserSession(userNombre, userRut, UserRole.TECNICO)
        val api = RetrofitClient.getTeqGastosApiService(app.tokenManager)
        val sync = SyncEngine.getInstance(app)
        val db = AppDatabase.getDatabase(app)
        val rendiciones = db.rendicionDao()
        val gastos = db.gastoDao()
        val folio = UUID.randomUUID().toString()
        val rendicion = RendicionEntity(
            titulo = "Prueba REST $folio", fechaInicio = "2026-12-01", fechaFin = "2026-12-02",
            tecnicoNombre = userNombre, tecnicoRut = userRut, centroCostoId = 1, centroCostoNombre = "Prueba",
            syncStatus = SyncStatus.PENDING_INSERT
        )
        val id = rendiciones.insertRendicion(rendicion)
        val gasto = GastoEntity(
            rendicionId = id, categoriaId = 1, categoriaNombre = "Prueba", montoOriginal = 3400.0, montoClp = 3400.0,
            formaPago = FormaPago.REEMBOLSO_PROPIO, rutProveedor = "99.520.000-7", nombreProveedor = "Proveedor QA",
            nroComprobante = folio, fechaGasto = "2026-12-01", syncStatus = SyncStatus.PENDING_INSERT
        )
        val gastoId = gastos.insertGasto(gasto)
        val recibo = File(app.cacheDir, "$folio.png")
        try {
            prefs.setApiBaseUrl("http://127.0.0.1:1/")
            assertTrue(sync.sincronizarTodo().isFailure)
            assertTrue(sync.syncState.value is SyncEngineState.Error)
            assertEquals(SyncStatus.PENDING_INSERT, gastos.getGastoById(gastoId)?.syncStatus)
            prefs.setApiBaseUrl(url)
            gastos.updateGasto(gasto.copy(id = gastoId, fotoComprobanteUri = recibo.toURI().toString()))
            assertTrue("No debe confirmar un comprobante ilegible", sync.sincronizarTodo().isFailure)
            assertEquals(SyncStatus.FAILED, gastos.getGastoById(gastoId)?.syncStatus)
            recibo.writeBytes(android.util.Base64.decode(
                "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=",
                android.util.Base64.DEFAULT
            ))
            val resultado = sync.sincronizarTodo().getOrThrow()
            assertEquals(1, resultado.gastosSincronizados)
            assertTrue(db.catalogDao().countCentrosCosto() > 0 && db.catalogDao().countCategorias() > 0)
            val remoto = checkNotNull(api.getRendicionByKey(rendicion.idempotencyKey).body()?.rendicion)
            val guardado = api.getAllGastos().body()!!.gastos.single { it.idempotencyKey == gasto.idempotencyKey }
            assertEquals(remoto.id, guardado.rendicionId)
            assertTrue(guardado.fotoComprobanteUrl?.startsWith("http") == true)
            val duplicado = gastos.insertGasto(gasto.copy(idempotencyKey = UUID.randomUUID().toString()))
            assertTrue("HTTP 409 no es éxito", sync.sincronizarTodo().isFailure)
            assertEquals(SyncStatus.FAILED, gastos.getGastoById(duplicado)?.syncStatus)
            gastos.deleteGasto(checkNotNull(gastos.getGastoById(duplicado)))
            gastos.deleteGasto(checkNotNull(gastos.getGastoById(gastoId)))
            sync.sincronizarTodo().getOrThrow()
            val recuperado = checkNotNull(gastos.getGastoByIdempotencyKey(gasto.idempotencyKey))
            assertEquals(id, recuperado.rendicionId)
            assertEquals(SyncStatus.SYNCED, recuperado.syncStatus)
            assertEquals(3400.0, recuperado.montoClp, 0.0)
            gastos.updateSyncStatus(recuperado.id, SyncStatus.PENDING_DELETE)
            assertEquals(1, sync.sincronizarTodo().getOrThrow().gastosEliminados)
            assertNull(gastos.getGastoByIdempotencyKey(gasto.idempotencyKey))
            assertTrue(api.getAllGastos().body()!!.gastos.none { it.idempotencyKey == gasto.idempotencyKey })
            assertTrue(api.deleteRendicion(remoto.id).isSuccessful)
            sync.sincronizarTodo().getOrThrow()
            assertNull(rendiciones.getRendicionByIdempotencyKey(rendicion.idempotencyKey))
        } finally {
            prefs.setApiBaseUrl(url)
            recibo.delete()
        }
    }
}
