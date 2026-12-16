package com.example.teqgastos.sync

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.room.withTransaction
import com.example.teqgastos.data.datastore.UserPreferences
import com.example.teqgastos.data.datastore.UserSession
import com.example.teqgastos.data.remote.api.TeqGastosApiService
import com.example.teqgastos.data.security.PasswordHasher
import com.example.teqgastos.model.UserRole
import kotlinx.coroutines.CancellationException
import com.example.teqgastos.data.local.AppDatabase
import com.example.teqgastos.data.remote.IndicadoresService
import com.example.teqgastos.data.remote.RetrofitClient
import com.example.teqgastos.data.remote.api.LoginRequest
import com.example.teqgastos.data.remote.api.toSyncRequest
import com.example.teqgastos.data.security.TokenManager
import com.example.teqgastos.model.DemoAccountsCatalog
import com.example.teqgastos.model.SyncStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * Resumen de una sesión de sincronización contra la API REST de TEQMED SpA.
 */
data class SyncSummary(
    val gastosSincronizados: Int = 0,
    val rendicionesSincronizadas: Int = 0,
    val gastosEliminados: Int = 0,
    val indicadoresActualizados: Boolean = false,
    val timestamp: Long = System.currentTimeMillis(),
    val backendConectado: Boolean = false,
    val registrosDescargados: Int = 0
)

/**
 * Estado reactivo del motor de sincronización.
 */
sealed class SyncEngineState {
    object Idle : SyncEngineState()
    data class Syncing(val item: String, val progress: Float) : SyncEngineState()
    data class Success(val lastSyncTime: Long, val summary: SyncSummary) : SyncEngineState()
    data class Error(val reason: String, val lastAttemptTime: Long = System.currentTimeMillis()) : SyncEngineState()
}

/**
 * Motor central de persistencia y sincronización resiliente (Outbox Pattern + Pull REST API).
 * Transmite rendiciones, gastos y comprobantes al servidor Express/Node.js garantizando
 * idempotencia mediante UUIDs y consistencia transaccional en Room SQLite.
 */
class SyncEngine private constructor(private val context: Context) {

    private val db = AppDatabase.getDatabase(context)
    private val gastoDao = db.gastoDao()
    private val rendicionDao = db.rendicionDao()
    private val catalogDao = db.catalogDao()
    private val auditoriaDao = db.auditoriaDao()
    private val userPreferences = UserPreferences(context)
    private val tokenManager = TokenManager.getInstance(context)

    private val _syncState = MutableStateFlow<SyncEngineState>(SyncEngineState.Idle)
    val syncState: StateFlow<SyncEngineState> = _syncState.asStateFlow()

    private val syncMutex = Mutex()
    private val catalogMutex = Mutex()

    /**
     * Descarga directamente desde la API REST los catálogos maestros que alimentan los combo boxes
     * (`/api/v1/catalogos/centros-costo` y `/api/v1/catalogos/categorias`) y reemplaza de forma
     * atómica la caché local en Room para reflejar altas, ediciones y eliminaciones en MySQL.
     */
    suspend fun sincronizarCatalogos(): Result<Int> = withContext(Dispatchers.IO) {
        catalogMutex.withLock {
            try {
                val isOfflineSimulated = userPreferences.offlineSimulationFlow.first()
                if (isOfflineSimulated) {
                    return@withLock Result.failure(
                        IllegalStateException("Modo Simulación Offline activo: no se consultan catálogos remotos.")
                    )
                }

                val configuredUrl = userPreferences.apiBaseUrlFlow.first()
                RetrofitClient.setBaseUrl(configuredUrl)

                val api = RetrofitClient.publicApiService
                val ccRes = api.getCentrosCosto()
                val catRes = api.getCategoriasGasto()

                if (!ccRes.isSuccessful || !catRes.isSuccessful) {
                    return@withLock Result.failure(
                        IllegalStateException("HTTP ${ccRes.code()}/${catRes.code()} al consultar catálogos de la API")
                    )
                }

                val centros = ccRes.body()?.takeIf { it.success }?.centrosCosto?.map { it.toEntity() }
                    ?: error("Respuesta de centros de costo incompleta")
                val categorias = catRes.body()?.takeIf { it.success }?.categorias?.map { it.toEntity() }
                    ?: error("Respuesta de categorías incompleta")
                db.withTransaction {
                    catalogDao.replaceCentrosCosto(centros)
                    catalogDao.replaceCategorias(categorias)
                }

                Result.success(centros.size + categorias.size)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.w(TAG, "No fue posible refrescar catálogos desde la API: ${e.message}")
                Result.failure(e)
            }
        }
    }

    /**
     * Ejecuta el ciclo completo de sincronización contra la API REST:
     * 1. Verifica modo simulación offline y disponibilidad del servidor (`/api/v1/health`).
     * 2. Asegura un JWT firmado por el backend para la sesión activa.
     * 3. Empuja la cola Outbox local (rendiciones y gastos pendientes + subida multipart de boletas).
     * 4. Descarga catálogos maestros y cambios remotos (aprobaciones/reembolsos) hacia Room.
     * 5. Refresca indicadores económicos oficiales (UF, Dólar).
     */
    suspend fun sincronizarTodo(): Result<SyncSummary> = withContext(Dispatchers.IO) {
        syncMutex.withLock {
            Log.d(TAG, "Iniciando ciclo de sincronización Outbox REST en TEQMED SpA...")
            _syncState.value = SyncEngineState.Syncing("Conectando con servidor API TEQMED...", 0.05f)

            try {
                val isOfflineSimulated = userPreferences.offlineSimulationFlow.first()
                if (isOfflineSimulated) {
                    val msg = "Modo Simulación Offline activo: los registros permanecen seguros en la cola Outbox local."
                    _syncState.value = SyncEngineState.Error(msg)
                    return@withLock Result.failure(IllegalStateException(msg))
                }

                // Sincronizar URL configurada en DataStore antes de invocar Retrofit
                val configuredUrl = userPreferences.apiBaseUrlFlow.first()
                RetrofitClient.setBaseUrl(configuredUrl)

                var sincronizadosGastos = 0
                var eliminadosGastos = 0
                var sincronizadasRendiciones = 0
                var indicadoresOk = false

                val healthRes = try {
                    RetrofitClient.publicApiService.getHealth()
                } catch (error: java.io.IOException) {
                    throw IllegalStateException("No se pudo conectar con el servidor. Los cambios siguen en el dispositivo.", error)
                }
                check(healthRes.isSuccessful && healthRes.body()?.status == "online") {
                    "El servidor no está disponible. Los cambios siguen en el dispositivo."
                }
                val session = userPreferences.userSessionFlow.first()
                ensureValidBackendJwt(session)
                val api = RetrofitClient.getTeqGastosApiService(tokenManager)
                val rendicionesPendientes = rendicionDao.getRendicionesPendientes()
                    .filter { session.puedeSincronizar(it.tecnicoRut) }
                val gastosPendientes = gastoDao.getGastosPendientes()
                val totalSteps = rendicionesPendientes.size + gastosPendientes.size + 1
                var currentStep = 0
                var fallos = 0

                for (rendicion in rendicionesPendientes) {
                    _syncState.value = SyncEngineState.Syncing(
                        "Rendición: ${rendicion.titulo}", ++currentStep * 0.9f / totalSteps
                    )
                    try {
                        val response = api.syncRendicionOutbox(rendicion.idempotencyKey, rendicion.toSyncRequest())
                        val body = response.body()
                        check(response.isSuccessful && body?.success == true &&
                            body.rendicion?.idempotencyKey == rendicion.idempotencyKey) {
                            "Rendición sin confirmar (HTTP ${response.code()})"
                        }
                        db.withTransaction {
                            // Una edición durante la petición debe quedar pendiente para el siguiente ciclo.
                            if (rendicionDao.getRendicionById(rendicion.id) == rendicion) {
                                rendicionDao.updateSyncStatus(rendicion.id, SyncStatus.SYNCED)
                                sincronizadasRendiciones++
                            }
                        }
                    } catch (e: Exception) {
                        if (e is CancellationException) throw e
                        fallos++
                        Log.w(TAG, "No se confirmó la rendición ${rendicion.id}: ${e.message}")
                        db.withTransaction {
                            if (rendicionDao.getRendicionById(rendicion.id) == rendicion) {
                                rendicionDao.updateSyncStatus(rendicion.id, SyncStatus.FAILED)
                            }
                        }
                    }
                }

                for (gasto in gastosPendientes) {
                    val parent = rendicionDao.getRendicionById(gasto.rendicionId)
                    if (parent != null && !session.puedeSincronizar(parent.tecnicoRut)) continue
                    _syncState.value = SyncEngineState.Syncing(
                        "Gasto: ${gasto.nroComprobante} (${gasto.categoriaNombre})", ++currentStep * 0.9f / totalSteps
                    )
                    val eliminar = gasto.syncStatus == SyncStatus.PENDING_DELETE
                    try {
                        if (eliminar) {
                            val response = api.deleteGastoByKey(gasto.idempotencyKey)
                            check(response.isSuccessful && response.body()?.success == true) {
                                "Eliminación sin confirmar (HTTP ${response.code()})"
                            }
                            db.withTransaction {
                                if (gastoDao.getGastoById(gasto.id) == gasto) {
                                    gastoDao.deleteGasto(gasto)
                                    eliminadosGastos++
                                }
                            }
                        } else {
                            check(parent != null && parent.syncStatus == SyncStatus.SYNCED) {
                                "La rendición del gasto sigue pendiente"
                            }
                            val url = uploadReceiptIfNeeded(api, gasto.fotoComprobanteUri)
                            val response = api.syncGastoOutbox(
                                gasto.idempotencyKey, gasto.toSyncRequest(parent.idempotencyKey, url)
                            )
                            val body = response.body()
                            check(response.isSuccessful && body?.success == true &&
                                body.gasto?.idempotencyKey == gasto.idempotencyKey) {
                                "Gasto sin confirmar (HTTP ${response.code()})"
                            }
                            db.withTransaction {
                                if (gastoDao.getGastoById(gasto.id) == gasto) {
                                    gastoDao.updateGasto(gasto.copy(
                                        fotoComprobanteUri = url, syncStatus = SyncStatus.SYNCED,
                                        isSynced = true, lastModified = System.currentTimeMillis()
                                    ))
                                    sincronizadosGastos++
                                }
                            }
                        }
                    } catch (e: Exception) {
                        if (e is CancellationException) throw e
                        fallos++
                        Log.w(TAG, "No se confirmó el gasto ${gasto.id}: ${e.message}")
                        // PENDING_DELETE debe reintentar DELETE, nunca volver a crear el gasto.
                        if (!eliminar) db.withTransaction {
                            if (gastoDao.getGastoById(gasto.id) == gasto) {
                                gastoDao.updateSyncStatus(gasto.id, SyncStatus.FAILED)
                            }
                        }
                    }
                }

                _syncState.value = SyncEngineState.Syncing("Descargando catálogos y estados…", 0.90f)
                val descargadosRemotos = pullRemoteChangesIntoRoom(api, session)
                check(fallos == 0) { "Hay cambios sin confirmar ($fallos). Revisa los registros y vuelve a sincronizar." }

                // 5. Refrescar indicadores económicos oficiales (UF, Dólar)
                _syncState.value = SyncEngineState.Syncing("Actualizando indicadores económicos...", 0.95f)
                try {
                    val indicadores = IndicadoresService.obtenerIndicadores()
                    Log.d(TAG, "Indicadores: UF=${indicadores.valorUf}, Dólar=${indicadores.valorDolar}")
                    indicadoresOk = indicadores.isOnline
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    Log.w(TAG, "No se pudieron refrescar indicadores económicos: ${e.message}")
                }

                val summary = SyncSummary(
                    gastosSincronizados = sincronizadosGastos,
                    rendicionesSincronizadas = sincronizadasRendiciones,
                    gastosEliminados = eliminadosGastos,
                    indicadoresActualizados = indicadoresOk,
                    timestamp = System.currentTimeMillis(),
                    backendConectado = true,
                    registrosDescargados = descargadosRemotos
                )

                _syncState.value = SyncEngineState.Success(
                    lastSyncTime = summary.timestamp,
                    summary = summary
                )
                Log.d(TAG, "Ciclo de sincronización completado: $summary")
                Result.success(summary)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.w(TAG, "Sincronización incompleta: ${e.message}")
                _syncState.value = SyncEngineState.Error(
                    reason = e.localizedMessage ?: "Error de comunicación con el servidor central",
                    lastAttemptTime = System.currentTimeMillis()
                )
                Result.failure(e)
            }
        }
    }

    /**
     * Si el usuario inició sesión en modo offline (JWT local de demostración) y el servidor API
     * ya está en línea, obtiene un JWT real firmado por el backend para autenticar el ciclo Outbox.
     */
    private fun UserSession.puedeSincronizar(tecnicoRut: String) =
        rol != UserRole.TECNICO || PasswordHasher.normalizeRutKey(rut) == PasswordHasher.normalizeRutKey(tecnicoRut)

    private suspend fun ensureValidBackendJwt(session: UserSession) {
        val token = tokenManager.getAccessToken()
        val usuario = tokenManager.decodeJwtPayload(token)
        check(usuario?.rut != null && PasswordHasher.normalizeRutKey(usuario.rut) == PasswordHasher.normalizeRutKey(session.rut)) {
            "Inicia sesión para sincronizar esta cuenta."
        }
        // Los tokens del servidor se renuevan con TokenAuthenticator, incluso si están vencidos.
        if (!tokenManager.isDemoToken(token)) return
        val account = DemoAccountsCatalog.findByRut(session.rut)
            ?: error("Conéctate e inicia sesión con tu cuenta para sincronizar los cambios locales.")
        val response = RetrofitClient.authApiService.login(LoginRequest(account.rut, account.claveDemo))
        val body = response.body()
        check(response.isSuccessful && body != null && userPreferences.userSessionFlow.first() == session) {
            "No se pudo validar la sesión con el servidor."
        }
        tokenManager.saveTokens(body.accessToken, body.refreshToken, body.expiresIn)
    }

    /**
     * Sube al endpoint `/api/v1/gastos/upload` los comprobantes capturados localmente con cámara/galería.
     */
    private suspend fun uploadReceiptIfNeeded(
        api: TeqGastosApiService,
        uriString: String?
    ): String? {
        if (uriString.isNullOrBlank()) return null
        if (uriString.startsWith("http://") || uriString.startsWith("https://")) return uriString
        val uri = Uri.parse(uriString)
        val mimeType = context.contentResolver.getType(uri) ?: "image/jpeg"
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        check(bytes != null && bytes.isNotEmpty()) { "No se pudo leer el comprobante. Vuelve a adjuntarlo." }
        val extension = when (mimeType) {
            "image/png" -> "png"
            "application/pdf" -> "pdf"
            "image/webp" -> "webp"
            else -> "jpg"
        }
        val part = MultipartBody.Part.createFormData(
            "foto", "comprobante.$extension", bytes.toRequestBody(mimeType.toMediaTypeOrNull())
        )
        val result = api.uploadComprobante(part)
        return result.body()?.takeIf { it.success }?.url?.takeIf { it.isNotBlank() }
            ?: error("El servidor no confirmó el comprobante (HTTP ${result.code()}).")
    }

    /**
     * Descarga catálogos y reconcilia rendiciones/gastos desde la API REST hacia Room sin pisar
     * ediciones locales aún pendientes de envío.
     */
    private suspend fun pullRemoteChangesIntoRoom(
        api: TeqGastosApiService,
        session: UserSession
    ): Int {
        var cambiosAplicados = 0
        sincronizarCatalogos().getOrThrow()
        val rendiciones = api.getRendiciones().body()
        val gastos = api.getAllGastos().body()
        check(rendiciones?.success == true && gastos?.success == true) {
            "No se pudieron descargar las rendiciones y los gastos."
        }
        val remoteRendiciones = rendiciones.rendiciones
        val remoteGastos = gastos.gastos
        val ids = remoteRendiciones.map { it.id }.toSet()
        check(rendiciones.total == remoteRendiciones.size &&
            (gastos.total == null || gastos.total == remoteGastos.size) &&
            remoteRendiciones.all { session.puedeSincronizar(it.tecnicoRut) } &&
            remoteGastos.all { it.rendicionId in ids } &&
            userPreferences.userSessionFlow.first() == session) {
            "Descarga incompleta o cambio de cuenta. Se conservaron los registros locales."
        }

        db.withTransaction {
            val serverToLocalRendicionId = mutableMapOf<Long, Long>()
            val remoteRendKeys = remoteRendiciones.map { it.idempotencyKey }.toSet()
            val remoteGastoKeys = remoteGastos.map { it.idempotencyKey }.toSet()

            for (remoteRend in remoteRendiciones) {
                val localRend = rendicionDao.getRendicionByIdempotencyKey(remoteRend.idempotencyKey)
                if (localRend == null) {
                    val insertedId = rendicionDao.insertRendicion(remoteRend.toEntity())
                    serverToLocalRendicionId[remoteRend.id] = insertedId
                    cambiosAplicados++
                } else {
                    serverToLocalRendicionId[remoteRend.id] = localRend.id
                    if (localRend.syncStatus == SyncStatus.SYNCED &&
                        (localRend.estado.name != remoteRend.estado.uppercase() ||
                            remoteRend.lastModified > localRend.lastModified)
                    ) {
                        rendicionDao.updateRendicion(remoteRend.toEntity(existingLocalId = localRend.id))
                        cambiosAplicados++
                    }
                }
            }

            for (remoteGasto in remoteGastos) {
                val localParentId = serverToLocalRendicionId[remoteGasto.rendicionId] ?: continue
                val localGasto = gastoDao.getGastoByIdempotencyKey(remoteGasto.idempotencyKey)
                if (localGasto == null) {
                    gastoDao.insertGasto(remoteGasto.toEntity(localRendicionId = localParentId))
                    cambiosAplicados++
                } else if (localGasto.syncStatus == SyncStatus.SYNCED &&
                    (localGasto.estadoGasto.name != remoteGasto.estado.uppercase() ||
                        remoteGasto.lastModified > localGasto.lastModified)
                ) {
                    gastoDao.updateGasto(
                        remoteGasto.toEntity(
                            localRendicionId = localParentId,
                            existingLocalId = localGasto.id
                        )
                    )
                    cambiosAplicados++
                }
            }

            // Reconciliación de eliminaciones remotas en MySQL:
            // solo purga registros SYNCED que ya no existen en el servidor, preservando la cola Outbox local.
            val localRendiciones = rendicionDao.getAllRendiciones().filter { session.puedeSincronizar(it.tecnicoRut) }
            val locales = localRendiciones.map { it.id }.toSet()
            val localGastos = gastoDao.getAllGastos().filter { it.rendicionId in locales }
            val padresConPendientes = localGastos.filter { it.syncStatus != SyncStatus.SYNCED }.map { it.rendicionId }.toSet()
            for (localGasto in localGastos) {
                if (gastos.total != null && localGasto.syncStatus == SyncStatus.SYNCED && localGasto.idempotencyKey !in remoteGastoKeys) {
                    gastoDao.deleteGasto(localGasto)
                    cambiosAplicados++
                }
            }

            for (localRend in localRendiciones) {
                if (localRend.syncStatus == SyncStatus.SYNCED && localRend.id !in padresConPendientes &&
                    localRend.idempotencyKey !in remoteRendKeys) {
                    rendicionDao.deleteRendicion(localRend)
                    cambiosAplicados++
                }
            }
        }

        // Sincronizar bitácora de auditoría remota por cada rendición activa
        for (remoteRend in remoteRendiciones) {
            try {
                val localRend = rendicionDao.getRendicionByIdempotencyKey(remoteRend.idempotencyKey) ?: continue
                val audRes = api.getAuditoriaByRendicion(remoteRend.id)
                if (audRes.isSuccessful) {
                    val registros = audRes.body()?.auditoria.orEmpty()
                    for (dto in registros) {
                        if (auditoriaDao.existsAuditoria(localRend.id, dto.accion, dto.timestamp) == 0) {
                            auditoriaDao.insertAuditoria(dto.toEntity(localRendicionId = localRend.id))
                        }
                    }
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.w(TAG, "Auditoría pendiente para la rendición ${remoteRend.id}")
            }
        }
        return cambiosAplicados
    }

    companion object {
        private const val TAG = "SyncEngine"

        @Volatile
        private var INSTANCE: SyncEngine? = null

        fun getInstance(context: Context): SyncEngine {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: SyncEngine(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
