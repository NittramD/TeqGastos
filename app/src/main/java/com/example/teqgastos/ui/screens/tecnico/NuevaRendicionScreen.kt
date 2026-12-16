package com.example.teqgastos.ui.screens.tecnico

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.teqgastos.data.local.entity.CentroCostoEntity
import com.example.teqgastos.ui.components.TeqButton
import com.example.teqgastos.ui.components.NielsenHelpDialog
import com.example.teqgastos.ui.components.TeqButton
import com.example.teqgastos.ui.components.TeqConfirmationDialog
import com.example.teqgastos.ui.viewmodel.TecnicoViewModel
import java.time.LocalDate
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.heightIn
import com.example.teqgastos.ui.viewmodel.validateRendicion

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NuevaRendicionScreen(
    viewModel: TecnicoViewModel,
    onNavigateBack: () -> Unit,
    onRendicionCreated: (Long) -> Unit
) {
    val centrosCosto by viewModel.centrosCosto.collectAsState()
    val userSession by viewModel.userSession.collectAsState()
    val isLoadingCatalogos by viewModel.isLoadingCatalogos.collectAsState()

    // Cargar Centros de Costo en vivo desde GET /api/v1/catalogos/centros-costo al abrir el formulario
    LaunchedEffect(Unit) {
        viewModel.refrescarCatalogosDesdeApi()
    }

    val initialDate by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    val initialEnd by rememberSaveable { mutableStateOf(LocalDate.now().plusDays(2).toString()) }
    var titulo by rememberSaveable { mutableStateOf("") }
    var fechaInicio by rememberSaveable { mutableStateOf(initialDate) }
    var fechaFin by rememberSaveable { mutableStateOf(initialEnd) }
    var selectedCentroId by rememberSaveable { mutableStateOf<Long?>(null) }
    val selectedCentroCosto = centrosCosto.firstOrNull { it.id == selectedCentroId }
    var expandedDropdown by remember { mutableStateOf(false) }
    var fondoInicialInput by rememberSaveable { mutableStateOf("") }
    val isCreating by viewModel.isCreating.collectAsState()
    val uiMessage by viewModel.uiMessage.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var attempted by rememberSaveable { mutableStateOf(false) }
    val fondo = if (fondoInicialInput.isBlank()) 0.0 else fondoInicialInput.toDoubleOrNull() ?: Double.NaN
    val errors = validateRendicion(titulo, selectedCentroCosto?.id, fechaInicio, fechaFin, fondo)
    LaunchedEffect(uiMessage) {
        uiMessage?.let {
            viewModel.clearUiMessage()
            snackbarHostState.showSnackbar(it)
        }
    }

    var tituloError by remember { mutableStateOf<String?>(null) }
    var centroError by remember { mutableStateOf<String?>(null) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var showHelpDialog by remember { mutableStateOf(false) }

    val isDirty = titulo.isNotBlank() || selectedCentroId != null || fondoInicialInput.isNotBlank() || fechaInicio != initialDate || fechaFin != initialEnd
    val handleBack = {
        if (isCreating) { /* Wait for the pending save. */ } else if (isDirty) {
            showDiscardDialog = true
        } else {
            onNavigateBack()
        }
    }

    BackHandler(enabled = isDirty || isCreating, onBack = handleBack)

    if (showHelpDialog) {
        NielsenHelpDialog(onDismissRequest = { showHelpDialog = false })
    }

    if (showDiscardDialog) {
        TeqConfirmationDialog(
            title = "¿Descartar Comisión de Servicio?",
            message = "Tienes datos ingresados sin guardar. Si abandonas la pantalla ahora, se perderán.",
            confirmText = "Descartar",
            cancelText = "Continuar Editando",
            isDestructive = true,
            onConfirm = {
                showDiscardDialog = false
                onNavigateBack()
            },
            onDismiss = { showDiscardDialog = false }
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Nueva Comisión de Servicio", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = handleBack, enabled = !isCreating) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Volver")
                    }
                },
                actions = {
                    IconButton(onClick = { showHelpDialog = true }) {
                        Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = "Ayuda y Políticas", tint = MaterialTheme.colorScheme.primary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text(
                    text = "Datos de la Comisión en Terreno",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Primero crea la rendición; después agrega los gastos y envíala a jefatura. Los campos con * son obligatorios.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Título o Motivo
            item {
                OutlinedTextField(
                    value = titulo,
                    enabled = !isCreating,
                    onValueChange = {
                        titulo = it
                        tituloError = if (it.trim().length < 5) "Ingrese un motivo descriptivo (mín. 5 letras)" else null
                    },
                    label = { Text("Título / Motivo de la Comisión *") },
                    placeholder = { Text("Ej: Mantención Tomógrafo Hospital Las Higueras") },
                    isError = tituloError != null,
                    trailingIcon = {
                        if (tituloError != null) {
                            Icon(Icons.Default.Error, contentDescription = "Error título", tint = MaterialTheme.colorScheme.error)
                        } else if (titulo.trim().length >= 5) {
                            Icon(Icons.Default.CheckCircle, contentDescription = "Título válido", tint = MaterialTheme.colorScheme.primary)
                        }
                    },
                    supportingText = { tituloError?.let { Text(it, color = MaterialTheme.colorScheme.error) } },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
            }

            // Selector de Centro de Costo (ExposedDropdownMenu cargado desde la API)
            item {
                ExposedDropdownMenuBox(
                    expanded = expandedDropdown,
                    onExpandedChange = {
                        if (!isCreating) {
                            if (!expandedDropdown) {
                                viewModel.refrescarCatalogosDesdeApi()
                            }
                            if (centrosCosto.isNotEmpty() || expandedDropdown) {
                                expandedDropdown = !expandedDropdown
                            }
                        }
                    }
                ) {
                    OutlinedTextField(
                        value = selectedCentroCosto?.let { "${it.codigo} - ${it.nombre}" } ?: "",
                        onValueChange = {},
                        readOnly = true,
                        enabled = !isCreating,
                        label = { Text("Centro de Costo Asignado (API) *") },
                        placeholder = {
                            Text(
                                when {
                                    isLoadingCatalogos && centrosCosto.isEmpty() -> "Consultando centros de costo en la API…"
                                    centrosCosto.isEmpty() -> "Sin conexión con API (toque para reintentar)"
                                    else -> "Seleccionar clínica u hospital"
                                }
                            )
                        },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedDropdown) },
                        isError = centroError != null,
                        supportingText = {
                            if (centroError != null) {
                                Text(centroError!!, color = MaterialTheme.colorScheme.error)
                            } else {
                                Text(
                                    text = "Catálogo sincronizado en vivo desde /api/v1/catalogos/centros-costo (${centrosCosto.size} disponibles)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.outline
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(),
                        shape = RoundedCornerShape(12.dp)
                    )

                    ExposedDropdownMenu(
                        expanded = expandedDropdown,
                        onDismissRequest = { expandedDropdown = false }
                    ) {
                        centrosCosto.forEach { centro ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(centro.nombre, fontWeight = FontWeight.SemiBold)
                                        Text("${centro.codigo} · ${centro.ciudad}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
                                    }
                                },
                                onClick = {
                                    selectedCentroId = centro.id
                                    centroError = null
                                    expandedDropdown = false
                                }
                            )
                        }
                    }
                }
            }

            // Rango de Fechas
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = fechaInicio,
                        enabled = !isCreating,
                        isError = attempted && errors.inicio != null,
                        supportingText = { Text(if (attempted) errors.inicio ?: "Formato: AAAA-MM-DD" else "Formato: AAAA-MM-DD") },
                        onValueChange = { fechaInicio = it },
                        label = { Text("Fecha Inicio (AAAA-MM-DD)") },
                        leadingIcon = { Icon(Icons.Default.CalendarMonth, contentDescription = null) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedTextField(
                        value = fechaFin,
                        enabled = !isCreating,
                        isError = attempted && errors.fin != null,
                        supportingText = { Text(if (attempted) errors.fin ?: "El mismo día o después del inicio." else "El mismo día o después del inicio.") },
                        onValueChange = { fechaFin = it },
                        label = { Text("Fecha Término") },
                        leadingIcon = { Icon(Icons.Default.CalendarMonth, contentDescription = null) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            }

            // Fondo por Rendir Inicial
            item {
                OutlinedTextField(
                    value = fondoInicialInput,
                    enabled = !isCreating,
                    isError = attempted && errors.fondo != null,
                    onValueChange = { fondoInicialInput = it.filter { char -> char.isDigit() } },
                    label = { Text("Fondo por Rendir Inicial (Opcional)") },
                    placeholder = { Text("Ej: 80000") },
                    prefix = { Text("$ ") },
                    supportingText = { Text(if (attempted) errors.fondo ?: "Déjalo vacío si no recibiste un anticipo." else "Déjalo vacío si no recibiste un anticipo.") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
            }

            // Botón de Guardar
            item {
                Spacer(modifier = Modifier.height(16.dp))
                TeqButton(
                    onClick = {
                        attempted = true
                        tituloError = errors.titulo
                        centroError = errors.centro
                        if (errors.isValid && !isCreating) {
                            val centro = selectedCentroCosto!!
                            viewModel.createRendicion(
                                titulo = titulo.trim(),
                                fechaInicio = fechaInicio.trim(),
                                fechaFin = fechaFin.trim(),
                                tecnicoNombre = userSession.nombre,
                                tecnicoRut = userSession.rut,
                                centroCostoId = centro.id,
                                centroCostoNombre = centro.nombre,
                                fondoInicial = fondo,
                                onSuccess = { newId ->
                                    onRendicionCreated(newId)
                                }
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp),
                    enabled = !isCreating && centrosCosto.isNotEmpty()
                ) {
                    if (isCreating) CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    else Icon(Icons.Default.Check, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (isCreating) "Guardando rendición…" else "Crear rendición y agregar gastos", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
