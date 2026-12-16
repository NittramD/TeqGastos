package com.example.teqgastos

import android.app.Application
import com.example.teqgastos.data.datastore.UserPreferences
import com.example.teqgastos.data.remote.RetrofitClient
import com.example.teqgastos.data.repository.TeqGastosRepository
import com.example.teqgastos.data.security.TokenManager
import com.example.teqgastos.sync.SyncWorker
import com.example.teqgastos.util.NetworkMonitor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class TeqGastosApp : Application() {
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val repository: TeqGastosRepository by lazy {
        TeqGastosRepository(this)
    }

    val userPreferences: UserPreferences by lazy {
        UserPreferences(this)
    }

    val tokenManager: TokenManager by lazy {
        TokenManager.getInstance(this)
    }

    val networkMonitor: NetworkMonitor by lazy {
        NetworkMonitor(this)
    }

    override fun onCreate() {
        super.onCreate()
        // Mantener sincronizada en caliente la URL del servidor API REST desde DataStore
        applicationScope.launch {
            userPreferences.apiBaseUrlFlow.collectLatest { url ->
                RetrofitClient.setBaseUrl(url)
            }
        }

        // Descargar catálogos desde la base de datos vía API REST en segundo plano
        applicationScope.launch {
            repository.inicializarDesdeApi()
        }

        // Programar sincronización automática con WorkManager sujeta a red
        SyncWorker.schedulePeriodicSync(this)
    }
}
