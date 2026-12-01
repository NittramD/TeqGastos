package com.example.teqgastos.data.repository

import android.content.Context
import androidx.room.withTransaction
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
import com.example.teqgastos.data.remote.api.FinanzasResumenDto
import com.example.teqgastos.data.remote.api.HealthResponse
import com.example.teqgastos.data.security.PasswordHasher
import com.example.teqgastos.data.security.TokenManager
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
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

    // Motor de Sincronización Outbox Pattern
    private val syncEngine = SyncEngine.getInstance(appContext)
    val syncStateFlow: StateFlow<SyncEngineState> = syncEngine.syncState
    val pendingGastosCountFlow: Flow<Int> = gastoDao.countGastosPendientes()
    val pendingRendicionesCountFlow: Flow<Int> = rendicionDao.countRendicionesPendientes()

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

            if (catalogDao.countCategorias() == 0) {
                val categorias = listOf(
                    CategoriaGastoEntity(nombre = "Combustible", topeMaximoClp = 60000.0, icono = "local_gas_station"),
                    CategoriaGastoEntity(nombre = "Peajes", topeMaximoClp = 25000.0, icono = "toll"),
                    CategoriaGastoEntity(nombre = "Estacionamiento", topeMaximoClp = 15000.0, icono = "local_parking"),
                    CategoriaGastoEntity(nombre = "Alimentación", topeMaximoClp = 22000.0, icono = "restaurant"),
                    CategoriaGastoEntity(nombre = "Alojamiento", topeMaximoClp = 75000.0, icono = "hotel"),
                    CategoriaGastoEntity(nombre = "Insumos Urgentes", topeMaximoClp = 150000.0, icono = "medical_services")
                )
                catalogDao.insertCategorias(categorias)

                val centros = listOf(
                    CentroCostoEntity(codigo = "CC-HRC-01", nombre = "Hospital Regional Guillermo Grant Benavente", ciudad = "Concepción"),
                    CentroCostoEntity(codigo = "CC-HLH-02", nombre = "Hospital Las Higueras", ciudad = "Talcahuano"),
                    CentroCostoEntity(codigo = "CC-CAS-03", nombre = "Clínica Andes Salud Concepción", ciudad = "Concepción"),
                    CentroCostoEntity(codigo = "CC-HCS-04", nombre = "Hospital Clínico del Sur", ciudad = "Concepción"),
                    CentroCostoEntity(codigo = "CC-HLA-05", nombre = "Hospital Víctor Ríos Ruiz", ciudad = "Los Ángeles"),
                    CentroCostoEntity(codigo = "CC-HRT-06", nombre = "Hospital Dr. Hernán Henríquez Aravena", ciudad = "Temuco")
                )
                catalogDao.insertCentrosCosto(centros)
            }

            if (rendicionDao.countRendiciones() == 0) {
                val tecnico = DemoAccountsCatalog.TECNICO_ACCOUNT
                val supervisor = DemoAccountsCatalog.SUPERVISOR_ACCOUNT
                val finanzas = DemoAccountsCatalog.FINANZAS_ACCOUNT

                // Rendición 1: BORRADOR (Técnico - Gerardo Galán)
                val idR1 = rendicionDao.insertRendicion(
                    RendicionEntity(
                        titulo = "Mantención Pabellón Quirúrgico Los Ángeles",
                        fechaInicio = "2026-11-24",
                        fechaFin = "2026-11-26",
                        tecnicoNombre = tecnico.nombre,
                        tecnicoRut = tecnico.rut,
                        centroCostoId = 5,
                        centroCostoNombre = "Hospital Víctor Ríos Ruiz",
                        fondoInicial = 80000.0,
                        estado = EstadoRendicion.BORRADOR,
                        syncStatus = SyncStatus.SYNCED
                    )
                )
                registrarAuditoriaInterna(idR1, tecnico.nombre, tecnico.rut, "CREACION", "Creación de rendición en borrador con tramo TR-01.")
                gastoDao.insertGastos(
                    listOf(
                        GastoEntity(
                            rendicionId = idR1,
                            categoriaId = 2,
                            categoriaNombre = "Peajes",
                            montoOriginal = 4900.0,
                            montoClp = 4900.0,
                            formaPago = FormaPago.REEMBOLSO_PROPIO,
                            rutProveedor = "96.812.300-8",
                            nombreProveedor = "Autopista del Itata / Peaje Chaimávida",
                            nroComprobante = "BOL-104921",
                            fechaGasto = "2026-11-24",
                            origenTeqRuta = true,
                            isSynced = true,
                            syncStatus = SyncStatus.SYNCED,
                            estadoGasto = EstadoGasto.REGISTRADO
                        ),
                        GastoEntity(
                            rendicionId = idR1,
                            categoriaId = 1,
                            categoriaNombre = "Combustible",
                            montoOriginal = 23800.0,
                            montoClp = 23800.0,
                            formaPago = FormaPago.FONDO_POR_RENDIR,
                            rutProveedor = "99.148.000-K",
                            nombreProveedor = "Copec Ruta 146 Cabrero",
                            nroComprobante = "FAC-228410",
                            fechaGasto = "2026-11-24",
                            origenTeqRuta = true,
                            isSynced = true,
                            syncStatus = SyncStatus.SYNCED,
                            estadoGasto = EstadoGasto.REGISTRADO
                        )
                    )
                )

                // Rendición 2: ENVIADA A JEFATURA (Lista para ser revisada por Dra. Marcela Fuentes)
                val idR2 = rendicionDao.insertRendicion(
                    RendicionEntity(
                        titulo = "Calibración Ecógrafos Hospital Las Higueras",
                        fechaInicio = "2026-11-20",
                        fechaFin = "2026-11-21",
                        tecnicoNombre = "Carlos Mendoza",
                        tecnicoRut = "15.420.913-7",
                        centroCostoId = 2,
                        centroCostoNombre = "Hospital Las Higueras",
                        fondoInicial = 50000.0,
                        estado = EstadoRendicion.ENVIADA,
                        syncStatus = SyncStatus.SYNCED
                    )
                )
                registrarAuditoriaInterna(idR2, "Carlos Mendoza", "15.420.913-7", "CREACION", "Creación de rendición de calibración.")
                registrarAuditoriaInterna(idR2, "Carlos Mendoza", "15.420.913-7", "ENVIO_JEFATURA", "Rendición enviada a jefatura para aprobación.")
                gastoDao.insertGastos(
                    listOf(
                        GastoEntity(
                            rendicionId = idR2,
                            categoriaId = 1,
                            categoriaNombre = "Combustible",
                            montoOriginal = 45000.0,
                            montoClp = 45000.0,
                            formaPago = FormaPago.TARJETA_CORPORATIVA,
                            rutProveedor = "99.148.000-K",
                            nombreProveedor = "Copec S.A. Talcahuano",
                            nroComprobante = "FAC-901844",
                            fechaGasto = "2026-11-20",
                            isSynced = true,
                            syncStatus = SyncStatus.SYNCED,
                            estadoGasto = EstadoGasto.REGISTRADO
                        ),
                        GastoEntity(
                            rendicionId = idR2,
                            categoriaId = 4,
                            categoriaNombre = "Alimentación",
                            montoOriginal = 14900.0,
                            montoClp = 14900.0,
                            formaPago = FormaPago.REEMBOLSO_PROPIO,
                            rutProveedor = "76.540.112-3",
                            nombreProveedor = "Casino Clínico Las Higueras",
                            nroComprobante = "BOL-55412",
                            fechaGasto = "2026-11-20",
                            isSynced = true,
                            syncStatus = SyncStatus.SYNCED,
                            estadoGasto = EstadoGasto.REGISTRADO
                        )
                    )
                )

                // Rendición 3: OBSERVADA (Demuestra el ciclo de devolución con observación al Técnico)
                val idR3 = rendicionDao.insertRendicion(
                    RendicionEntity(
                        titulo = "Soporte Monitores UCI Hospital Herminda Martín",
                        fechaInicio = "2026-11-17",
                        fechaFin = "2026-11-18",
                        tecnicoNombre = tecnico.nombre,
                        tecnicoRut = tecnico.rut,
                        centroCostoId = 1,
                        centroCostoNombre = "Hospital Regional Guillermo Grant Benavente",
                        fondoInicial = 60000.0,
                        estado = EstadoRendicion.OBSERVADA,
                        syncStatus = SyncStatus.SYNCED
                    )
                )
                registrarAuditoriaInterna(idR3, tecnico.nombre, tecnico.rut, "CREACION", "Creación de rendición soporte UCI.")
                registrarAuditoriaInterna(idR3, supervisor.nombre, supervisor.rut, "OBSERVACION_JEFATURA", "Adjuntar boleta legible de estacionamiento.")
                gastoDao.insertGasto(
                    GastoEntity(
                        rendicionId = idR3,
                        categoriaId = 3,
                        categoriaNombre = "Estacionamiento",
                        montoOriginal = 8500.0,
                        montoClp = 8500.0,
                        formaPago = FormaPago.REEMBOLSO_PROPIO,
                        rutProveedor = "77.321.450-9",
                        nombreProveedor = "Estacionamientos Centro Concepción",
                        nroComprobante = "BOL-30981",
                        fechaGasto = "2026-11-17",
                        isSynced = true,
                        syncStatus = SyncStatus.SYNCED,
                        estadoGasto = EstadoGasto.OBSERVADO,
                        observacionSupervisor = "Falta foto nítida del comprobante de estacionamiento."
                    )
                )

                // Rendición 4: APROBADA POR JEFATURA (Lista en bandeja de Finanzas - Roberto Cabrera)
                val idR4 = rendicionDao.insertRendicion(
                    RendicionEntity(
                        titulo = "Mantención Preventiva Resonador Temuco",
                        fechaInicio = "2026-11-10",
                        fechaFin = "2026-11-12",
                        tecnicoNombre = tecnico.nombre,
                        tecnicoRut = tecnico.rut,
                        centroCostoId = 6,
                        centroCostoNombre = "Hospital Dr. Hernán Henríquez Aravena",
                        fondoInicial = 120000.0,
                        estado = EstadoRendicion.APROBADA_JEFATURA,
                        syncStatus = SyncStatus.SYNCED
                    )
                )
                registrarAuditoriaInterna(idR4, tecnico.nombre, tecnico.rut, "CREACION", "Comisión técnica a Temuco.")
                registrarAuditoriaInterna(idR4, supervisor.nombre, supervisor.rut, "APROBACION_JEFATURA", "Aprobada con firma digital de jefatura.")
                gastoDao.insertGastos(
                    listOf(
                        GastoEntity(
                            rendicionId = idR4,
                            categoriaId = 5,
                            categoriaNombre = "Alojamiento",
                            montoOriginal = 68000.0,
                            montoClp = 68000.0,
                            formaPago = FormaPago.TARJETA_CORPORATIVA,
                            rutProveedor = "78.900.412-1",
                            nombreProveedor = "Hotel Frontera Temuco",
                            nroComprobante = "FAC-771203",
                            fechaGasto = "2026-11-11",
                            isSynced = true,
                            syncStatus = SyncStatus.SYNCED,
                            estadoGasto = EstadoGasto.APROBADO
                        ),
                        GastoEntity(
                            rendicionId = idR4,
                            categoriaId = 2,
                            categoriaNombre = "Peajes",
                            montoOriginal = 6200.0,
                            montoClp = 6200.0,
                            formaPago = FormaPago.REEMBOLSO_PROPIO,
                            rutProveedor = "96.812.300-8",
                            nombreProveedor = "Ruta de la Araucanía (Las Maicas / Púa)",
                            nroComprobante = "BOL-882190",
                            fechaGasto = "2026-11-10",
                            origenTeqRuta = true,
                            isSynced = true,
                            syncStatus = SyncStatus.SYNCED,
                            estadoGasto = EstadoGasto.APROBADO
                        )
                    )
                )

                // Rendición 5: REEMBOLSADA (Histórico contable en Finanzas listo para exportación ERP)
                val idR5 = rendicionDao.insertRendicion(
                    RendicionEntity(
                        titulo = "Instalación Ventiladores Clínica Andes Salud",
                        fechaInicio = "2026-11-02",
                        fechaFin = "2026-11-03",
                        tecnicoNombre = "Carlos Mendoza",
                        tecnicoRut = "15.420.913-7",
                        centroCostoId = 3,
                        centroCostoNombre = "Clínica Andes Salud Concepción",
                        fondoInicial = 40000.0,
                        estado = EstadoRendicion.REEMBOLSADA,
                        syncStatus = SyncStatus.SYNCED
                    )
                )
                registrarAuditoriaInterna(idR5, finanzas.nombre, finanzas.rut, "PAGO_REEMBOLSO", "Reembolso transferido y cerrado contablemente.")
                gastoDao.insertGasto(
                    GastoEntity(
                        rendicionId = idR5,
                        categoriaId = 6,
                        categoriaNombre = "Insumos Urgentes",
                        montoOriginal = 34500.0,
                        montoClp = 34500.0,
                        formaPago = FormaPago.REEMBOLSO_PROPIO,
                        rutProveedor = "76.112.900-5",
                        nombreProveedor = "ElectroMed BioBío Ltda.",
                        nroComprobante = "FAC-44109",
                        fechaGasto = "2026-11-02",
                        isSynced = true,
                        syncStatus = SyncStatus.SYNCED,
                        estadoGasto = EstadoGasto.APROBADO
                    )
                )
            }
        }

        // Refrescar indicadores en segundo plano sin bloquear el seeding local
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
    fun getAllRendiciones(): Flow<List<RendicionEntity>> = rendicionDao.getAllRendicionesFlow()
    fun getRendicionesByTecnico(rut: String): Flow<List<RendicionEntity>> = rendicionDao.getRendicionesByTecnico(rut)
    fun getRendicionConGastosFlow(id: Long): Flow<RendicionConGastos?> = rendicionDao.getRendicionConGastosFlow(id)
    suspend fun getRendicionConGastos(id: Long): RendicionConGastos? = rendicionDao.getRendicionConGastos(id)
    fun getRendicionesByEstados(estados: List<EstadoRendicion>): Flow<List<RendicionConGastos>> =
        rendicionDao.getRendicionesByEstadosFlow(estados)

    suspend fun createRendicion(rendicion: RendicionEntity): Long = withContext(Dispatchers.IO) {
        val rendicionConSync = rendicion.copy(
            syncStatus = SyncStatus.PENDING_INSERT,
            lastModified = System.currentTimeMillis()
        )
        db.withTransaction {
            val id = rendicionDao.insertRendicion(rendicionConSync)
            registrarAuditoriaInterna(id, rendicion.tecnicoNombre, rendicion.tecnicoRut, "CREACION", "Creación inicial de la comisión.")
            id
        }
    }

    suspend fun updateRendicion(rendicion: RendicionEntity) = withContext(Dispatchers.IO) {
        val rendicionConSync = rendicion.copy(
            syncStatus = SyncStatus.PENDING_UPDATE,
            lastModified = System.currentTimeMillis()
        )
        rendicionDao.updateRendicion(rendicionConSync)
    }

    suspend fun updateEstadoRendicion(id: Long, estado: EstadoRendicion) = withContext(Dispatchers.IO) {
        rendicionDao.updateEstadoRendicion(id, estado)
        rendicionDao.updateSyncStatus(id, SyncStatus.PENDING_UPDATE, System.currentTimeMillis())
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
        if (gastoConSync.id == 0L) {
            gastoDao.insertGasto(gastoConSync)
        } else {
            gastoDao.updateGasto(gastoConSync)
            gastoConSync.id
        }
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
        }
    }

    suspend fun checkDuplicado(rut: String, folio: String, currentId: Long = 0): Boolean {
        if (rut.isBlank() || folio.isBlank()) return false
        return gastoDao.findDuplicado(rut.trim(), folio.trim(), currentId) != null
    }

    suspend fun updateEstadoGasto(id: Long, nuevoEstado: EstadoGasto, observacion: String? = null) = withContext(Dispatchers.IO) {
        gastoDao.updateEstadoGasto(id, nuevoEstado, observacion)
        gastoDao.updateSyncStatus(id, SyncStatus.PENDING_UPDATE, System.currentTimeMillis(), isSynced = false)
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
