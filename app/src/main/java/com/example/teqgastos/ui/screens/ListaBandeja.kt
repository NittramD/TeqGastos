package com.example.teqgastos.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.teqgastos.data.local.dao.FilaBandeja
import com.example.teqgastos.data.local.dao.TotalEstado
import com.example.teqgastos.data.repository.BandejaRendiciones
import com.example.teqgastos.data.repository.OrdenBandeja
import com.example.teqgastos.data.repository.PaginaLista
import com.example.teqgastos.model.EstadoRendicion
import com.example.teqgastos.model.SyncStatus
import com.example.teqgastos.model.UserRole
import com.example.teqgastos.ui.components.EstadoRendicionBadge
import com.example.teqgastos.ui.components.SyncStatusBadge
import com.example.teqgastos.ui.components.TeqButton
import com.example.teqgastos.ui.components.TeqCard
import com.example.teqgastos.ui.components.TeqConfirmationDialog
import com.example.teqgastos.ui.components.formatClp
import com.example.teqgastos.ui.components.neumorphicShadow
import com.example.teqgastos.ui.theme.LocalIsDarkTheme
import com.example.teqgastos.ui.theme.TeqLime
import com.example.teqgastos.ui.theme.TeqPaper
import com.example.teqgastos.ui.theme.TeqPrimary
import com.example.teqgastos.ui.theme.TeqSand
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale
import kotlin.math.roundToInt

@Composable
internal fun ListaBandeja(
    bandeja: BandejaRendiciones,
    rut: String,
    sincronizando: Boolean,
    onAbrir: ((Long) -> Unit)?,
    onPagar: ((Long) -> Unit)?,
    lista: LazyListState,
    modifier: Modifier = Modifier
) {
    var texto by rememberSaveable { mutableStateOf("") }
    var consulta by remember { mutableStateOf(texto.trim()) }
    var estado by rememberSaveable { mutableStateOf<EstadoRendicion?>(null) }
    var orden by rememberSaveable { mutableStateOf(OrdenBandeja.FECHA_DESC) }
    var indice by rememberSaveable { mutableIntStateOf(0) }
    var pagoId by rememberSaveable { mutableStateOf<Long?>(null) }
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    LaunchedEffect(texto) {
        if (consulta != texto.trim()) {
            if (texto.isNotBlank()) delay(180)
            consulta = texto.trim()
            indice = 0
        }
    }
    val totales by remember(bandeja, rut) { bandeja.totales(rut) }.collectAsStateWithLifecycle(initialValue = null)
    val flujo = remember(bandeja, rut, consulta, estado, orden, indice) {
        bandeja.pagina(rut, consulta, estado, orden, indice)
    }
    val pagina = key(flujo) { flujo.collectAsStateWithLifecycle(initialValue = null).value }
    LaunchedEffect(pagina?.indice) { pagina?.let { indice = it.indice } }
    val filtrada = estado != null || texto.isNotBlank()
    val cambiarPagina: (Int) -> Unit = { nueva ->
        indice = nueva
        scope.launch { lista.scrollToItem(0) }
    }

    val pago = pagina?.filas?.find { it.id == pagoId && it.estado == EstadoRendicion.APROBADA_JEFATURA }
    LaunchedEffect(pagina, pagoId) { if (pagina != null && pago == null) pagoId = null }
    if (pago != null && onPagar != null) {
        TeqConfirmationDialog(
            title = "¿Registrar pago?",
            message = "Confirma el reembolso de ${pago.monto.formatClp()} a ${pago.tecnicoNombre}, RUT ${pago.tecnicoRut}.",
            confirmText = "Registrar pago", cancelText = "Cancelar", isDestructive = false, icon = Icons.Default.Payments,
            onConfirm = { pagoId = null; onPagar(pago.id) }, onDismiss = { pagoId = null }
        )
    }
    LazyColumn(
        modifier = modifier.fillMaxSize(), state = lista,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item(key = "resumen") {
            ResumenBandeja(bandeja.rol, totales)
        }
        item(key = "buscar") {
            OutlinedTextField(
                value = texto, onValueChange = { texto = it.take(200) }, singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                ),
                label = { Text("Buscar rendición") },
                placeholder = { Text(if (bandeja.rol == UserRole.TECNICO) "Título o centro de costo" else "Título, técnico o centro de costo") },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                trailingIcon = if (texto.isEmpty()) null else ({
                    IconButton(onClick = { texto = "" }) { Icon(Icons.Default.Clear, "Limpiar búsqueda") }
                })
            )
        }
        item(key = "filtros") {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val estados = listOf<EstadoRendicion?>(null) + bandeja.estados
                SelectorBandeja(estado?.label ?: "Todos los estados", estado != null, estados,
                    { it?.label ?: "Todos los estados" }) { estado = it; indice = 0 }
                val ordenes = if (bandeja.rol == UserRole.TECNICO) OrdenBandeja.entries
                    else listOf(OrdenBandeja.FECHA_DESC, OrdenBandeja.FECHA_ASC, OrdenBandeja.TITULO)
                SelectorBandeja(orden.etiqueta, orden != OrdenBandeja.FECHA_DESC, ordenes,
                    { it.etiqueta }) { orden = it; indice = 0 }
            }
        }
        if (pagina == null || (sincronizando && totales?.isEmpty() == true && !filtrada)) {
            item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        } else if (pagina.total == 0) {
            item {
                Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(if (filtrada) "Sin coincidencias" else when (bandeja.rol) {
                        UserRole.TECNICO -> "Aún no tienes rendiciones"
                        UserRole.SUPERVISOR -> "No hay rendiciones por revisar"
                        UserRole.FINANZAS -> "No hay reembolsos"
                    }, style = MaterialTheme.typography.titleMedium)
                    if (filtrada) TextButton(onClick = { texto = ""; consulta = ""; estado = null; indice = 0 }) {
                        Text("Limpiar filtros")
                    }
                }
            }
        } else {
            item(key = "rango") { NavegacionPagina(pagina, cambiarPagina) }
            items(pagina.filas, key = { it.id }, contentType = { "rendicion" }) { fila ->
                FilaRendicion(fila, bandeja.rol, onAbrir, onSolicitarPago = { pagoId = fila.id })
            }
            if (pagina.ultima > 0 && pagina.filas.size > 3) {
                item(key = "pie") { NavegacionPagina(pagina, cambiarPagina) }
            }
        }
    }
}

@Composable
private fun ResumenBandeja(rol: UserRole, totales: List<TotalEstado>?) {
    val cantidad = totales?.sumOf { it.cantidad } ?: 0
    val monto = when (rol) {
        UserRole.FINANZAS -> totales?.firstOrNull { it.estado == EstadoRendicion.APROBADA_JEFATURA }?.monto ?: 0.0
        else -> totales?.sumOf { it.monto } ?: 0.0
    }
    val etiqueta = when (rol) {
        UserRole.TECNICO -> "Anticipos asignados"
        UserRole.SUPERVISOR -> "Monto por revisar"
        UserRole.FINANZAS -> "Reembolsos por pagar"
    }
    val observadas = totales?.firstOrNull { it.estado == EstadoRendicion.OBSERVADA }?.cantidad ?: 0
    val pagado = totales?.firstOrNull { it.estado == EstadoRendicion.REEMBOLSADA }?.monto ?: 0.0
    val cantidadTexto = if (cantidad == 1) "1 rendición" else "$cantidad rendiciones"
    val detalle = when {
        rol == UserRole.FINANZAS -> "Pagado · " + pagado.formatClp()
        observadas == 1 -> "1 observada"
        observadas > 1 -> "$observadas observadas"
        else -> null
    }
    val proporcion = when {
        rol == UserRole.FINANZAS && monto + pagado > 0 -> (pagado / (monto + pagado)).toFloat()
        rol != UserRole.FINANZAS && cantidad > 0 -> observadas.toFloat() / cantidad
        else -> 0f
    }
    val importe = if (totales == null) "—" else monto.formatClp()
    val isDark = LocalIsDarkTheme.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .neumorphicShadow(cornerRadius = 24.dp, elevation = 7.dp, isDark = isDark),
        shape = RoundedCornerShape(24.dp),
        color = TeqPrimary,
        contentColor = TeqPaper
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp)) {
            val mostrarAnillo = proporcion > 0f && maxWidth >= 312.dp &&
                LocalDensity.current.fontScale <= 1.1f && importe.length <= 12
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(etiqueta, style = MaterialTheme.typography.labelLarge, modifier = Modifier.semantics { heading() })
                    Text(importe, color = TeqLime, style = MaterialTheme.typography.headlineLarge,
                        modifier = Modifier.padding(vertical = 4.dp))
                    if (totales != null) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(cantidadTexto, style = MaterialTheme.typography.bodySmall)
                            if (detalle != null) Text(detalle, style = MaterialTheme.typography.labelMedium, color = TeqSand)
                        }
                    }
                }
                if (mostrarAnillo) {
                    val esPago = rol == UserRole.FINANZAS
                    val porcentaje = (proporcion * 100).roundToInt()
                    Box(Modifier.size(68.dp).semantics {
                        contentDescription = if (esPago) "$porcentaje % del monto pagado" else "$porcentaje % de rendiciones observadas"
                    }, contentAlignment = Alignment.Center) {
                        Canvas(Modifier.fillMaxSize().padding(3.dp)) {
                            val trazo = Stroke(width = 6.dp.toPx())
                            drawCircle(TeqLime.copy(alpha = 0.2f), style = trazo)
                            drawArc(TeqSand, -90f, proporcion * 360f, false, style = trazo)
                        }
                        Icon(if (esPago) Icons.Default.Payments else Icons.Default.AssignmentLate,
                            contentDescription = null, tint = TeqSand, modifier = Modifier.size(26.dp))
                    }
                }
            }
        }
    }
}

@Composable
internal fun <T> SelectorBandeja(
    titulo: String, activo: Boolean, opciones: List<T>, etiqueta: (T) -> String, seleccionar: (T) -> Unit
) {
    var abierto by remember { mutableStateOf(false) }
    Box {
        FilterChip(
            selected = activo, onClick = { abierto = true }, label = { Text(titulo) },
            shape = RoundedCornerShape(50),
            colors = FilterChipDefaults.filterChipColors(
                containerColor = MaterialTheme.colorScheme.surface,
                selectedContainerColor = TeqLime, selectedLabelColor = TeqPrimary,
                selectedTrailingIconColor = TeqPrimary
            ),
            trailingIcon = { Icon(Icons.Default.ArrowDropDown, null) }
        )
        DropdownMenu(expanded = abierto, onDismissRequest = { abierto = false }) {
            opciones.forEach { opcion ->
                DropdownMenuItem(
                    text = { Text(etiqueta(opcion)) },
                    trailingIcon = { if (etiqueta(opcion) == titulo) Icon(Icons.Default.Check, "Seleccionado") },
                    onClick = { abierto = false; seleccionar(opcion) }
                )
            }
        }
    }
}

@Composable
internal fun NavegacionPagina(pagina: PaginaLista<*>, mover: (Int) -> Unit) {
    val inicio = pagina.indice * PaginaLista.TAMANO + 1
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            if (pagina.ultima > 0) "$inicio–${inicio + pagina.filas.size - 1} de ${pagina.total}"
            else if (pagina.total == 1) "1 resultado" else "${pagina.total} resultados",
            modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (pagina.ultima > 0) {
            IconButton(onClick = { mover(pagina.indice - 1) }, enabled = pagina.indice > 0) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Página anterior")
            }
            IconButton(onClick = { mover(pagina.indice + 1) }, enabled = pagina.indice < pagina.ultima) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Página siguiente")
            }
        }
    }
}

@Composable
private fun FilaRendicion(fila: FilaBandeja, rol: UserRole, onAbrir: ((Long) -> Unit)?, onSolicitarPago: () -> Unit) {
    val colores = MaterialTheme.colorScheme
    TeqCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 20.dp,
        onClick = if (onAbrir == null) null else { { onAbrir(fila.id) } }
    ) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(fila.titulo, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (onAbrir != null) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = colores.onSurfaceVariant)
            }
            val descripcion = if (rol == UserRole.TECNICO) {
                val fechas = remember(fila.fechaInicio, fila.fechaFin) { periodo(fila.fechaInicio, fila.fechaFin) }
                "${fila.centroCostoNombre} · $fechas"
            } else "${fila.tecnicoNombre} · ${fila.centroCostoNombre}"
            Text(descripcion, style = MaterialTheme.typography.bodySmall, color = colores.onSurfaceVariant)
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    EstadoRendicionBadge(fila.estado)
                    if (rol == UserRole.TECNICO && fila.syncStatus != SyncStatus.SYNCED) SyncStatusBadge(fila.syncStatus)
                }
                if (rol != UserRole.TECNICO || fila.monto > 0) {
                    Text(fila.monto.formatClp(), Modifier.align(Alignment.CenterVertically).padding(start = 4.dp),
                        style = MaterialTheme.typography.titleMedium, color = colores.primary, fontWeight = FontWeight.SemiBold)
                }
            }
            if (rol == UserRole.FINANZAS && fila.estado == EstadoRendicion.APROBADA_JEFATURA) {
                TeqButton(onClick = onSolicitarPago, modifier = Modifier.align(Alignment.End)) {
                    Text("Registrar pago")
                }
            }
        }
    }
}

private val fechaCorta = DateTimeFormatter.ofPattern("d MMM uuuu", Locale.forLanguageTag("es-CL"))

private fun periodo(inicio: String, fin: String): String = try {
    val desde = LocalDate.parse(inicio)
    val hasta = LocalDate.parse(fin)
    when {
        desde == hasta -> desde.format(fechaCorta)
        desde.year == hasta.year && desde.month == hasta.month -> "${desde.dayOfMonth}–${hasta.format(fechaCorta)}"
        else -> "${desde.format(fechaCorta)} – ${hasta.format(fechaCorta)}"
    }
} catch (_: DateTimeParseException) {
    listOf(inicio, fin).filter { it.isNotBlank() }.distinct().joinToString(" – ")
}
