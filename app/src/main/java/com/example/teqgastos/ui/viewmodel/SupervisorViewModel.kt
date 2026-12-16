package com.example.teqgastos.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.teqgastos.data.datastore.UserSession
import com.example.teqgastos.data.local.entity.AuditoriaEntity
import com.example.teqgastos.data.local.entity.RendicionConGastos
import com.example.teqgastos.data.repository.TeqGastosRepository
import com.example.teqgastos.model.ConductorFlota
import com.example.teqgastos.model.EstadoGasto
import com.example.teqgastos.model.EstadoRendicion
import com.example.teqgastos.model.TeqRutaFleetCatalog
import com.example.teqgastos.model.UserRole
import com.example.teqgastos.sync.SyncEngineState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SupervisorViewModel(private val repository: TeqGastosRepository) : ViewModel() {

    val bandeja = repository.bandeja(UserRole.SUPERVISOR)

    val userSession: StateFlow<UserSession> = repository.userSessionFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = UserSession("Dra. Marcela Fuentes", "12.839.210-4", UserRole.SUPERVISOR)
    )

    val syncState: StateFlow<SyncEngineState> = repository.syncStateFlow

    private val _conductoresFlota = MutableStateFlow<List<ConductorFlota>>(TeqRutaFleetCatalog.CONDUCTORES)
    val conductoresFlota: StateFlow<List<ConductorFlota>> = _conductoresFlota.asStateFlow()

    private val _currentRendicion = MutableStateFlow<RendicionConGastos?>(null)
    val currentRendicion: StateFlow<RendicionConGastos?> = _currentRendicion.asStateFlow()
    private var detailJob: Job? = null

    private val _uiMessage = MutableStateFlow<String?>(null)
    val uiMessage: StateFlow<String?> = _uiMessage.asStateFlow()

    fun clearUiMessage() {
        _uiMessage.value = null
    }

    fun refrescarDesdeApi(mostrarMensaje: Boolean = false) {
        viewModelScope.launch {
            val result = repository.forzarSincronizacionManual()
            _conductoresFlota.value = repository.obtenerConductoresFlota(TeqRutaFleetCatalog.CONDUCTORES)
            if (mostrarMensaje) {
                if (result.isSuccess) {
                    _uiMessage.value = "Bandeja sincronizada con API REST TEQMED."
                } else {
                    _uiMessage.value = "Error al sincronizar: ${result.exceptionOrNull()?.message}"
                }
            }
        }
    }

    fun loadRendicion(id: Long) {
        detailJob?.cancel()
        _currentRendicion.value = null
        detailJob = viewModelScope.launch {
            repository.getRendicionConGastosFlow(id).collect {
                _currentRendicion.value = it
            }
        }
    }

    fun getAuditoriaFlow(rendicionId: Long): Flow<List<AuditoriaEntity>> =
        repository.getAuditoriaFlow(rendicionId)

    fun aprobarGasto(gastoId: Long) {
        viewModelScope.launch {
            repository.updateEstadoGasto(gastoId, EstadoGasto.APROBADO, null)
            _uiMessage.value = "Gasto marcado como aprobado y sincronizado."
        }
    }

    fun observarGasto(gastoId: Long, rendicionId: Long, comentario: String, onComplete: () -> Unit) {
        viewModelScope.launch {
            val session = repository.getActiveUserSession()
            repository.updateEstadoGasto(gastoId, EstadoGasto.OBSERVADO, comentario)
            repository.updateEstadoRendicion(rendicionId, EstadoRendicion.OBSERVADA)

            // Registro de auditoría
            repository.registrarAuditoria(
                rendicionId = rendicionId,
                usuarioNombre = session.nombre,
                usuarioRut = session.rut,
                accion = "OBSERVACION",
                detalle = "Gasto ID #$gastoId devuelto con observación: $comentario"
            )

            _uiMessage.value = "Gasto observado. Se ha devuelto al técnico para corrección."
            onComplete()
        }
    }

    fun rechazarGasto(gastoId: Long, motivo: String) {
        viewModelScope.launch {
            repository.updateEstadoGasto(gastoId, EstadoGasto.RECHAZADO, motivo)
            _uiMessage.value = "Gasto rechazado y sincronizado."
        }
    }

    fun aprobarTodaLaRendicion(rendicionId: Long, onComplete: () -> Unit) {
        viewModelScope.launch {
            val rendicion = repository.getRendicionConGastos(rendicionId) ?: return@launch
            val session = repository.getActiveUserSession()
            rendicion.gastos.forEach { gasto ->
                if (gasto.estadoGasto == EstadoGasto.REGISTRADO) {
                    repository.updateEstadoGasto(gasto.id, EstadoGasto.APROBADO)
                }
            }
            repository.updateEstadoRendicion(rendicionId, EstadoRendicion.APROBADA_JEFATURA)

            // Registro de auditoría
            repository.registrarAuditoria(
                rendicionId = rendicionId,
                usuarioNombre = session.nombre,
                usuarioRut = session.rut,
                accion = "APROBACION_SUPERVISOR",
                detalle = "Aprobación de la rendición completa por ${rendicion.totalRendidoClp}."
            )

            _uiMessage.value = "¡Rendición aprobada exitosamente y remitida a Finanzas!"
            onComplete()
        }
    }

    class Factory(private val repository: TeqGastosRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SupervisorViewModel(repository) as T
        }
    }
}
