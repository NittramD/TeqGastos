package com.example.teqgastos.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.teqgastos.data.datastore.UserSession
import com.example.teqgastos.data.repository.BandejaRendiciones
import com.example.teqgastos.model.UserRole
import com.example.teqgastos.ui.components.AccountSwitcherDialog
import com.example.teqgastos.ui.components.NielsenHelpDialog
import com.example.teqgastos.ui.components.TeqConfirmationDialog
import com.example.teqgastos.ui.theme.TeqLime
import com.example.teqgastos.ui.theme.TeqPrimary

internal class AccionBandeja(val texto: String, val icono: ImageVector, val ejecutar: () -> Unit)

private enum class Dialogo { CUENTA, AYUDA, SALIR }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BandejaScreen(
    titulo: String,
    bandeja: BandejaRendiciones,
    session: UserSession,
    mensaje: String?,
    onMensajeLeido: () -> Unit,
    onSincronizar: () -> Unit,
    onConfiguracion: (() -> Unit)?,
    onLogout: () -> Unit,
    onSwitchAccount: ((UserRole) -> Unit)?,
    sincronizando: Boolean,
    onAbrir: ((Long) -> Unit)? = null,
    onPagar: ((Long) -> Unit)? = null,
    onMapa: (() -> Unit)? = null,
    etiquetaMapa: String = "Mapa de ruta",
    accionConexion: @Composable () -> Unit = {},
    aviso: @Composable () -> Unit = {},
    accionPrincipal: AccionBandeja? = null
) {
    val lista = key(bandeja.rol, session.rut) { rememberLazyListState() }
    val snackbar = remember { SnackbarHostState() }
    var menu by remember { mutableStateOf(false) }
    var dialogo by remember { mutableStateOf<Dialogo?>(null) }
    LaunchedEffect(mensaje) {
        if (mensaje != null) {
            snackbar.showSnackbar(mensaje)
            onMensajeLeido()
        }
    }
    when (dialogo) {
        Dialogo.CUENTA -> AccountSwitcherDialog(
            currentRole = bandeja.rol,
            onSelectRole = { dialogo = null; onSwitchAccount?.invoke(it) },
            onLogoutToLogin = { dialogo = null; onLogout() },
            onDismissRequest = { dialogo = null }
        )
        Dialogo.AYUDA -> NielsenHelpDialog(onDismissRequest = { dialogo = null })
        Dialogo.SALIR -> TeqConfirmationDialog(
            title = "¿Cerrar sesión?", message = "Vas a salir de la cuenta de ${session.nombre}.",
            confirmText = "Cerrar sesión", cancelText = "Cancelar", isDestructive = true,
            icon = Icons.AutoMirrored.Filled.Logout,
            onConfirm = { dialogo = null; onLogout() }, onDismiss = { dialogo = null }
        )
        null -> Unit
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if (accionPrincipal != null) {
                Button(
                    onClick = accionPrincipal.ejecutar,
                    modifier = Modifier.fillMaxWidth().navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 8.dp).heightIn(min = 52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = TeqLime, contentColor = TeqPrimary)
                ) {
                    Icon(accionPrincipal.icono, contentDescription = null, modifier = Modifier.size(22.dp))
                    Text(accionPrincipal.texto, Modifier.padding(start = 8.dp), style = MaterialTheme.typography.titleMedium)
                }
            }
        },
        topBar = {
            Column {
                TopAppBar(
                    title = { Text(titulo, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge) },
                    actions = {
                        accionConexion()
                        IconButton(onClick = onSincronizar, enabled = !sincronizando, modifier = Modifier.semantics {
                            if (sincronizando) contentDescription = "Sincronizando"
                        }) {
                            if (sincronizando) {
                                CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Default.Sync, "Sincronizar")
                            }
                        }
                        Box {
                            IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "Más opciones") }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                if (onMapa != null) DropdownMenuItem(
                                    text = { Text(etiquetaMapa) }, onClick = { menu = false; onMapa() }
                                )
                                if (onSwitchAccount != null) DropdownMenuItem(
                                    text = { Text("Cambiar de cuenta") }, onClick = { menu = false; dialogo = Dialogo.CUENTA }
                                )
                                if (onConfiguracion != null) DropdownMenuItem(
                                    text = { Text("Configuración") }, onClick = { menu = false; onConfiguracion() }
                                )
                                DropdownMenuItem(text = { Text("Ayuda") }, onClick = { menu = false; dialogo = Dialogo.AYUDA })
                                DropdownMenuItem(text = { Text("Cerrar sesión") }, onClick = { menu = false; dialogo = Dialogo.SALIR })
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
                )
                aviso()
            }
        }
    ) { padding ->
        if (session.rol == bandeja.rol && session.rut.isNotBlank()) {
            key(bandeja.rol, session.rut) {
                ListaBandeja(bandeja, session.rut, sincronizando, onAbrir, onPagar, lista, Modifier.padding(padding))
            }
        }
    }
}
