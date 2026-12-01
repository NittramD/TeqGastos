package com.example.teqgastos.ui.screens.finanzas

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwitchAccount
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.example.teqgastos.data.local.entity.RendicionConGastos
import com.example.teqgastos.model.EstadoRendicion
import com.example.teqgastos.model.UserRole
import com.example.teqgastos.ui.components.AccountSwitcherDialog
import com.example.teqgastos.ui.components.EstadoRendicionBadge
import com.example.teqgastos.ui.components.GlassmorphicBackground
import com.example.teqgastos.ui.components.GlassmorphicCard
import com.example.teqgastos.ui.components.GlassmorphicExtendedFab
import com.example.teqgastos.ui.components.NeumorphicMetricCard
import com.example.teqgastos.ui.components.NielsenHelpDialog
import com.example.teqgastos.ui.components.TeqConfirmationDialog
import com.example.teqgastos.ui.components.formatClp
import com.example.teqgastos.ui.theme.TeqPrimary
import com.example.teqgastos.ui.theme.TeqSuccess
import com.example.teqgastos.ui.viewmodel.FinanzasViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinanzasBandejaScreen(
    viewModel: FinanzasViewModel,
    onNavigateToExportarErp: () -> Unit,
    onNavigateToConfiguraciones: (() -> Unit)? = null,
    onLogout: () -> Unit,
    onSwitchAccount: ((UserRole) -> Unit)? = null
) {
    val rendiciones by viewModel.rendicionesFinanzas.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val uiMessage by viewModel.uiMessage.collectAsState()

    var itemParaPagar by remember { mutableStateOf<RendicionConGastos?>(null) }
    var showHelpDialog by remember { mutableStateOf(false) }
    var showAccountSwitcherDialog by remember { mutableStateOf(false) }
    var showLogoutDialog by remember { mutableStateOf(false) }

    LaunchedEffect(uiMessage) {
        uiMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearUiMessage()
        }
    }

    if (showHelpDialog) {
        NielsenHelpDialog(onDismissRequest = { showHelpDialog = false })
    }

    if (showAccountSwitcherDialog) {
        AccountSwitcherDialog(
            currentRole = UserRole.FINANZAS,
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
            message = "¿Deseas cerrar la sesión activa de Roberto Cabrera (Finanzas y Contabilidad)? Se revocarán los tokens de acceso.",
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

    if (itemParaPagar != null) {
        val pagar = itemParaPagar!!
        TeqConfirmationDialog(
            title = "¿Confirmar Pago de Reembolso?",
            message = "¿Deseas registrar la transferencia por ${pagar.totalReembolsoTecnicoClp.formatClp()} a favor del técnico ${pagar.rendicion.tecnicoNombre} (RUT ${pagar.rendicion.tecnicoRut})? La rendición cambiará a estado 'Reembolsada'.",
            confirmText = "Registrar Pago",
            cancelText = "Cancelar",
            isDestructive = false,
            icon = Icons.Default.Payments,
            onConfirm = {
                viewModel.registrarPagoReembolso(pagar.rendicion.id)
                itemParaPagar = null
            },
            onDismiss = { itemParaPagar = null }
        )
    }

    GlassmorphicBackground {
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "Finanzas y Cierre Contable",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = TeqPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "TEQMED SpA · Aprobación Final y ERP",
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
            },
            floatingActionButton = {
                GlassmorphicExtendedFab(
                    onClick = onNavigateToExportarErp,
                    text = "Exportar a ERP",
                    icon = Icons.Default.FileDownload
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
                val totalReembolsosPendientes = rendiciones
                    .filter { it.rendicion.estado == EstadoRendicion.APROBADA_JEFATURA }
                    .sumOf { it.totalReembolsoTecnicoClp }
                val totalReembolsado = rendiciones
                    .filter { it.rendicion.estado == EstadoRendicion.REEMBOLSADA }
                    .sumOf { it.totalReembolsoTecnicoClp }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        NeumorphicMetricCard(
                            title = "Por Pagar",
                            amount = totalReembolsosPendientes.formatClp(),
                            subtitle = "Aprobado jefatura",
                            icon = Icons.Default.Payments,
                            modifier = Modifier.weight(1f)
                        )
                        NeumorphicMetricCard(
                            title = "Pagado ERP",
                            amount = totalReembolsado.formatClp(),
                            subtitle = "Cierre contable",
                            icon = Icons.Default.AccountBalance,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item {
                    Text(
                        text = "Rendiciones para Pago y Contabilidad",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TeqPrimary
                    )
                }

                if (rendiciones.isEmpty()) {
                    item {
                        GlassmorphicCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 18.dp
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 36.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("No hay rendiciones pendientes en Finanzas.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                } else {
                    items(rendiciones, key = { it.rendicion.id }) { item ->
                        val r = item.rendicion
                        GlassmorphicCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 18.dp,
                            elevation = 5.dp
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = r.tecnicoNombre,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                EstadoRendicionBadge(estado = r.estado)
                            }

                            Text("RUT: ${r.tecnicoRut} · ${r.centroCostoNombre}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(r.titulo, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)

                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("Monto a Reembolsar", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                                    Text(item.totalReembolsoTecnicoClp.formatClp(), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, color = TeqPrimary)
                                }

                                if (r.estado == EstadoRendicion.APROBADA_JEFATURA) {
                                    Button(
                                        onClick = { itemParaPagar = item },
                                        colors = ButtonDefaults.buttonColors(containerColor = TeqSuccess),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Registrar Pago", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                    }
                                } else if (r.estado == EstadoRendicion.REEMBOLSADA) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = TeqSuccess, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Pagado", style = MaterialTheme.typography.labelSmall, color = TeqSuccess, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(72.dp))
                }
            }
        }
    }
}
