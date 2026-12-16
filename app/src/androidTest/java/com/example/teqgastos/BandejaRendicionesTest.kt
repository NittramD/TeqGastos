package com.example.teqgastos

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.teqgastos.data.datastore.UserSession
import com.example.teqgastos.data.local.AppDatabase
import com.example.teqgastos.data.local.entity.GastoEntity
import com.example.teqgastos.data.local.entity.RendicionEntity
import com.example.teqgastos.data.repository.BandejaRendiciones
import com.example.teqgastos.data.repository.OrdenBandeja
import com.example.teqgastos.model.EstadoRendicion
import com.example.teqgastos.model.FormaPago
import com.example.teqgastos.model.SyncStatus
import com.example.teqgastos.model.UserRole
import com.example.teqgastos.ui.screens.BandejaScreen
import com.example.teqgastos.ui.theme.TeqGastosTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BandejaRendicionesTest {
    @get:Rule val compose = createComposeRule()
    private lateinit var db: AppDatabase
    private val rut = "11111111K"

    @Before fun preparar() {
        db = Room.inMemoryDatabaseBuilder(InstrumentationRegistry.getInstrumentation().targetContext, AppDatabase::class.java).build()
    }

    @After fun cerrar() { db.close() }

    private fun rendicion(id: Int, estado: EstadoRendicion, tecnico: String = "11.111.111-k") = RendicionEntity(
        id = id.toLong(), titulo = "Visita $id", fechaInicio = "2026-12-01", fechaFin = "2026-12-02",
        tecnicoNombre = "Técnico", tecnicoRut = tecnico, centroCostoId = 1, centroCostoNombre = "Clínica Norte",
        fondoInicial = id * 1000.0, estado = estado, createdAt = 100
    )

    private fun gasto(rendicionId: Long) = GastoEntity(
        rendicionId = rendicionId, categoriaId = 1, categoriaNombre = "Peaje", montoOriginal = 1250.0,
        montoClp = 1250.0, formaPago = FormaPago.REEMBOLSO_PROPIO, rutProveedor = "", nombreProveedor = "Peaje",
        nroComprobante = "1", fechaGasto = "2026-12-01"
    )

    @Test fun paginaEstableConEmpatesYUltimaPaginaQueDesaparece() = runBlocking {
        val bandeja = BandejaRendiciones(db, UserRole.TECNICO)
        for (i in 1..11) db.rendicionDao().insertRendicion(rendicion(i, EstadoRendicion.BORRADOR))
        db.rendicionDao().insertRendicion(rendicion(12, EstadoRendicion.ENVIADA, "OTRO"))
        val primera = bandeja.pagina(rut, "", null, OrdenBandeja.FECHA_DESC, 0).first()
        assertEquals((11L downTo 2L).toList(), primera.filas.map { it.id })
        val ultima = bandeja.pagina(rut, "clinica", null, OrdenBandeja.FECHA_DESC, 1)
        assertEquals(listOf(1L), ultima.first().filas.map { it.id })
        db.rendicionDao().deleteRendicion(rendicion(1, EstadoRendicion.BORRADOR))
        val reducida = ultima.first()
        assertEquals(0, reducida.indice)
        assertEquals(10, reducida.total)
        assertEquals(2L, bandeja.pagina(rut, "", null, OrdenBandeja.FONDO_ASC, 0).first().filas.first().id)
        assertEquals(0, bandeja.pagina(rut, "", EstadoRendicion.ENVIADA, OrdenBandeja.TITULO, 0).first().total)
    }

    @Test fun filtrosLiteralesYReembolsosPorFormaDePago() = runBlocking {
        db.rendicionDao().insertRendicion(rendicion(1, EstadoRendicion.APROBADA_JEFATURA).copy(titulo = "Visita [A]*?"))
        db.rendicionDao().insertRendicion(rendicion(2, EstadoRendicion.OBSERVADA))
        val base = gasto(1L)
        db.gastoDao().insertGasto(base)
        db.gastoDao().insertGasto(base.copy(idempotencyKey = "tarjeta", formaPago = FormaPago.TARJETA_CORPORATIVA))
        db.gastoDao().insertGasto(base.copy(idempotencyKey = "eliminado", syncStatus = SyncStatus.PENDING_DELETE))
        val finanzas = BandejaRendiciones(db, UserRole.FINANZAS)
        val fila = finanzas.pagina("", "[a]*?", null, OrdenBandeja.FECHA_DESC, 0).first().filas.single()
        assertEquals(base.montoClp, fila.monto, 0.0)
        assertEquals(base.montoClp, finanzas.totales("").first().single().monto, 0.0)
        assertEquals(1, finanzas.pagina("", "", null, OrdenBandeja.TITULO, 0).first().total)
        val supervisor = BandejaRendiciones(db, UserRole.SUPERVISOR)
        assertEquals(2L, supervisor.pagina("", "", null, OrdenBandeja.TITULO, 0).first().filas.single().id)
    }

    @Test fun ayudaDeTecnicoMantieneLaBandejaVacia() {
        val bandeja = BandejaRendiciones(db, UserRole.TECNICO)
        compose.setContent {
            TeqGastosTheme(darkTheme = false) {
                BandejaScreen("Mis rendiciones", bandeja, UserSession("Técnico", rut, UserRole.TECNICO),
                    mensaje = null, onMensajeLeido = {}, onSincronizar = {}, onConfiguracion = {},
                    onLogout = {}, onSwitchAccount = {}, sincronizando = false, onAbrir = {})
            }
        }
        esperarTexto("Aún no tienes rendiciones")
        compose.onNodeWithContentDescription("Más opciones").performClick()
        compose.onNodeWithText("Ayuda").performClick()
        esperarTexto("Registrar un gasto")
        compose.onNodeWithText("Entendido").performClick()
        compose.onNodeWithText("Registrar un gasto").assertDoesNotExist()
        compose.onNodeWithText("Aún no tienes rendiciones").assertIsDisplayed()
    }

    @Test fun buscarFiltrarYVolverALaPrimeraPagina() {
        runBlocking {
            for (i in 1..12) db.rendicionDao().insertRendicion(
                rendicion(i, if (i == 1) EstadoRendicion.OBSERVADA else EstadoRendicion.ENVIADA)
            )
        }
        val bandeja = BandejaRendiciones(db, UserRole.SUPERVISOR)
        var abierta = 0L
        compose.setContent {
            TeqGastosTheme(darkTheme = true) {
                BandejaScreen("Por revisar", bandeja, UserSession("Supervisión", rut, UserRole.SUPERVISOR),
                    mensaje = null, onMensajeLeido = {}, onSincronizar = {}, onConfiguracion = {},
                    onLogout = {}, onSwitchAccount = {}, sincronizando = false, onAbrir = { abierta = it })
            }
        }
        esperarTexto("1–10 de 12")
        compose.onAllNodesWithContentDescription("Página siguiente").onFirst().performClick()
        esperarTexto("11–12 de 12")
        compose.onNodeWithText("Todos los estados").performClick()
        compose.onNode(hasText(EstadoRendicion.OBSERVADA.label) and hasAnyAncestor(isPopup())).performClick()
        esperarTexto("1 resultado")
        compose.onNodeWithText("Visita 1").performClick()
        compose.runOnIdle { assertEquals(1L, abierta) }
        compose.onNode(hasSetTextAction()).performTextInput("inexistente")
        compose.onNode(hasSetTextAction()).performImeAction()
        esperarTexto("Sin coincidencias")
        compose.onNodeWithText("Limpiar filtros").performClick()
        esperarTexto("1–10 de 12")
    }

    @Test fun finanzasConfirmaElPagoDeLaFilaSeleccionada() {
        runBlocking {
            db.rendicionDao().insertRendicion(rendicion(3, EstadoRendicion.APROBADA_JEFATURA))
            db.gastoDao().insertGasto(gasto(3L))
        }
        val bandeja = BandejaRendiciones(db, UserRole.FINANZAS)
        var pagada = 0L
        compose.setContent {
            TeqGastosTheme(darkTheme = false) {
                BandejaScreen("Reembolsos", bandeja, UserSession("Finanzas", rut, UserRole.FINANZAS),
                    mensaje = null, onMensajeLeido = {}, onSincronizar = {}, onConfiguracion = null,
                    onLogout = {}, onSwitchAccount = null, sincronizando = false, onPagar = { pagada = it })
            }
        }
        esperarTexto("Registrar pago")
        compose.onNodeWithText("Registrar pago").performScrollTo().performClick()
        compose.onNodeWithText("Cancelar").performClick()
        compose.runOnIdle { assertEquals(0L, pagada) }
        compose.onNodeWithText("Registrar pago").performClick()
        compose.onNode(hasText("Registrar pago") and hasAnyAncestor(isDialog())).performClick()
        compose.runOnIdle { assertEquals(3L, pagada) }
    }

    private fun esperarTexto(texto: String) {
        compose.waitUntil(8000) { compose.onAllNodesWithText(texto).fetchSemanticsNodes().isNotEmpty() }
    }
}
