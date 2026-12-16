package com.example.teqgastos.ui.screens.tecnico

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.teqgastos.TeqGastosApp
import com.example.teqgastos.model.UserRole
import com.example.teqgastos.sync.SyncEngineState
import com.example.teqgastos.ui.components.OfflineNoticeBanner
import com.example.teqgastos.ui.screens.AccionBandeja
import com.example.teqgastos.ui.screens.BandejaScreen
import com.example.teqgastos.ui.viewmodel.TecnicoViewModel
import com.example.teqgastos.util.NetworkMonitor

@Composable
fun TecnicoHomeScreen(
    viewModel: TecnicoViewModel,
    networkMonitor: NetworkMonitor,
    onNavigateToNuevaRendicion: () -> Unit,
    onNavigateToDetalle: (Long) -> Unit,
    onNavigateToMapaConductores: (() -> Unit)? = null,
    onNavigateToConfiguraciones: () -> Unit,
    onLogout: () -> Unit,
    onSwitchAccount: ((UserRole) -> Unit)? = null
) {
    val session by viewModel.userSession.collectAsStateWithLifecycle()
    val mensaje by viewModel.uiMessage.collectAsStateWithLifecycle()
    val online by networkMonitor.isOnlineFlow.collectAsStateWithLifecycle(initialValue = true)
    val sync by viewModel.syncState.collectAsStateWithLifecycle()
    val pendientes by viewModel.pendingGastosCount.collectAsStateWithLifecycle(initialValue = 0)
    val app = LocalContext.current.applicationContext as TeqGastosApp
    val manualOffline by app.userPreferences.offlineSimulationFlow.collectAsStateWithLifecycle(initialValue = false)
    val offline = !online || manualOffline
    val progreso = sync as? SyncEngineState.Syncing
    LaunchedEffect(viewModel) { viewModel.refrescarEnSegundoPlano() }

    BandejaScreen(
        titulo = "Mis rendiciones", bandeja = viewModel.bandeja, session = session,
        mensaje = mensaje, onMensajeLeido = viewModel::clearUiMessage,
        onSincronizar = viewModel::sincronizarManual, onMapa = onNavigateToMapaConductores,
        onConfiguracion = onNavigateToConfiguraciones, onLogout = onLogout, onSwitchAccount = onSwitchAccount,
        onAbrir = onNavigateToDetalle, sincronizando = progreso != null,
        accionConexion = {
            IconButton(onClick = onNavigateToConfiguraciones) {
                Icon(if (offline) Icons.Default.CloudOff else Icons.Default.CloudDone,
                    contentDescription = if (offline) "Sin conexión. Abrir configuración" else "Conectado. Abrir configuración")
            }
        },
        aviso = {
            OfflineNoticeBanner(isOffline = offline, isSyncing = progreso != null, syncProgress = progreso?.progress,
                error = sync is SyncEngineState.Error, pendingCount = pendientes, onSyncClick = viewModel::sincronizarManual)
        },
        accionPrincipal = AccionBandeja("Nueva rendición", Icons.Default.Add, onNavigateToNuevaRendicion)
    )
}
