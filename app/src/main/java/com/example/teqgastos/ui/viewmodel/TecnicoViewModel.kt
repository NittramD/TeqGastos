package com.example.teqgastos.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.teqgastos.data.datastore.UserSession
import com.example.teqgastos.data.local.entity.CentroCostoEntity
import com.example.teqgastos.data.local.entity.GastoEntity
import com.example.teqgastos.data.local.entity.RendicionConGastos
import com.example.teqgastos.data.local.entity.RendicionEntity
import com.example.teqgastos.data.repository.TeqGastosRepository
import com.example.teqgastos.model.EstadoGasto
import com.example.teqgastos.model.EstadoRendicion
import com.example.teqgastos.model.FormaPago
import com.example.teqgastos.model.TrasladoTeqRuta
import com.example.teqgastos.model.UserRole
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException

typealias TrasladoTeqRuta = com.example.teqgastos.model.TrasladoTeqRuta

class TecnicoViewModel(private val repository: TeqGastosRepository) : ViewModel() {

    val bandeja = repository.bandeja(UserRole.TECNICO)

    val centrosCosto: StateFlow<List<CentroCostoEntity>> = repository.getCentrosCosto().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val userSession: StateFlow<UserSession> = repository.userSessionFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = UserSession("Colaborador TEQMED", "", UserRole.TECNICO)
    )

    private val _isLoadingCatalogos = MutableStateFlow(false)
    val isLoadingCatalogos: StateFlow<Boolean> = _isLoadingCatalogos.asStateFlow()

    // Estado reactivo de persistencia y sincronización (Fase 2)
    val syncState: StateFlow<com.example.teqgastos.sync.SyncEngineState> = repository.syncStateFlow
    val pendingGastosCount: Flow<Int> = repository.pendingGastosCountFlow

    private val _currentRendicionConGastos = MutableStateFlow<RendicionConGastos?>(null)
    val currentRendicionConGastos: StateFlow<RendicionConGastos?> = _currentRendicionConGastos.asStateFlow()

    private val _uiMessage = MutableStateFlow<String?>(null)
    val uiMessage: StateFlow<String?> = _uiMessage.asStateFlow()
    private val _isCreating = MutableStateFlow(false)
    val isCreating: StateFlow<Boolean> = _isCreating.asStateFlow()
    private var detailJob: Job? = null

    fun clearUiMessage() {
        _uiMessage.value = null
    }

    /**
     * Consulta en vivo `/api/v1/catalogos/centros-costo` y `/api/v1/catalogos/categorias`
     * para poblar el combo box de Centros de Costo directamente desde la API REST.
     */
    fun refrescarCatalogosDesdeApi() {
        viewModelScope.launch {
            _isLoadingCatalogos.value = true
            try {
                repository.sincronizarCatalogosDesdeApi()
            } finally {
                _isLoadingCatalogos.value = false
            }
        }
    }

    /**
     * Sincroniza silenciosamente al entrar a la vista del técnico para reflejar el estado real de la API.
     */
    fun refrescarEnSegundoPlano() {
        repository.dispararSincronizacionAutomatica()
    }

    fun loadRendicionDetalle(rendicionId: Long) {
        detailJob?.cancel()
        _currentRendicionConGastos.value = null
        detailJob = viewModelScope.launch {
            repository.getRendicionConGastosFlow(rendicionId).collect {
                _currentRendicionConGastos.value = it
            }
        }
    }

    fun createRendicion(
        titulo: String,
        fechaInicio: String,
        fechaFin: String,
        tecnicoNombre: String,
        tecnicoRut: String,
        centroCostoId: Long,
        centroCostoNombre: String,
        fondoInicial: Double,
        onSuccess: (Long) -> Unit
    ) {
        if (_isCreating.value) return
        val errors = validateRendicion(titulo, centroCostoId, fechaInicio, fechaFin, fondoInicial)
        if (!errors.isValid) {
            _uiMessage.value = listOfNotNull(errors.titulo, errors.centro, errors.inicio, errors.fin, errors.fondo).first()
            return
        }
        _isCreating.value = true
        viewModelScope.launch {
            try {
                val activeSession = repository.getActiveUserSession()
                val resolvedNombre = tecnicoNombre.trim().ifBlank { activeSession.nombre }
                val resolvedRut = tecnicoRut.trim().ifBlank { activeSession.rut }
                val id = repository.createRendicion(
                    RendicionEntity(
                        titulo = titulo.trim(),
                        fechaInicio = fechaInicio.trim(),
                        fechaFin = fechaFin.trim(),
                        tecnicoNombre = resolvedNombre,
                        tecnicoRut = resolvedRut,
                        centroCostoId = centroCostoId,
                        centroCostoNombre = centroCostoNombre,
                        fondoInicial = fondoInicial,
                        estado = EstadoRendicion.BORRADOR
                    )
                )
                onSuccess(id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiMessage.value = "No se pudo guardar la rendición. Tus datos siguen aquí; vuelve a intentarlo."
            } finally {
                _isCreating.value = false
            }
        }
    }

    fun enviarAJefatura(rendicionId: Long, onSuccess: () -> Unit) {
        viewModelScope.launch {
            val rendicion = repository.getRendicionConGastos(rendicionId)
            if (rendicion == null) {
                _uiMessage.value = "Error al cargar la rendición."
                return@launch
            }
            if (rendicion.gastos.isEmpty()) {
                _uiMessage.value = "No puedes enviar una rendición sin gastos registrados."
                return@launch
            }
            if (rendicion.gastos.any { it.estadoGasto == EstadoGasto.OBSERVADO }) {
                _uiMessage.value = "Hay gastos observados. Debes corregirlos o eliminarlos antes de re-enviar."
                return@launch
            }

            repository.updateEstadoRendicion(rendicionId, EstadoRendicion.ENVIADA)
            // Registro inalterable de auditoría
            repository.registrarAuditoria(
                rendicionId = rendicionId,
                usuarioNombre = rendicion.rendicion.tecnicoNombre,
                usuarioRut = rendicion.rendicion.tecnicoRut,
                accion = "ENVIO_JEFATURA",
                detalle = "Envío formal a supervisión con ${rendicion.gastos.size} gastos por ${rendicion.totalRendidoClp}."
            )

            _uiMessage.value = "Rendición enviada exitosamente a Jefatura para aprobación."
            onSuccess()
        }
    }

    fun sincronizarManual() {
        viewModelScope.launch {
            val result = repository.forzarSincronizacionManual()
            if (result.isSuccess) {
                val summary = result.getOrNull()
                val total = (summary?.gastosSincronizados ?: 0) + (summary?.rendicionesSincronizadas ?: 0)
                _uiMessage.value = if (total > 0) {
                    "Sincronización completada ($total elementos sincronizados con el ERP)."
                } else {
                    "Todos los registros ya se encuentran sincronizados."
                }
            } else {
                _uiMessage.value = "Error al sincronizar: ${result.exceptionOrNull()?.message}"
            }
        }
    }

    fun eliminarGasto(gasto: GastoEntity) {
        viewModelScope.launch {
            repository.deleteGasto(gasto)
            _uiMessage.value = "Gasto eliminado correctamente."
        }
    }

    fun importarTrasladosTeqRuta(rendicionId: Long, trasladosSeleccionados: List<TrasladoTeqRuta>, onSuccess: () -> Unit) {
        viewModelScope.launch {
            val gastosNuevos = mutableListOf<GastoEntity>()
            trasladosSeleccionados.forEach { traslado ->
                if (traslado.peajesClp > 0) {
                    gastosNuevos.add(
                        GastoEntity(
                            rendicionId = rendicionId,
                            categoriaId = 2,
                            categoriaNombre = "Peajes",
                            montoOriginal = traslado.peajesClp,
                            montoClp = traslado.peajesClp,
                            formaPago = FormaPago.REEMBOLSO_PROPIO,
                            rutProveedor = "96.812.300-8",
                            nombreProveedor = "Autopistas Chile (TeqRuta TAG)",
                            nroComprobante = "TR-TAG-${traslado.id}",
                            fechaGasto = traslado.fecha,
                            origenTeqRuta = true,
                            isSynced = false,
                            estadoGasto = EstadoGasto.REGISTRADO
                        )
                    )
                }
                if (traslado.combustibleClp > 0) {
                    gastosNuevos.add(
                        GastoEntity(
                            rendicionId = rendicionId,
                            categoriaId = 1,
                            categoriaNombre = "Combustible",
                            montoOriginal = traslado.combustibleClp,
                            montoClp = traslado.combustibleClp,
                            formaPago = FormaPago.TARJETA_CORPORATIVA,
                            rutProveedor = "99.148.000-K",
                            nombreProveedor = "Cálculo Ruta TeqRuta (${traslado.kilometros} km)",
                            nroComprobante = "TR-COMB-${traslado.id}",
                            fechaGasto = traslado.fecha,
                            origenTeqRuta = true,
                            isSynced = false,
                            estadoGasto = EstadoGasto.REGISTRADO
                        )
                    )
                }
            }
            repository.insertGastos(gastosNuevos)
            repository.registrarAuditoria(
                rendicionId = rendicionId,
                usuarioNombre = "Sistema TeqRuta",
                usuarioRut = "99.999.999-9",
                accion = "IMPORTACION_TEQRUTA",
                detalle = "Importados ${gastosNuevos.size} gastos calculados de traslados y peajes."
            )
            _uiMessage.value = "Se importaron ${gastosNuevos.size} gastos desde TeqRuta."
            onSuccess()
        }
    }

    fun getAuditoriaFlow(rendicionId: Long): kotlinx.coroutines.flow.Flow<List<com.example.teqgastos.data.local.entity.AuditoriaEntity>> {
        return repository.getAuditoriaFlow(rendicionId)
    }

    suspend fun obtenerTramosTeqRuta(fallback: List<TrasladoTeqRuta>): List<TrasladoTeqRuta> {
        return repository.obtenerTramosTeqRuta(fallback)
    }

    class Factory(private val repository: TeqGastosRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return TecnicoViewModel(repository) as T
        }
    }
}
