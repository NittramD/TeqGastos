package com.example.teqgastos.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.example.teqgastos.data.datastore.UserPreferences
import com.example.teqgastos.data.datastore.UserSession
import com.example.teqgastos.data.local.AppDatabase
import com.example.teqgastos.data.local.entity.AuditoriaEntity
import com.example.teqgastos.data.local.entity.CategoriaGastoEntity
import com.example.teqgastos.data.local.entity.CentroCostoEntity
import com.example.teqgastos.data.local.entity.GastoEntity
import com.example.teqgastos.data.local.entity.RendicionConGastos
import com.example.teqgastos.data.local.entity.RendicionEntity
import com.example.teqgastos.data.local.entity.UsuarioEntity
import com.example.teqgastos.data.remote.IndicadoresService
import com.example.teqgastos.data.remote.IndicadoresValores
import com.example.teqgastos.data.remote.RetrofitClient
import com.example.teqgastos.data.remote.api.AllCatalogosResponse
import com.example.teqgastos.data.remote.api.FinanzasResumenDto
import com.example.teqgastos.data.remote.api.HealthResponse
import com.example.teqgastos.data.security.PasswordHasher
import com.example.teqgastos.data.security.TokenManager
import com.example.teqgastos.model.ConductorFlota
import com.example.teqgastos.model.DemoAccountsCatalog
import com.example.teqgastos.model.EstadoGasto
import com.example.teqgastos.model.EstadoRendicion
import com.example.teqgastos.model.FormaPago
import com.example.teqgastos.model.SyncStatus
import com.example.teqgastos.model.TrasladoTeqRuta
import com.example.teqgastos.model.UserRole
import com.example.teqgastos.sync.SyncEngine
import com.example.teqgastos.sync.SyncEngineState
import com.example.teqgastos.sync.SyncSummary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

class TeqGastosRepository(context: Context) {
    private val appContext = context.applicationContext
    private val db = AppDatabase.getDatabase(appContext)
    private val rendicionDao = db.rendicionDao()
    private val gastoDao = db.gastoDao()
    private val catalogDao = db.catalogDao()
    private val auditoriaDao = db.auditoriaDao()
    private val usuarioDao = db.usuarioDao()
    private val tokenManager = TokenManager.getInstance(appContext)
    private val userPreferences = UserPreferences(appContext)
    private val repositoryScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val userSessionFlow: Flow<UserSession> = userPreferences.userSessionFlow

    suspend fun getActiveUserSession(): UserSession = userPreferences.userSessionFlow.first()

    // Motor de Sincronización Outbox Pattern
    private val syncEngine = SyncEngine.getInstance(appContext)
    val syncStateFlow: StateFlow<SyncEngineState> = syncEngine.syncState
    val pendingGastosCountFlow: Flow<Int> = gastoDao.countGastosPendientes()
    val pendingRendicionesCountFlow: Flow<Int> = rendicionDao.countRendicionesPendientes()

    /**
     * Dispara en segundo plano el ciclo End-to-End de sincronización contra la API REST
     * inmediatamente después de cualquier mutación o inicio de sesión.
     */
    fun dispararSincronizacionAutomatica() {
        repositoryScope.launch {
            syncEngine.sincronizarTodo()
        }
    }

    /**
     * Descarga directamente desde la API REST los catálogos maestros de Centros de Costo y Categorías
     * para poblar los combo boxes de la aplicación sin datos en duro locales.
     */
    suspend fun sincronizarCatalogosDesdeApi(): Result<Int> = syncEngine.sincronizarCatalogos()

    @Volatile
    var indicadoresActuales: IndicadoresValores = IndicadoresValores()

    suspend fun refrescarIndicadores(): IndicadoresValores = withContext(Dispatchers.IO) {
        val nuevos = IndicadoresService.obtenerIndicadores()
        indicadoresActuales = nuevos
        nuevos
    }

    private val seedMutex = Mutex()

    // Semilla inicial de datos para TEQMED SpA (offline-first, idempotente y atómica)
    suspend fun seedDatabaseIfEmpty() = withContext(Dispatchers.IO) {
        seedMutex.withLock {
            // Semilla idempotente de cuentas corporativas base para login offline y pruebas de rol
            for (account in DemoAccountsCatalog.ALL_ACCOUNTS) {
                val rutNorm = PasswordHasher.normalizeRutKey(account.rut)
                if (usuarioDao.getUsuarioByRutNormalizado(rutNorm) == null) {
                    usuarioDao.insertUsuario(
                        UsuarioEntity(
                            rut = account.rut,
                            rutNormalizado = rutNorm,
                            nombre = account.nombre,
                            email = account.email,
                            passwordHash = PasswordHasher.hashPassword(account.claveDemo),
                            rol = account.role,
                            isSyncedWithBackend = true
                        )
                    )
                }
            }

            // Sin datos hardcodeados de categorías, centros de costo, rendiciones, gastos ni auditoría:
            // todos los catálogos de combo boxes y registros transaccionales provienen de la API REST (MySQL).
        }

        // Descargar catálogos maestros desde la API e indicadores económicos en segundo plano
        try {
            sincronizarCatalogosDesdeApi()
        } catch (_: Exception) {
            // Se reintentará al iniciar sesión o abrir los formularios con combo box
        }

        try {
            refrescarIndicadores()
        } catch (_: Exception) {
            // Mantener valores fallback locales si no hay red
        }
    }

    // Auditoría
    private suspend fun registrarAuditoriaInterna(
        rendicionId: Long,
        usuarioNombre: String,
        usuarioRut: String,
        accion: String,
        detalle: String
    ) {
        val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
        val fechaHora = LocalDateTime.now().format(formatter)
        auditoriaDao.insertAuditoria(
            AuditoriaEntity(
                rendicionId = rendicionId,
                usuarioNombre = usuarioNombre,
                usuarioRut = usuarioRut,
                accion = accion,
                detalle = detalle,
                fechaHora = fechaHora
            )
        )
    }

    suspend fun registrarAuditoria(
        rendicionId: Long,
        usuarioNombre: String,
        usuarioRut: String,
        accion: String,
        detalle: String
    ) = withContext(Dispatchers.IO) {
        registrarAuditoriaInterna(rendicionId, usuarioNombre, usuarioRut, accion, detalle)
    }

    fun getAuditoriaFlow(rendicionId: Long): Flow<List<AuditoriaEntity>> =
        auditoriaDao.getAuditoriaByRendicionFlow(rendicionId)

    // Catálogos
    fun getCategorias(): Flow<List<CategoriaGastoEntity>> = catalogDao.getCategoriasFlow()
    fun getCentrosCosto(): Flow<List<CentroCostoEntity>> = catalogDao.getCentrosCostoFlow()

    // Rendiciones
    fun bandeja(rol: UserRole) = BandejaRendiciones(db, rol)
    fun getRendicionesByTecnico(rut: String): Flow<List<RendicionEntity>> = rendicionDao.getRendicionesByTecnico(rut)
    fun getRendicionConGastosFlow(id: Long): Flow<RendicionConGastos?> =
        rendicionDao.getRendicionConGastosFlow(id).map { it?.conGastosVigentes() }
    suspend fun getRendicionConGastos(id: Long): RendicionConGastos? =
        rendicionDao.getRendicionConGastos(id)?.conGastosVigentes()
    fun getRendicionesByEstados(estados: List<EstadoRendicion>): Flow<List<RendicionConGastos>> =
        rendicionDao.getRendicionesByEstadosFlow(estados).map { lista -> lista.map { it.conGastosVigentes() } }

    private fun RendicionConGastos.conGastosVigentes() =
        if (gastos.any { it.syncStatus == SyncStatus.PENDING_DELETE })
            copy(gastos = gastos.filterNot { it.syncStatus == SyncStatus.PENDING_DELETE })
        else this

    suspend fun createRendicion(rendicion: RendicionEntity): Long = withContext(Dispatchers.IO) {
        val rendicionConSync = rendicion.copy(
            syncStatus = SyncStatus.PENDING_INSERT,
            lastModified = System.currentTimeMillis()
        )
        val createdId = db.withTransaction {
            val id = rendicionDao.insertRendicion(rendicionConSync)
            registrarAuditoriaInterna(id, rendicion.tecnicoNombre, rendicion.tecnicoRut, "CREACION", "Creación inicial de la comisión.")
            id
        }
        dispararSincronizacionAutomatica()
        createdId
    }

    suspend fun updateRendicion(rendicion: RendicionEntity) = withContext(Dispatchers.IO) {
        val rendicionConSync = rendicion.copy(
            syncStatus = SyncStatus.PENDING_UPDATE,
            lastModified = System.currentTimeMillis()
        )
        rendicionDao.updateRendicion(rendicionConSync)
        dispararSincronizacionAutomatica()
    }

    suspend fun updateEstadoRendicion(id: Long, estado: EstadoRendicion) = withContext(Dispatchers.IO) {
        rendicionDao.updateEstadoRendicion(id, estado)
        rendicionDao.updateSyncStatus(id, SyncStatus.PENDING_UPDATE, System.currentTimeMillis())
        dispararSincronizacionAutomatica()
    }

    suspend fun deleteRendicion(rendicion: RendicionEntity) = withContext(Dispatchers.IO) {
        rendicionDao.deleteRendicion(rendicion)
    }

    // Gastos
    fun getGastosByRendicion(rendicionId: Long): Flow<List<GastoEntity>> = gastoDao.getGastosByRendicionFlow(rendicionId)
    suspend fun getGastoById(id: Long): GastoEntity? = gastoDao.getGastoById(id)
    fun getGastoByIdFlow(id: Long): Flow<GastoEntity?> = gastoDao.getGastoByIdFlow(id)

    suspend fun saveGasto(gasto: GastoEntity): Long = withContext(Dispatchers.IO) {
        val targetSyncStatus = if (gasto.id == 0L) SyncStatus.PENDING_INSERT else SyncStatus.PENDING_UPDATE
        val now = System.currentTimeMillis()
        val gastoConSync = gasto.copy(
            syncStatus = targetSyncStatus,
            isSynced = false,
            lastModified = now
        )
        val savedId = if (gastoConSync.id == 0L) {
            gastoDao.insertGasto(gastoConSync)
        } else {
            gastoDao.updateGasto(gastoConSync)
            gastoConSync.id
        }
        dispararSincronizacionAutomatica()
        savedId
    }

    suspend fun insertGastos(gastos: List<GastoEntity>) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val gastosConSync = gastos.map {
            it.copy(
                syncStatus = SyncStatus.PENDING_INSERT,
                isSynced = false,
                lastModified = now
            )
        }
        gastoDao.insertGastos(gastosConSync)
        dispararSincronizacionAutomatica()
    }

    suspend fun deleteGasto(gasto: GastoEntity) = withContext(Dispatchers.IO) {
        if (gasto.syncStatus == SyncStatus.PENDING_INSERT) {
            // No existe aún en el backend central, eliminar inmediatamente
            gastoDao.deleteGasto(gasto)
        } else {
            // Existe en backend: marcar como PENDING_DELETE para que SyncEngine notifique al ERP
            gastoDao.updateSyncStatus(
                id = gasto.id,
                syncStatus = SyncStatus.PENDING_DELETE,
                lastModified = System.currentTimeMillis(),
                isSynced = false
            )
            dispararSincronizacionAutomatica()
        }
    }

    suspend fun checkDuplicado(rut: String, folio: String, currentId: Long = 0): Boolean {
        if (rut.isBlank() || folio.isBlank()) return false
        return gastoDao.findDuplicado(rut.trim(), folio.trim(), currentId) != null
    }

    suspend fun updateEstadoGasto(id: Long, nuevoEstado: EstadoGasto, observacion: String? = null) = withContext(Dispatchers.IO) {
        gastoDao.updateEstadoGasto(id, nuevoEstado, observacion)
        gastoDao.updateSyncStatus(id, SyncStatus.PENDING_UPDATE, System.currentTimeMillis(), isSynced = false)
        dispararSincronizacionAutomatica()
    }

    /**
     * Fuerza la sincronización manual inmediata a través del SyncEngine.
     */
    suspend fun forzarSincronizacionManual(): Result<SyncSummary> = withContext(Dispatchers.IO) {
        val result = syncEngine.sincronizarTodo()
        if (result.isSuccess) {
            refrescarIndicadores()
        }
        result
    }

    /**
     * Compatibilidad con llamadas previas.
     */
    suspend fun sincronizarGastosPendientes(): Result<SyncSummary> = forzarSincronizacionManual()

    /**
     * Verifica en tiempo real el estado y versión del servidor API REST (`/api/v1/health`).
     */
    suspend fun verificarSaludApi(): Result<HealthResponse> = withContext(Dispatchers.IO) {
        try {
            val response = RetrofitClient.publicApiService.getHealth()
            if (response.isSuccessful && response.body() != null) {
                Result.success(response.body()!!)
            } else {
                Result.failure(IllegalStateException("HTTP ${response.code()}: servidor sin respuesta válida"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Consulta todos los catálogos consolidados desde `/api/v1/catalogos` (incluyendo monedas y formas de pago).
     */
    suspend fun obtenerCatalogosConsolidados(): Result<AllCatalogosResponse> = withContext(Dispatchers.IO) {
        try {
            val configuredUrl = userPreferences.apiBaseUrlFlow.first()
            RetrofitClient.setBaseUrl(configuredUrl)
            val res = RetrofitClient.publicApiService.getAllCatalogos()
            val body = res.body()
            if (res.isSuccessful && body != null) {
                catalogDao.replaceCentrosCosto(body.centrosCosto.map { it.toEntity() })
                catalogDao.replaceCategorias(body.categorias.map { it.toEntity() })
                Result.success(body)
            } else {
                Result.failure(IllegalStateException("HTTP ${res.code()}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Consulta los tramos TeqRuta desde la API REST con respaldo inmediato al catálogo local offline.
     */
    suspend fun obtenerTramosTeqRuta(fallback: List<TrasladoTeqRuta>): List<TrasladoTeqRuta> = withContext(Dispatchers.IO) {
        try {
            val api = RetrofitClient.getTeqGastosApiService(tokenManager)
            val res = api.getTramosTeqRuta()
            val remotos = res.body()?.tramos?.map { it.toDomain() }.orEmpty()
            if (res.isSuccessful && remotos.isNotEmpty()) remotos else fallback
        } catch (_: Exception) {
            fallback
        }
    }

    /**
     * Consulta la flota de conductores en ruta desde `/api/v1/teqruta/conductores`.
     */
    suspend fun obtenerConductoresFlota(fallback: List<ConductorFlota>): List<ConductorFlota> = withContext(Dispatchers.IO) {
        try {
            val api = RetrofitClient.getTeqGastosApiService(tokenManager)
            val res = api.getConductoresFlota()
            val remotos = res.body()?.conductores?.map { it.toDomain() }.orEmpty()
            if (res.isSuccessful && remotos.isNotEmpty()) remotos else fallback
        } catch (_: Exception) {
            fallback
        }
    }

    /**
     * Consulta el resumen financiero consolidado desde `/api/v1/finanzas/resumen`.
     */
    suspend fun obtenerResumenFinanzasRemoto(): Result<FinanzasResumenDto?> = withContext(Dispatchers.IO) {
        try {
            val api = RetrofitClient.getTeqGastosApiService(tokenManager)
            val res = api.getFinanzasResumen()
            if (res.isSuccessful) {
                Result.success(res.body()?.resumen)
            } else {
                Result.failure(IllegalStateException("HTTP ${res.code()}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- Gestión y Autenticación de Usuarios Locales (Offline-First) ---

    fun getUsuariosRegistradosFlow(): Flow<List<UsuarioEntity>> = usuarioDao.getUsuariosFlow()

    suspend fun autenticarUsuarioLocal(rut: String, clave: String): Result<UsuarioEntity> = withContext(Dispatchers.IO) {
        seedDatabaseIfEmpty()
        val rutNorm = PasswordHasher.normalizeRutKey(rut)
        val usuario = usuarioDao.getUsuarioByRutNormalizado(rutNorm)
            ?: return@withContext Result.failure(IllegalArgumentException("No existe una cuenta registrada con el RUT ingresado."))

        if (!PasswordHasher.verifyPassword(clave, usuario.passwordHash)) {
            return@withContext Result.failure(IllegalArgumentException("Contraseña incorrecta para el RUT ingresado."))
        }
        Result.success(usuario)
    }

    suspend fun guardarOSincronizarUsuarioLocal(
        rut: String,
        nombre: String,
        email: String,
        clave: String,
        rol: UserRole,
        isSyncedWithBackend: Boolean,
        allowOverwriteExisting: Boolean
    ): Result<UsuarioEntity> = withContext(Dispatchers.IO) {
        seedDatabaseIfEmpty()
        val rutNorm = PasswordHasher.normalizeRutKey(rut)
        val existingByRut = usuarioDao.getUsuarioByRutNormalizado(rutNorm)

        if (existingByRut != null && !allowOverwriteExisting) {
            return@withContext Result.failure(IllegalStateException("Ya existe un usuario registrado con el RUT $rut."))
        }

        if (existingByRut == null && email.isNotBlank()) {
            val existingByEmail = usuarioDao.getUsuarioByEmail(email.trim())
            if (existingByEmail != null && !allowOverwriteExisting) {
                return@withContext Result.failure(IllegalStateException("Ya existe un usuario registrado con el correo $email."))
            }
        }

        val entity = UsuarioEntity(
            id = existingByRut?.id ?: 0L,
            rut = rut.trim(),
            rutNormalizado = rutNorm,
            nombre = nombre.trim(),
            email = email.trim().lowercase(),
            passwordHash = PasswordHasher.hashPassword(clave),
            rol = rol,
            isSyncedWithBackend = isSyncedWithBackend,
            createdAt = existingByRut?.createdAt ?: System.currentTimeMillis()
        )
        val newId = usuarioDao.insertUsuario(entity)
        Result.success(entity.copy(id = if (entity.id != 0L) entity.id else newId))
    }
}
