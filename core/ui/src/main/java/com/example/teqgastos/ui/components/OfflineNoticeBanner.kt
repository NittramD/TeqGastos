package com.example.teqgastos.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.teqgastos.ui.theme.TeqInk
import com.example.teqgastos.ui.theme.TeqNeutral
import com.example.teqgastos.ui.theme.TeqSand

@Composable
fun OfflineNoticeBanner(
    isOffline: Boolean,
    isSyncing: Boolean,
    syncProgress: Float?,
    pendingCount: Int,
    onSyncClick: () -> Unit,
    error: Boolean = false
) {
    val texto = when {
        isOffline -> "Sin conexión. Los cambios se guardan en este dispositivo."
        isSyncing -> "Sincronizando…"
        error -> "No se pudo sincronizar. Revisa la conexión."
        pendingCount == 1 -> "1 gasto por sincronizar"
        pendingCount > 1 -> "$pendingCount gastos por sincronizar"
        else -> null
    }
    AnimatedVisibility(visible = texto != null) {
        Surface(color = if (isOffline || error) TeqSand else TeqNeutral, contentColor = TeqInk) {
            Column {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(if (isOffline || error) Icons.Default.CloudOff else Icons.Default.Sync, null, Modifier.size(18.dp))
                    Text(texto.orEmpty(), Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                        style = MaterialTheme.typography.bodySmall)
                    if (!isSyncing && !isOffline) {
                        TextButton(onClick = onSyncClick, colors = ButtonDefaults.textButtonColors(contentColor = TeqInk)) {
                            Text(if (error) "Reintentar" else "Sincronizar")
                        }
                    }
                }
                if (isSyncing && syncProgress != null && !isOffline) {
                    LinearProgressIndicator(progress = { syncProgress.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(), color = TeqInk)
                }
            }
        }
    }
}
