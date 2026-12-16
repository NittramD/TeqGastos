package com.example.teqgastos.ui.screens.supervisor

import android.util.Log
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.teqgastos.data.local.entity.GastoEntity
import com.example.teqgastos.data.repository.PaginaLista
import com.example.teqgastos.model.EstadoGasto
import com.example.teqgastos.ui.components.EstadoGastoBadge
import com.example.teqgastos.ui.components.EstadoRendicionBadge
import com.example.teqgastos.ui.components.NielsenHelpDialog
import com.example.teqgastos.ui.components.SignatureDialog
import com.example.teqgastos.ui.components.TeqButton
import com.example.teqgastos.ui.components.TeqConfirmationDialog
import com.example.teqgastos.ui.components.formatClp
import com.example.teqgastos.ui.screens.NavegacionPagina
import com.example.teqgastos.ui.screens.SelectorBandeja
import com.example.teqgastos.ui.theme.TeqWarning
import com.example.teqgastos.ui.viewmodel.SupervisorViewModel
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RevisionRendicionScreen(
    rendicionId: Long,
    viewModel: SupervisorViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToVisorFoto: (Long) -> Unit
) {
    LaunchedEffect(rendicionId) {
        viewModel.loadRendicion(rendicionId)
    }

    val rendicionConGastos by viewModel.currentRendicion.collectAsState()
    val userSession by viewModel.userSession.collectAsState()
    val auditoriaList by remember(viewModel, rendicionId) { viewModel.getAuditoriaFlow(rendicionId) }.collectAsState(initial = emptyList())
    val snackbarHostState = remember { SnackbarHostState() }
    val uiMessage by viewModel.uiMessage.collectAsState()
    val context = LocalContext.current

    var gastoParaObservar by remember { mutableStateOf<GastoEntity?>(null) }
    var textoObservacion by remember { mutableStateOf("") }
    var observacionError by remember { mutableStateOf<String?>(null) }
    var mostrarModalAuditoria by remember { mutableStateOf(false) }
    var showConfirmAprobarDialog by remember { mutableStateOf(false) }
    var showSignatureDialog by remember { mutableStateOf(false) }
    var showHelpDialog by remember { mutableStateOf(false) }

    LaunchedEffect(uiMessage) {
        uiMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearUiMessage()
        }
    }

    if (showHelpDialog) {
        NielsenHelpDialog(onDismissRequest = { showHelpDialog = false })
    }

    if (showSignatureDialog && rendicionConGastos != null) {
        val rItem = rendicionConGastos!!
        SignatureDialog(
            titulo = "Firma de Aprobación de Jefatura",
            subtitulo = "Estampe su rúbrica digital manuscrita para autorizar formalmente la rendición médica '${rItem.rendicion.titulo}' por ${rItem.totalRendidoClp.formatClp()} y derivarla a Finanzas.",
            nombreFirmante = userSession.nombre,
            rutFirmante = userSession.rut,
            onDismissRequest = { showSignatureDialog = false },
            onSignatureConfirmed = { _, signatureFile ->
                showSignatureDialog = false
                try {
                    val targetDir = File(context.filesDir, "signatures").apply { if (!exists()) mkdirs() }
                    val targetFile = File(targetDir, "supervisor_signature_${rItem.rendicion.id}.png")
                    signatureFile.copyTo(targetFile, overwrite = true)
                } catch (e: Exception) {
                    Log.w("RevisionRendicion", "No se pudo respaldar firma: ${e.message}")
                }
                viewModel.aprobarTodaLaRendicion(rItem.rendicion.id) {
                    onNavigateBack()
                }
            }
        )
    }

    if (showConfirmAprobarDialog && rendicionConGastos != null) {
        val rItem = rendicionConGastos!!
        TeqConfirmationDialog(
            title = "¿Aprobar Rendición de Servicio?",
            message = "¿Confirmas la aprobación de '${rItem.rendicion.titulo}' por ${rItem.totalRendidoClp.formatClp()}? A continuación deberás estampar la firma de aprobación de jefatura.",
            confirmText = "Aprobar y Firmar",
            cancelText = "Continuar Revisando",
            isDestructive = false,
            icon = Icons.Default.CheckCircle,
            onConfirm = {
                showConfirmAprobarDialog = false
                showSignatureDialog = true
            },
            onDismiss = { showConfirmAprobarDialog = false }
        )
    }

    if (rendicionConGastos == null) {
        Scaffold { padding ->
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        }
        return
    }

    val item = rendicionConGastos!!
    val r = item.rendicion
    var estado by rememberSaveable(rendicionId) { mutableStateOf<EstadoGasto?>(null) }
    var indice by rememberSaveable(rendicionId, estado) { mutableStateOf(0) }
    val gastos = remember(item.gastos, estado) {
        item.gastos.filter { estado == null || it.estadoGasto == estado }.sortedByDescending { it.id }
    }
    val pagina = PaginaLista.deLista(gastos, indice)
    LaunchedEffect(pagina.indice) { indice = pagina.indice }

    // Diálogo de Auditoría / Bitácora Inalterable
    if (mostrarModalAuditoria) {
        AlertDialog(
            onDismissRequest = { mostrarModalAuditoria = false },
            title = { Text("Bitácora de Auditoría", fontWeight = FontWeight.Bold) },
            text = {
                LazyColumn(modifier = Modifier.height(300.dp)) {
                    if (auditoriaList.isEmpty()) {
                        item { Text("Sin registros previos en la bitácora.", color = MaterialTheme.colorScheme.outline) }
                    } else {
                        items(auditoriaList) { registro ->
                            Column(modifier = Modifier.padding(vertical = 6.dp)) {
                                Text(
                                    text = "${registro.fechaHora} · ${registro.accion}",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "${registro.usuarioNombre} (${registro.usuarioRut})",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = registro.detalle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { mostrarModalAuditoria = false }) {
                    Text("Cerrar")
                }
            }
        )
    }

    // Diálogo de Observación de Gasto
    if (gastoParaObservar != null) {
        AlertDialog(
            onDismissRequest = { gastoParaObservar = null },
            title = { Text("Observar Gasto", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text(
                        text = "Indique la corrección requerida para el técnico (${gastoParaObservar?.categoriaNombre} - ${gastoParaObservar?.montoClp?.formatClp()}):",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    // Heurística #7 (Eficiencia) y #9 (Diagnóstico de Errores): Sugerencias rápidas
                    Text("Sugerencias rápidas:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                    val sugerencias = listOf(
                        "Foto poco legible / borrosa",
                        "RUT no coincide con boleta",
                        "Falta justificar exceso de tope",
                        "Falta desglose o comprobante válido"
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                    ) {
                        items(sugerencias.size) { index ->
                            val sug = sugerencias[index]
                            FilterChip(
                                selected = textoObservacion.contains(sug),
                                onClick = {
                                    textoObservacion = if (textoObservacion.isBlank()) sug else "$textoObservacion. $sug"
                                    observacionError = null
                                },
                                label = { Text(sug, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = textoObservacion,
                        onValueChange = {
                            textoObservacion = it
                            observacionError = if (it.trim().length < 10) "Debe ingresar al menos 10 caracteres." else null
                        },
                        placeholder = { Text("Ej: Boleta arrugada o ilegible, adjuntar comprobante claro...") },
                        isError = observacionError != null,
                        supportingText = { observacionError?.let { Text(it, color = MaterialTheme.colorScheme.error) } },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (textoObservacion.trim().length >= 10) {
                            viewModel.observarGasto(
                                gastoId = gastoParaObservar!!.id,
                                rendicionId = r.id,
                                comentario = textoObservacion.trim(),
                                onComplete = {
                                    gastoParaObservar = null
                                    textoObservacion = ""
                                }
                            )
                        } else {
                            observacionError = "Ingrese un comentario de al menos 10 caracteres."
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TeqWarning)
                ) {
                    Text("Confirmar Observación")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { gastoParaObservar = null }) {
                    Text("Cancelar")
                }
            }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column(modifier = Modifier.fillMaxWidth().padding(end = 4.dp)) {
                        Text(
                            text = r.tecnicoNombre,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = r.titulo,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.outline,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
                actions = {
                    IconButton(onClick = { showHelpDialog = true }) {
                        Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = "Ayuda y Políticas", tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = { mostrarModalAuditoria = true }) {
                        Icon(Icons.Default.History, contentDescription = "Bitácora de Auditoría", tint = MaterialTheme.colorScheme.primary)
                    }
                    EstadoRendicionBadge(estado = r.estado, modifier = Modifier.padding(end = 12.dp))
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        },
        bottomBar = {
            Surface(tonalElevation = 6.dp, shadowElevation = 8.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Monto Total", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                        Text(item.totalRendidoClp.formatClp(), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                    }
                    TeqButton(
                        onClick = { showSignatureDialog = true },
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, tint = LocalContentColor.current)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Aprobar Rendición", fontWeight = FontWeight.Bold, color = LocalContentColor.current)
                    }
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                SelectorBandeja(estado?.label ?: "Todos los gastos", estado != null,
                    listOf(null) + EstadoGasto.entries, { it?.label ?: "Todos los gastos" }) { estado = it }
            }
            if (pagina.total > 0) {
                item { NavegacionPagina(pagina) { indice = it } }
            } else {
                item { Text(if (estado == null) "Sin gastos registrados" else "Sin gastos en este estado") }
            }
            items(pagina.filas, key = { it.id }) { gasto ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(gasto.categoriaNombre, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                            EstadoGastoBadge(estado = gasto.estadoGasto)
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${gasto.nombreProveedor} · RUT: ${gasto.rutProveedor}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "Folio: ${gasto.nroComprobante} · Fecha: ${gasto.fechaGasto} · ${gasto.formaPago.shortLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline
                        )

                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = gasto.montoClp.formatClp(),
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )

                        if (!gasto.justificacionTope.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(8.dp)) {
                                    Text("Justificación de exceso de tope:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onTertiaryContainer)
                                    Text(gasto.justificacionTope, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onTertiaryContainer)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (gasto.fotoComprobanteUri != null) {
                                Row(
                                    modifier = Modifier.clickable { onNavigateToVisorFoto(gasto.id) },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Visibility, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Auditar Comprobante", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                }
                            } else {
                                Text("Sin imagen", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                IconButton(
                                    onClick = { viewModel.aprobarGasto(gasto.id) },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(Icons.Default.Check, contentDescription = "Aprobar Gasto", tint = MaterialTheme.colorScheme.primary)
                                }
                                IconButton(
                                    onClick = {
                                        gastoParaObservar = gasto
                                        textoObservacion = gasto.observacionSupervisor ?: ""
                                    },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(Icons.Default.Warning, contentDescription = "Observar Gasto", tint = MaterialTheme.colorScheme.tertiary)
                                }
                                IconButton(
                                    onClick = { viewModel.rechazarGasto(gasto.id, "Rechazado por Jefatura") },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Rechazar Gasto", tint = Color.Red)
                                }
                            }
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(60.dp))
            }
        }
    }
}
