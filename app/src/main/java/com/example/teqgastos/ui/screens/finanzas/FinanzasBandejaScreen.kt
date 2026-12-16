package com.example.teqgastos.ui.screens.finanzas

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.teqgastos.model.UserRole
import com.example.teqgastos.sync.SyncEngineState
import com.example.teqgastos.ui.screens.AccionBandeja
import com.example.teqgastos.ui.screens.BandejaScreen
import com.example.teqgastos.ui.components.OfflineNoticeBanner
import com.example.teqgastos.ui.viewmodel.FinanzasViewModel

@Composable
fun FinanzasBandejaScreen(
    viewModel: FinanzasViewModel,
    onNavigateToExportarErp: () -> Unit,
    onNavigateToConfiguraciones: (() -> Unit)? = null,
    onLogout: () -> Unit,
    onSwitchAccount: ((UserRole) -> Unit)? = null
) {
    val session by viewModel.userSession.collectAsStateWithLifecycle()
    val mensaje by viewModel.uiMessage.collectAsStateWithLifecycle()
    val sync by viewModel.syncState.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.refrescarDesdeApi(mostrarMensaje = false) }

    BandejaScreen(
        titulo = "Reembolsos", bandeja = viewModel.bandeja, session = session,
        mensaje = mensaje, onMensajeLeido = viewModel::clearUiMessage,
        onSincronizar = { viewModel.refrescarDesdeApi(mostrarMensaje = true) },
        aviso = {
            OfflineNoticeBanner(isOffline = false, isSyncing = sync is SyncEngineState.Syncing,
                syncProgress = (sync as? SyncEngineState.Syncing)?.progress, pendingCount = 0,
                error = sync is SyncEngineState.Error,
                onSyncClick = { viewModel.refrescarDesdeApi(mostrarMensaje = true) })
        },
        onConfiguracion = onNavigateToConfiguraciones, onLogout = onLogout, onSwitchAccount = onSwitchAccount,
        onPagar = viewModel::registrarPagoReembolso, sincronizando = sync is SyncEngineState.Syncing,
        accionPrincipal = AccionBandeja("Exportar a ERP", Icons.Default.FileDownload, onNavigateToExportarErp)
    )
}
