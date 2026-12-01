package com.example.teqgastos.sync

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.room.withTransaction
import com.example.teqgastos.data.datastore.UserPreferences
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
    private val userPreferences = UserPreferences(context)
    private val tokenManager = TokenManager.getInstance(context)

    private val _syncState = MutableStateFlow<SyncEngineState>(SyncEngineState.Idle)
    val syncState: StateFlow<SyncEngineState> = _syncState.asStateFlow()

    private val syncMutex = Mutex()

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
                var descargadosRemotos = 0
                var indicadoresOk = false

                // 1. Verificar disponibilidad real del servidor API REST
                val backendOnline = try {
                    val healthRes = RetrofitClient.publicApiService.getHealth()
                    healthRes.isSuccessful && healthRes.body()?.status == "online"
                } catch (e: Exception) {
                    Log.w(TAG, "Servidor API REST no alcanzable en ${RetrofitClient.getCurrentBaseUrl()}: ${e.message}")
                    false
                }

                val rendicionesPendientes = rendicionDao.getRendicionesPendientes()
                val gastosPendientes = gastoDao.getGastosPendientes()
                val totalSteps = (rendicionesPendientes.size + gastosPendientes.size + 3).coerceAtLeast(1)
                var currentStep = 0

                if (backendOnline) {
                    ensureValidBackendJwt()
                    val api = RetrofitClient.getTeqGastosApiService(tokenManager)

                    // 2. Push Outbox de Rendiciones pendientes
                    for (rendicion in rendicionesPendientes) {
                        currentStep++
                        _syncState.value = SyncEngineState.Syncing(
                            item = "Rendición: ${rendicion.titulo}",
                            progress = currentStep.toFloat() / totalSteps.toFloat()
                        )

                        try {
                            val res = api.syncRendicionOutbox(
                                idempotencyKey = rendicion.idempotencyKey,
                                request = rendicion.toSyncRequest()
                            )
                            if (res.isSuccessful) {
                                rendicionDao.updateSyncStatus(
                                    id = rendicion.id,
                                    syncStatus = SyncStatus.SYNCED,
                                    lastModified = System.currentTimeMillis()
                                )
                                sincronizadasRendiciones++
                            } else {
                                Log.w(TAG, "Respuesta HTTP ${res.code()} al sincronizar rendición ${rendicion.id}")
                                rendicionDao.updateSyncStatus(
                                    id = rendicion.id,
                                    syncStatus = SyncStatus.FAILED,
                                    lastModified = System.currentTimeMillis()
                                )
                            }
                        } catch (e: Exception) {
                            Log.e(TAG, "Error transmitiendo rendición ${rendicion.id}: ${e.message}")
                            rendicionDao.updateSyncStatus(
                                id = rendicion.id,
                                syncStatus = SyncStatus.FAILED,
                                lastModified = System.currentTimeMillis()
                            )
                        }
                    }

                    // 3. Push Outbox de Gastos pendientes (incluyendo subida de comprobante si aplica)
                    for (gasto in gastosPendientes) {
                        currentStep++
                        _syncState.value = SyncEngineState.Syncing(
                            item = "Gasto: ${gasto.nroComprobante} (${gasto.categoriaNombre})",
                            progress = currentStep.toFloat() / totalSteps.toFloat()
                        )

                        try {
                            if (gasto.syncStatus == SyncStatus.PENDING_DELETE) {
                                val delRes = api.deleteGastoByKey(gasto.idempotencyKey)
                                if (delRes.isSuccessful || delRes.code() == 404) {
                                    gastoDao.deleteGasto(gasto)
                                    eliminadosGastos++
                                }
                            } else {
                                val parentRendicion = rendicionDao.getRendicionById(gasto.rendicionId)
                                val uploadedUrl = tryUploadLocalReceiptIfNeeded(api, gasto.fotoComprobanteUri)

                                val syncRes = api.syncGastoOutbox(
                                    idempotencyKey = gasto.idempotencyKey,
                                    request = gasto.toSyncRequest(
                                        rendicionIdempotencyKey = parentRendicion?.idempotencyKey,
                                        uploadedComprobanteUrl = uploadedUrl
                                    )
                                )

                                if (syncRes.isSuccessful) {
                                    if (uploadedUrl != null && uploadedUrl != gasto.fotoComprobanteUri) {
                                        gastoDao.updateGasto(
                                            gasto.copy(
                                                fotoComprobanteUri = uploadedUrl,
                                                syncStatus = SyncStatus.SYNCED,
                                                isSynced = true,
                                                lastModified = System.currentTimeMillis()
                                            )
                                        )
                                    } else {
                                        gastoDao.updateSyncStatus(
                                            id = gasto.id,
                                            syncStatus = SyncStatus.SYNCED,
                                            lastModified = System.currentTimeMillis(),
                                            isSynced = true
                                        )
                                    }
                                    sincronizadosGastos++
                                } else {
                                    Log.w(TAG, "Respuesta HTTP ${syncRes.code()} al sincronizar gasto ${gasto.id}")
                                    gastoDao.updateSyncStatus(
                                        id = gasto.id,
                                        syncStatus = SyncStatus.FAILED,
                                        lastModified = System.currentTimeMillis(),
                                        isSynced = false
                                    )
                                }
                            }
                        } catch (e: Exception) {
                            Log.e(TAG, "Fallo al sincronizar gasto ID=${gasto.id}: ${e.message}")
                            gastoDao.updateSyncStatus(
                                id = gasto.id,
                                syncStatus = SyncStatus.FAILED,
                                lastModified = System.currentTimeMillis(),
                                isSynced = false
                            )
                        }
                    }

                    // 4. Pull de Catálogos y actualizaciones remotas del servidor hacia Room
                    currentStep++
                    _syncState.value = SyncEngineState.Syncing(
                        item = "Descargando catálogos y estados desde API...",
                        progress = (currentStep.toFloat() / totalSteps.toFloat()).coerceAtMost(0.90f)
                    )
                    descargadosRemotos = pullRemoteChangesIntoRoom(api)
                } else if (rendicionesPendientes.isNotEmpty() || gastosPendientes.isNotEmpty()) {
                    Log.i(
                        TAG,
                        "API REST desconectada: ${rendicionesPendientes.size} rendiciones y ${gastosPendientes.size} gastos quedan en cola Outbox."
                    )
                }

                // 5. Refrescar indicadores económicos oficiales (UF, Dólar)
                _syncState.value = SyncEngineState.Syncing("Actualizando indicadores económicos...", 0.95f)
                try {
                    val indicadores = IndicadoresService.obtenerIndicadores()
                    Log.d(TAG, "Indicadores: UF=${indicadores.valorUf}, Dólar=${indicadores.valorDolar}")
                    indicadoresOk = indicadores.isOnline
                } catch (e: Exception) {
                    Log.w(TAG, "No se pudieron refrescar indicadores económicos: ${e.message}")
                }

                val summary = SyncSummary(
                    gastosSincronizados = sincronizadosGastos,
                    rendicionesSincronizadas = sincronizadasRendiciones,
                    gastosEliminados = eliminadosGastos,
                    indicadoresActualizados = indicadoresOk,
                    timestamp = System.currentTimeMillis(),
                    backendConectado = backendOnline,
                    registrosDescargados = descargadosRemotos
                )

                if (!backendOnline && (rendicionesPendientes.isNotEmpty() || gastosPendientes.isNotEmpty())) {
                    val offlineMsg = "Servidor API (${RetrofitClient.getCurrentBaseUrl()}) sin respuesta. Pendientes resguardados en cola Outbox."
                    _syncState.value = SyncEngineState.Error(offlineMsg, summary.timestamp)
                    return@withLock Result.failure(IllegalStateException(offlineMsg))
                }

                _syncState.value = SyncEngineState.Success(
                    lastSyncTime = summary.timestamp,
                    summary = summary
                )
                Log.d(TAG, "Ciclo de sincronización completado: $summary")
                Result.success(summary)
            } catch (e: Exception) {
                Log.e(TAG, "Error crítico durante sincronización: ${e.message}", e)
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
    private suspend fun ensureValidBackendJwt() {
        if (!tokenManager.isTokenExpired() && !tokenManager.isDemoToken()) {
            return
        }
        try {
            val session = userPreferences.userSessionFlow.first()
            val demoAccount = DemoAccountsCatalog.findByRut(session.rut)
                ?: DemoAccountsCatalog.forRole(session.rol)

            val loginRes = RetrofitClient.authApiService.login(
                LoginRequest(rut = demoAccount.rut, clave = demoAccount.claveDemo)
            )
            if (loginRes.isSuccessful && loginRes.body() != null) {
                val body = loginRes.body()!!
                tokenManager.saveTokens(
                    accessToken = body.accessToken,
                    refreshToken = body.refreshToken,
                    expiresInSeconds = body.expiresIn
                )
                Log.i(TAG, "Token JWT corporativo sincronizado automáticamente para ${demoAccount.rut}")
            }
        } catch (e: Exception) {
            Log.w(TAG, "No fue posible canjear token demo ante el backend: ${e.message}")
        }
    }

    /**
     * Sube al endpoint `/api/v1/gastos/upload` los comprobantes capturados localmente con cámara/galería.
     */
    private suspend fun tryUploadLocalReceiptIfNeeded(
        api: com.example.teqgastos.data.remote.api.TeqGastosApiService,
        uriString: String?
    ): String? {
        if (uriString.isNullOrBlank() || uriString.startsWith("http://") || uriString.startsWith("https://")) {
            return uriString
        }
        return try {
            val uri = Uri.parse(uriString)
            val mimeType = context.contentResolver.getType(uri) ?: "image/jpeg"
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
            val ext = when {
                mimeType.contains("png") -> ".png"
                mimeType.contains("pdf") -> ".pdf"
                mimeType.contains("webp") -> ".webp"
                else -> ".jpg"
            }
            val reqBody = bytes.toRequestBody(mimeType.toMediaTypeOrNull())
            val part = MultipartBody.Part.createFormData("foto", "boleta_${System.currentTimeMillis()}$ext", reqBody)
            val uploadRes = api.uploadComprobante(part)
            if (uploadRes.isSuccessful) uploadRes.body()?.url else null
        } catch (e: Exception) {
            Log.w(TAG, "Omitiendo subida binaria de comprobante local ($uriString): ${e.message}")
            null
        }
    }

    /**
     * Descarga catálogos y reconcilia rendiciones/gastos desde la API REST hacia Room sin pisar
     * ediciones locales aún pendientes de envío.
     */
    private suspend fun pullRemoteChangesIntoRoom(
        api: com.example.teqgastos.data.remote.api.TeqGastosApiService
    ): Int {
        var cambiosAplicados = 0
        try {
            val catRes = api.getCategoriasGasto()
            val ccRes = api.getCentrosCosto()
            if (catRes.isSuccessful && ccRes.isSuccessful) {
                val categorias = catRes.body()?.categorias?.map { it.toEntity() }.orEmpty()
                val centros = ccRes.body()?.centrosCosto?.map { it.toEntity() }.orEmpty()
                if (categorias.isNotEmpty()) catalogDao.insertCategorias(categorias)
                if (centros.isNotEmpty()) catalogDao.insertCentrosCosto(centros)
            }

            val rendsRes = api.getRendiciones()
            val gastosRes = api.getAllGastos()
            if (!rendsRes.isSuccessful || !gastosRes.isSuccessful) return cambiosAplicados

            val remoteRendiciones = rendsRes.body()?.rendiciones.orEmpty()
            val remoteGastos = gastosRes.body()?.gastos.orEmpty()

            db.withTransaction {
                val serverToLocalRendicionId = mutableMapOf<Long, Long>()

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
            }
        } catch (e: Exception) {
            Log.w(TAG, "Pull parcial desde API REST omitido: ${e.message}")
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
