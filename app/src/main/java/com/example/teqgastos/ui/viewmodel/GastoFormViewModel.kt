package com.example.teqgastos.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import com.example.teqgastos.data.local.entity.CategoriaGastoEntity
import com.example.teqgastos.data.local.entity.GastoEntity
import com.example.teqgastos.data.remote.IndicadoresValores
import com.example.teqgastos.data.repository.TeqGastosRepository
import com.example.teqgastos.model.EstadoGasto
import com.example.teqgastos.model.FormaPago
import com.example.teqgastos.model.TipoMoneda
import com.example.teqgastos.ui.components.RutValidator
import com.example.teqgastos.ui.components.rutEditable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

data class GastoFormState(
    val gastoId: Long = 0,
    val rendicionId: Long = 0,
    val categoria: CategoriaGastoEntity? = null,
    val montoInput: String = "",
    val tipoMoneda: TipoMoneda = TipoMoneda.CLP,
    val tasaConversion: Double = 1.0,
    val rutProveedor: String = "",
    val nombreProveedor: String = "",
    val nroComprobante: String = "",
    val fechaGasto: String = LocalDate.now().toString(),
    val formaPago: FormaPago = FormaPago.REEMBOLSO_PROPIO,
    val fotoComprobanteUri: String? = null,
    val justificacionTope: String = "",
    val ubicacionGps: String? = null,
    val ocrAutocompletado: Boolean = false,
    
    // Errores y validaciones reactivas
    val rutError: String? = null,
    val montoError: String? = null,
    val nombreProveedorError: String? = null,
    val nroComprobanteError: String? = null,
    val fechaError: String? = null,
    val duplicadoError: String? = null,
    val justificacionError: String? = null,
    val comprobanteError: String? = null,
    
    val isSaving: Boolean = false,
    val saveSuccess: Boolean = false,
    val errorMessage: String? = null
) {
    val montoNumero: Double
        get() = montoInput.replace(".", "").replace(",", ".").toDoubleOrNull() ?: 0.0

    val montoClp: Double
        get() = montoNumero * tasaConversion

    val isTopeExcedido: Boolean
        get() = categoria != null && montoClp > categoria.topeMaximoClp

    val isFormValid: Boolean
        get() = categoria != null &&
                montoNumero > 0 &&
                montoError == null &&
                rutError == null &&
                nombreProveedorError == null &&
                nroComprobanteError == null &&
                fechaError == null &&
                duplicadoError == null &&
                nombreProveedor.isNotBlank() &&
                nroComprobante.isNotBlank() &&
                (!isTopeExcedido || justificacionTope.trim().length >= 10) &&
                (!categoria.requiereComprobante || fotoComprobanteUri != null)
}

class GastoFormViewModel(
    private val repository: TeqGastosRepository,
    private val rendicionId: Long,
    private val gastoId: Long
) : ViewModel() {

    val categorias: StateFlow<List<CategoriaGastoEntity>> = repository.getCategorias().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val _isLoadingCategorias = MutableStateFlow(false)
    val isLoadingCategorias: StateFlow<Boolean> = _isLoadingCategorias.asStateFlow()

    private val _monedasDisponibles = MutableStateFlow(TipoMoneda.values().toList())
    val monedasDisponibles: StateFlow<List<TipoMoneda>> = _monedasDisponibles.asStateFlow()

    private val _formasPagoDisponibles = MutableStateFlow(FormaPago.values().toList())
    val formasPagoDisponibles: StateFlow<List<FormaPago>> = _formasPagoDisponibles.asStateFlow()

    private val _formState = MutableStateFlow(GastoFormState(rendicionId = rendicionId, gastoId = gastoId))
    val formState: StateFlow<GastoFormState> = _formState.asStateFlow()

    private val _indicadores = MutableStateFlow(repository.indicadoresActuales)
    val indicadores: StateFlow<IndicadoresValores> = _indicadores.asStateFlow()
    private var duplicateJob: Job? = null

    init {
        // Cargar catálogos de Categorías, Monedas y Formas de Pago directamente desde la API REST
        refrescarCategoriasDesdeApi()

        // Cargar indicadores de la API pública en vivo
        viewModelScope.launch {
            val ind = repository.refrescarIndicadores()
            _indicadores.value = ind
            // An existing receipt must retain the exchange rate used when it was saved.
            if (gastoId == 0L) actualizarTasaConversion(_formState.value.tipoMoneda, ind)
        }

        if (gastoId > 0) {
            loadGasto(gastoId)
        }
    }

    fun refrescarCategoriasDesdeApi() {
        viewModelScope.launch {
            _isLoadingCategorias.value = true
            try {
                val consolidated = repository.obtenerCatalogosConsolidados()
                if (consolidated.isSuccess) {
                    val body = consolidated.getOrNull()
                    if (body != null) {
                        val remoteMonedas = body.monedas.mapNotNull { dto ->
                            runCatching { TipoMoneda.valueOf(dto.codigo.uppercase()) }.getOrNull()
                        }
                        if (remoteMonedas.isNotEmpty()) {
                            _monedasDisponibles.value = remoteMonedas
                        }
                        val remoteFormas = body.formasPago.mapNotNull { dto ->
                            runCatching { FormaPago.valueOf(dto.codigo.uppercase()) }.getOrNull()
                        }
                        if (remoteFormas.isNotEmpty()) {
                            _formasPagoDisponibles.value = remoteFormas
                        }
                    }
                } else {
                    repository.sincronizarCatalogosDesdeApi()
                }

                // Si se estaba editando un gasto y la categoría aún no estaba en caché antes de la respuesta API, vincularla
                if (gastoId > 0 && _formState.value.categoria == null) {
                    val gasto = repository.getGastoById(gastoId)
                    if (gasto != null) {
                        val matched = repository.getCategorias().first().firstOrNull { it.id == gasto.categoriaId }
                        if (matched != null) {
                            _formState.value = _formState.value.copy(categoria = matched)
                        }
                    }
                }
            } finally {
                _isLoadingCategorias.value = false
            }
        }
    }

    private fun loadGasto(id: Long) {
        viewModelScope.launch {
            val gasto = repository.getGastoById(id) ?: return@launch
            _formState.value = _formState.value.copy(
                gastoId = gasto.id,
                categoria = repository.getCategorias().first().firstOrNull { it.id == gasto.categoriaId },
                rendicionId = gasto.rendicionId,
                montoInput = java.math.BigDecimal.valueOf(gasto.montoOriginal).stripTrailingZeros().toPlainString().replace('.', ','),
                tipoMoneda = gasto.moneda,
                tasaConversion = gasto.tipoCambio,
                rutProveedor = gasto.rutProveedor,
                nombreProveedor = gasto.nombreProveedor,
                nroComprobante = gasto.nroComprobante,
                fechaGasto = gasto.fechaGasto,
                formaPago = gasto.formaPago,
                fotoComprobanteUri = gasto.fotoComprobanteUri,
                justificacionTope = gasto.justificacionTope ?: ""
            )
            validarFecha(gasto.fechaGasto)
        }
    }

    fun onCategoriaChanged(categoria: CategoriaGastoEntity) {
        _formState.value = _formState.value.copy(categoria = categoria)
        validateTope()
    }

    fun onMontoChanged(nuevoMonto: String) {
        val clean = nuevoMonto.filter { it.isDigit() }
        _formState.value = _formState.value.copy(
            montoInput = clean,
            montoError = if (clean.isEmpty() || clean.toLongOrNull() == 0L) "El monto debe ser mayor a 0" else null
        )
        validateTope()
    }

    fun onMonedaChanged(moneda: TipoMoneda) {
        actualizarTasaConversion(moneda, _indicadores.value)
    }

    private fun actualizarTasaConversion(moneda: TipoMoneda, ind: IndicadoresValores) {
        val tasa = when (moneda) {
            TipoMoneda.CLP -> 1.0
            TipoMoneda.UF -> ind.valorUf
            TipoMoneda.USD -> ind.valorDolar
        }
        _formState.value = _formState.value.copy(tipoMoneda = moneda, tasaConversion = tasa)
        validateTope()
    }

    fun onRutChanged(nuevoRut: String) {
        val formatted = RutValidator.formatRut(nuevoRut.rutEditable())
        val error = if (formatted.rutEditable().length >= 8 && !RutValidator.isValid(formatted)) {
            "RUT inválido (revise dígito verificador)"
        } else {
            null
        }
        _formState.value = _formState.value.copy(rutProveedor = formatted, rutError = error)
        checkDuplicadoAsync()
    }

    fun onNombreProveedorChanged(nombre: String) {
        val error = if (nombre.isNotBlank() && nombre.trim().length < 3) {
            "Razón social demasiado corta (mínimo 3 caracteres)"
        } else {
            null
        }
        _formState.value = _formState.value.copy(nombreProveedor = nombre, nombreProveedorError = error)
    }

    fun onNroComprobanteChanged(nro: String) {
        val error = if (nro.isNotBlank() && nro.trim().isEmpty()) {
            "El número de comprobante es requerido"
        } else {
            null
        }
        _formState.value = _formState.value.copy(nroComprobante = nro, nroComprobanteError = error)
        checkDuplicadoAsync()
    }

    fun onFechaChanged(fecha: String) {
        _formState.value = _formState.value.copy(fechaGasto = fecha)
        validarFecha(fecha)
    }

    // Regla de Negocio: Control de Gastos Fuera de Plazo (Sección 2.3 del caso)
    private fun validarFecha(fechaStr: String) {
        try {
            val fecha = LocalDate.parse(fechaStr.trim(), DateTimeFormatter.ISO_LOCAL_DATE)
            val hoy = LocalDate.now()
            val diasDiferencia = ChronoUnit.DAYS.between(fecha, hoy)

            val error = when {
                fecha.isAfter(hoy) -> "La fecha no puede ser futura."
                diasDiferencia > 30 -> "Gasto fuera de plazo legal: tiene más de 30 días de antigüedad."
                else -> null
            }
            _formState.value = _formState.value.copy(fechaError = error)
        } catch (e: Exception) {
            _formState.value = _formState.value.copy(fechaError = "Formato de fecha inválido (AAAA-MM-DD).")
        }
    }

    /**
     * Valida integralmente todos los campos del formulario.
     * Retorna true si todo es válido, o false iluminando los errores correspondientes (IE 2.1.1).
     */
    fun validateAllFields(): Boolean {
        validarFecha(_formState.value.fechaGasto)
        val state = _formState.value
        val montoErr = when {
            state.montoInput.isBlank() -> "El monto es obligatorio."
            !state.montoNumero.isFinite() || !state.montoClp.isFinite() || state.montoNumero <= 0 -> "Ingrese un monto válido mayor a $0."
            else -> state.montoError
        }
        val rutErr = when {
            state.rutProveedor.isBlank() -> "El RUT del emisor es obligatorio."
            !RutValidator.isValid(state.rutProveedor) -> "RUT inválido (revise dígito verificador)."
            else -> null
        }
        val nombreErr = when {
            state.nombreProveedor.isBlank() -> "El nombre o razón social es obligatorio."
            state.nombreProveedor.trim().length < 3 -> "Debe contener al menos 3 caracteres."
            else -> null
        }
        val nroErr = when {
            state.nroComprobante.isBlank() -> "El número de boleta o folio es obligatorio."
            else -> state.duplicadoError
        }
        val compErr = if (state.categoria?.requiereComprobante == true && state.fotoComprobanteUri == null) {
            "Debe capturar o adjuntar fotografía del comprobante."
        } else null

        val justErr = if (state.isTopeExcedido && state.justificacionTope.trim().length < 10) {
            "El gasto supera el tope. Justificación obligatoria (mínimo 10 caracteres)."
        } else null

        _formState.value = state.copy(
            montoError = montoErr,
            rutError = rutErr,
            nombreProveedorError = nombreErr,
            nroComprobanteError = nroErr,
            comprobanteError = compErr,
            justificacionError = justErr
        )

        val isValid = state.categoria != null &&
                montoErr == null &&
                rutErr == null &&
                nombreErr == null &&
                nroErr == null &&
                state.fechaError == null &&
                compErr == null &&
                justErr == null

        if (!isValid && _formState.value.errorMessage == null) {
            _formState.value = _formState.value.copy(errorMessage = "Revise los campos marcados en rojo.")
        }
        return isValid
    }

    fun onFormaPagoChanged(forma: FormaPago) {
        _formState.value = _formState.value.copy(formaPago = forma)
    }

    fun onFotoCaptured(uriString: String) {
        _formState.value = _formState.value.copy(fotoComprobanteUri = uriString, comprobanteError = null)
    }

    fun onUbicacionGpsChanged(ubicacion: String?) {
        _formState.value = _formState.value.copy(ubicacionGps = ubicacion)
    }

    fun applyOcrResult(
        rut: String?,
        nombre: String?,
        folio: String?,
        monto: Double?,
        fecha: String?
    ) {
        var current = _formState.value
        if (!rut.isNullOrBlank()) {
            val formatted = RutValidator.formatRut(rut)
            val error = if (formatted.rutEditable().length >= 8 && !RutValidator.isValid(formatted)) {
                "RUT inválido (revise dígito verificador)"
            } else null
            current = current.copy(rutProveedor = formatted, rutError = error)
        }
        if (!nombre.isNullOrBlank()) {
            current = current.copy(nombreProveedor = nombre, nombreProveedorError = null)
        }
        if (!folio.isNullOrBlank()) {
            current = current.copy(nroComprobante = folio, nroComprobanteError = null)
        }
        if (monto != null && monto > 0) {
            val cleanMonto = monto.toLong().toString()
            current = current.copy(montoInput = cleanMonto, montoError = null)
        }
        if (!fecha.isNullOrBlank()) {
            current = current.copy(fechaGasto = fecha)
        }
        _formState.value = current.copy(ocrAutocompletado = true)
        validarFecha(_formState.value.fechaGasto)
        validateTope()
        checkDuplicadoAsync()
    }

    fun dismissOcrBanner() {
        _formState.value = _formState.value.copy(ocrAutocompletado = false)
    }

    fun onJustificacionChanged(justificacion: String) {
        _formState.value = _formState.value.copy(
            justificacionTope = justificacion,
            justificacionError = if (_formState.value.isTopeExcedido && justificacion.trim().length < 10) {
                "Debe indicar una justificación de al menos 10 caracteres"
            } else {
                null
            }
        )
    }

    private fun validateTope() {
        val state = _formState.value
        val cat = state.categoria ?: return
        if (state.montoClp > cat.topeMaximoClp && state.justificacionTope.trim().length < 10) {
            _formState.value = state.copy(
                justificacionError = "El gasto excede el tope de ${cat.nombre}. Requiere justificación."
            )
        } else {
            _formState.value = state.copy(justificacionError = null)
        }
    }

    private fun checkDuplicadoAsync() {
        duplicateJob?.cancel()
        _formState.value = _formState.value.copy(duplicadoError = null)
        val state = _formState.value
        if (state.rutProveedor.isNotBlank() && state.nroComprobante.isNotBlank()) {
            duplicateJob = viewModelScope.launch {
                try {
                val isDuplicado = repository.checkDuplicado(
                    rut = state.rutProveedor,
                    folio = state.nroComprobante,
                    currentId = state.gastoId
                )
                if (_formState.value.rutProveedor != state.rutProveedor ||
                    _formState.value.nroComprobante != state.nroComprobante) return@launch
                _formState.value = _formState.value.copy(
                    duplicadoError = if (isDuplicado) "Alerta: Este comprobante ya fue rendido anteriormente en TEQMED." else null
                )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // Submission rechecks the database and reports a recoverable error.
                }
            }
        }
    }

    fun saveGasto(onSuccess: () -> Unit) {
        if (_formState.value.isSaving || _formState.value.saveSuccess) return
        if (!validateAllFields()) return
        val state = _formState.value
        if (!state.isFormValid) {
            _formState.value = state.copy(errorMessage = "Por favor verifique los campos requeridos y advertencias.")
            return
        }

        _formState.value = state.copy(isSaving = true, errorMessage = null)
        viewModelScope.launch {
            try {
                if (repository.checkDuplicado(state.rutProveedor, state.nroComprobante, state.gastoId)) {
                    _formState.value = _formState.value.copy(isSaving = false,
                        duplicadoError = "Este comprobante ya está registrado. Revisa el RUT y el folio.",
                        errorMessage = "No se guardó: el comprobante ya existe.")
                    return@launch
                }
                val categoria = state.categoria ?: return@launch
                val finalNombre = if (!state.ubicacionGps.isNullOrBlank() && !state.nombreProveedor.contains(state.ubicacionGps)) {
                    "${state.nombreProveedor.trim()} [GPS: ${state.ubicacionGps}]"
                } else {
                    state.nombreProveedor.trim()
                }
                val gasto = GastoEntity(
                    id = state.gastoId,
                    rendicionId = rendicionId,
                    categoriaId = categoria.id,
                    categoriaNombre = categoria.nombre,
                    moneda = state.tipoMoneda,
                    montoOriginal = state.montoNumero,
                    montoClp = state.montoClp,
                    tipoCambio = state.tasaConversion,
                    formaPago = state.formaPago,
                    rutProveedor = state.rutProveedor.trim(),
                    nombreProveedor = finalNombre,
                    nroComprobante = state.nroComprobante.trim(),
                    fechaGasto = state.fechaGasto,
                    fotoComprobanteUri = state.fotoComprobanteUri,
                    justificacionTope = if (state.isTopeExcedido) state.justificacionTope.trim() else null,
                    origenTeqRuta = !state.ubicacionGps.isNullOrBlank(),
                    isSynced = false, // Pendiente de sincronización automática
                    estadoGasto = EstadoGasto.REGISTRADO
                )
                repository.saveGasto(gasto)
                _formState.value = state.copy(isSaving = false, saveSuccess = true)
                onSuccess()
            } catch (e: CancellationException) {
                _formState.value = _formState.value.copy(isSaving = false)
                throw e
            } catch (e: Exception) {
                _formState.value = state.copy(isSaving = false, errorMessage = "Error al guardar gasto: ${e.localizedMessage}")
            }
        }
    }

    class Factory(
        private val repository: TeqGastosRepository,
        private val rendicionId: Long,
        private val gastoId: Long
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return GastoFormViewModel(repository, rendicionId, gastoId) as T
        }
    }
}
