package com.example.teqgastos.ui.screens.supervisor

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.teqgastos.model.UserRole
import com.example.teqgastos.sync.SyncEngineState
import com.example.teqgastos.ui.screens.BandejaScreen
import com.example.teqgastos.ui.components.OfflineNoticeBanner
import com.example.teqgastos.ui.viewmodel.SupervisorViewModel

@Composable
fun SupervisorBandejaScreen(
    viewModel: SupervisorViewModel,
    onNavigateToRevision: (Long) -> Unit,
    onNavigateToMapaConductores: (() -> Unit)? = null,
    onNavigateToConfiguraciones: (() -> Unit)? = null,
    onLogout: () -> Unit,
    onSwitchAccount: ((UserRole) -> Unit)? = null
) {
    val session by viewModel.userSession.collectAsStateWithLifecycle()
    val mensaje by viewModel.uiMessage.collectAsStateWithLifecycle()
    val sync by viewModel.syncState.collectAsStateWithLifecycle()
    val conductores by viewModel.conductoresFlota.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.refrescarDesdeApi(mostrarMensaje = false) }

    BandejaScreen(
        titulo = "Por revisar", bandeja = viewModel.bandeja, session = session,
        mensaje = mensaje, onMensajeLeido = viewModel::clearUiMessage,
        onSincronizar = { viewModel.refrescarDesdeApi(mostrarMensaje = true) },
        onMapa = onNavigateToMapaConductores, etiquetaMapa = "Mapa de flota (${conductores.size})",
        aviso = {
            OfflineNoticeBanner(isOffline = false, isSyncing = sync is SyncEngineState.Syncing,
                syncProgress = (sync as? SyncEngineState.Syncing)?.progress, pendingCount = 0,
                error = sync is SyncEngineState.Error,
                onSyncClick = { viewModel.refrescarDesdeApi(mostrarMensaje = true) })
        },
        onConfiguracion = onNavigateToConfiguraciones, onLogout = onLogout, onSwitchAccount = onSwitchAccount,
        onAbrir = onNavigateToRevision, sincronizando = sync is SyncEngineState.Syncing
    )
}
