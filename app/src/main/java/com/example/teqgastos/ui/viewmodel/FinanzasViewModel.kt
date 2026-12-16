package com.example.teqgastos.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.teqgastos.data.datastore.UserSession
import com.example.teqgastos.data.local.entity.AuditoriaEntity
import com.example.teqgastos.data.local.entity.RendicionConGastos
import com.example.teqgastos.data.remote.api.FinanzasResumenDto
import com.example.teqgastos.data.repository.TeqGastosRepository
import com.example.teqgastos.model.EstadoRendicion
import com.example.teqgastos.model.UserRole
import com.example.teqgastos.sync.SyncEngineState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class FinanzasViewModel(private val repository: TeqGastosRepository) : ViewModel() {
    val bandeja = repository.bandeja(UserRole.FINANZAS)

    val rendicionesFinanzas: StateFlow<List<RendicionConGastos>> = repository.getRendicionesByEstados(
        listOf(
            EstadoRendicion.APROBADA_JEFATURA,
            EstadoRendicion.APROBADA_FINANZAS,
            EstadoRendicion.REEMBOLSADA
        )
    ).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val userSession: StateFlow<UserSession> = repository.userSessionFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = UserSession("Roberto Cabrera", "14.209.811-3", UserRole.FINANZAS)
    )

    val syncState: StateFlow<SyncEngineState> = repository.syncStateFlow

    private val _resumenRemoto = MutableStateFlow<FinanzasResumenDto?>(null)
    val resumenRemoto: StateFlow<FinanzasResumenDto?> = _resumenRemoto.asStateFlow()

    private val _uiMessage = MutableStateFlow<String?>(null)
    val uiMessage: StateFlow<String?> = _uiMessage.asStateFlow()

    fun clearUiMessage() {
        _uiMessage.value = null
    }

    fun refrescarDesdeApi(mostrarMensaje: Boolean = false) {
        viewModelScope.launch {
            val syncRes = repository.forzarSincronizacionManual()
            repository.obtenerResumenFinanzasRemoto().onSuccess { resumen ->
                _resumenRemoto.value = resumen
            }
            if (mostrarMensaje) {
                if (syncRes.isSuccess) {
                    _uiMessage.value = "Bandeja de Finanzas sincronizada con API REST TEQMED."
                } else {
                    _uiMessage.value = "Error al sincronizar: ${syncRes.exceptionOrNull()?.message}"
                }
            }
        }
    }

    fun getAuditoriaFlow(rendicionId: Long): Flow<List<AuditoriaEntity>> =
        repository.getAuditoriaFlow(rendicionId)

    fun registrarPagoReembolso(rendicionId: Long) {
        viewModelScope.launch {
            val session = repository.getActiveUserSession()
            repository.updateEstadoRendicion(rendicionId, EstadoRendicion.REEMBOLSADA)

            // Registro de auditoría
            repository.registrarAuditoria(
                rendicionId = rendicionId,
                usuarioNombre = session.nombre,
                usuarioRut = session.rut,
                accion = "PAGO_REEMBOLSO",
                detalle = "Reembolso procesado y transferido al técnico. Rendición cerrada contablemente."
            )

            _uiMessage.value = "Reembolso procesado, sincronizado con API y cerrado contablemente."
        }
    }

    fun generarReporteErpCsv(rendiciones: List<RendicionConGastos>): String {
        val sb = StringBuilder()
        sb.append("ID_RENDICION;TITULO;FECHA_INICIO;TECNICO_RUT;CENTRO_COSTO;ID_GASTO;CATEGORIA;PROVEEDOR_RUT;PROVEEDOR;NRO_DOC;MONEDA;MONTO_CLP;FORMA_PAGO;ESTADO\n")
        rendiciones.forEach { r ->
            r.gastos.forEach { g ->
                sb.append("${r.rendicion.id};${r.rendicion.titulo};${r.rendicion.fechaInicio};${r.rendicion.tecnicoRut};${r.rendicion.centroCostoNombre};")
                sb.append("${g.id};${g.categoriaNombre};${g.rutProveedor};${g.nombreProveedor};${g.nroComprobante};")
                sb.append("${g.moneda.name};${g.montoClp.toInt()};${g.formaPago.shortLabel};${g.estadoGasto.name}\n")
            }
        }
        return sb.toString()
    }

    class Factory(private val repository: TeqGastosRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return FinanzasViewModel(repository) as T
        }
    }
}
