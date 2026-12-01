package com.example.teqgastos.ui.screens.supervisor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AssignmentTurnedIn
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwitchAccount
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.teqgastos.model.TeqRutaFleetCatalog
import com.example.teqgastos.model.UserRole
import com.example.teqgastos.ui.components.AccountSwitcherDialog
import com.example.teqgastos.ui.components.EstadoRendicionBadge
import com.example.teqgastos.ui.components.GlassmorphicBackground
import com.example.teqgastos.ui.components.GlassmorphicCard
import com.example.teqgastos.ui.components.NeumorphicMetricCard
import com.example.teqgastos.ui.components.NielsenHelpDialog
import com.example.teqgastos.ui.components.TeqConfirmationDialog
import com.example.teqgastos.ui.components.formatClp
import com.example.teqgastos.ui.theme.TeqPrimary
import com.example.teqgastos.ui.theme.TeqSuccess
import com.example.teqgastos.ui.viewmodel.SupervisorViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SupervisorBandejaScreen(
    viewModel: SupervisorViewModel,
    onNavigateToRevision: (Long) -> Unit,
    onNavigateToMapaConductores: (() -> Unit)? = null,
    onNavigateToConfiguraciones: (() -> Unit)? = null,
    onLogout: () -> Unit,
    onSwitchAccount: ((UserRole) -> Unit)? = null
) {
    val rendiciones by viewModel.rendicionesPendientes.collectAsState()
    var showHelpDialog by remember { mutableStateOf(false) }
    var showAccountSwitcherDialog by remember { mutableStateOf(false) }
    var showLogoutDialog by remember { mutableStateOf(false) }

    if (showHelpDialog) {
        NielsenHelpDialog(onDismissRequest = { showHelpDialog = false })
    }

    if (showAccountSwitcherDialog) {
        AccountSwitcherDialog(
            currentRole = UserRole.SUPERVISOR,
            onSelectRole = { role ->
                showAccountSwitcherDialog = false
                onSwitchAccount?.invoke(role)
            },
            onLogoutToLogin = {
                showAccountSwitcherDialog = false
                onLogout()
            },
            onDismissRequest = { showAccountSwitcherDialog = false }
        )
    }

    if (showLogoutDialog) {
        TeqConfirmationDialog(
            title = "¿Cerrar Sesión?",
            message = "¿Deseas cerrar la sesión activa de la Dra. Marcela Fuentes (Jefatura de Servicio Técnico)? Se revocarán los tokens de acceso.",
            confirmText = "Cerrar Sesión",
            cancelText = "Cancelar",
            isDestructive = true,
            icon = Icons.AutoMirrored.Filled.Logout,
            onConfirm = {
                showLogoutDialog = false
                onLogout()
            },
            onDismiss = { showLogoutDialog = false }
        )
    }

    GlassmorphicBackground {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "Bandeja de Aprobación",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = TeqPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Jefatura de Servicio Técnico · TEQMED",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = { showAccountSwitcherDialog = true }) {
                            Icon(Icons.Default.SwitchAccount, contentDescription = "Cambiar de Cuenta", tint = TeqPrimary)
                        }
                        onNavigateToConfiguraciones?.let { navConf ->
                            IconButton(onClick = navConf) {
                                Icon(Icons.Default.Settings, contentDescription = "Configuraciones", tint = TeqPrimary)
                            }
                        }
                        IconButton(onClick = { showHelpDialog = true }) {
                            Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = "Ayuda y Políticas", tint = TeqPrimary)
                        }
                        IconButton(onClick = { showLogoutDialog = true }) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Cerrar Sesión")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White.copy(alpha = 0.72f))
                )
            }
        ) { padding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // KPIs Ejecutivos para Jefatura
                item {
                    val montoTotalRevisar = rendiciones.sumOf { it.totalRendidoClp }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        NeumorphicMetricCard(
                            title = "Por Revisar",
                            amount = "${rendiciones.size}",
                            subtitle = "Rendiciones activas",
                            icon = Icons.Default.PendingActions,
                            modifier = Modifier.weight(1f)
                        )
                        NeumorphicMetricCard(
                            title = "Monto Total",
                            amount = montoTotalRevisar.formatClp(),
                            subtitle = "En revisión técnica",
                            icon = Icons.Default.AttachMoney,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Tarjeta de Monitoreo en Vivo de Conductores / Flota en Terreno
                if (onNavigateToMapaConductores != null) {
                    item {
                        GlassmorphicCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 18.dp,
                            elevation = 5.dp,
                            onClick = onNavigateToMapaConductores
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DirectionsCar,
                                    contentDescription = null,
                                    tint = TeqPrimary,
                                    modifier = Modifier.size(30.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Monitoreo de Conductores en Ruta",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = TeqPrimary
                                    )
                                    Text(
                                        text = "${TeqRutaFleetCatalog.CONDUCTORES.size} técnicos en terreno · Ver mapa GPS y telemetría",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Default.Map,
                                    contentDescription = "Abrir mapa de flota",
                                    tint = Color(0xFF00838F),
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = "Rendiciones Pendientes de tu Equipo",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TeqPrimary
                    )
                    Text(
                        text = "Revisa comprobantes en terreno y aprueba con firma digital o devuelve con observaciones.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (rendiciones.isEmpty()) {
                    item {
                        GlassmorphicCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 20.dp
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 36.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(Icons.Default.AssignmentTurnedIn, contentDescription = null, tint = TeqSuccess, modifier = Modifier.size(54.dp))
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text("¡Estás al día!", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                    Text("No tienes rendiciones pendientes de revisión.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                } else {
                    items(rendiciones, key = { it.rendicion.id }) { item ->
                        GlassmorphicCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 18.dp,
                            elevation = 5.dp,
                            onClick = { onNavigateToRevision(item.rendicion.id) }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Default.Person, contentDescription = null, tint = TeqPrimary)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = item.rendicion.tecnicoNombre,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                EstadoRendicionBadge(estado = item.rendicion.estado)
                            }

                            Spacer(modifier = Modifier.height(6.dp))
                            Text(item.rendicion.titulo, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(item.rendicion.centroCostoNombre, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Bottom
                            ) {
                                Column {
                                    Text("Total a Revisar", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                                    Text(item.totalRendidoClp.formatClp(), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, color = TeqPrimary)
                                }
                                Text(
                                    text = "${item.gastos.size} gastos registrados",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
