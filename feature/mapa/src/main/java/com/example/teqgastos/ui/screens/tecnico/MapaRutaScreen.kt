package com.example.teqgastos.ui.screens.tecnico

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AltRoute
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.teqgastos.feature.mapa.DriverTrackingEngine
import com.example.teqgastos.feature.mapa.MapTileStyle
import com.example.teqgastos.model.ConductorFlota
import com.example.teqgastos.model.DriverTrackingStatus
import com.example.teqgastos.model.TrasladoTeqRuta
import com.example.teqgastos.ui.components.TeqButton
import com.example.teqgastos.ui.components.TeqCard
import com.example.teqgastos.ui.components.TeqOdometerWidget
import com.example.teqgastos.ui.components.TeqRutaMapViewer
import com.example.teqgastos.ui.components.VehiculoTeqmed
import com.example.teqgastos.ui.components.formatClp
import com.example.teqgastos.ui.components.launchExternalGpsNavigation
import com.example.teqgastos.ui.theme.TeqPrimary
import com.example.teqgastos.ui.theme.TeqSuccess
import com.example.teqgastos.ui.theme.TeqWarning
import kotlinx.coroutines.delay

/**
 * Pantalla Completa de Seguimiento de Conductores y Mapa de Tramos TeqRuta.
 * Todos los tramos y conductores provienen exclusivamente de la base de datos vía API REST.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapaRutaScreen(
    rendicionId: Long = 0L,
    initialTramoId: String? = null,
    conductores: List<ConductorFlota> = emptyList(),
    tramos: List<TrasladoTeqRuta> = emptyList(),
    isLoading: Boolean = false,
    onRetry: (() -> Unit)? = null,
    onNavigateBack: () -> Unit
) {
    if (conductores.isEmpty() || tramos.isEmpty()) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            Scaffold(
                containerColor = Color.Transparent,
                topBar = {
                    CenterAlignedTopAppBar(
                        title = {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "Seguimiento de Conductores",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "TeqRuta GPS · Base de Datos en Vivo",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        navigationIcon = {
                            IconButton(onClick = onNavigateBack) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        )
                    )
                }
            ) { padding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(color = TeqPrimary)
                            Text(
                                text = "Cargando tramos y flota desde la base de datos...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.AltRoute,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.outline,
                                modifier = Modifier.size(44.dp)
                            )
                            Text(
                                text = "Sin datos de rutas o conductores disponibles",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Verifica la conexión con la API REST y que existan registros en tramos_teqruta y conductores_flota.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (onRetry != null) {
                                TeqButton(onClick = onRetry) {
                                    Text("Reintentar conexión")
                                }
                            }
                        }
                    }
                }
            }
        }
        return
    }

    val context = LocalContext.current
    val vehiculosFlota = remember(conductores) {
        conductores.map { VehiculoTeqmed(nombre = it.vehiculo, patente = it.patente) }
            .distinctBy { it.patente }
    }

    val initialDriver = remember(initialTramoId, conductores) {
        conductores.firstOrNull { it.tramoId == initialTramoId } ?: conductores.first()
    }

    var selectedDriverId by remember(conductores) { mutableStateOf(initialDriver.id) }
    var selectedTramoId by remember(tramos, initialTramoId) {
        mutableStateOf(
            initialTramoId?.takeIf { id -> tramos.any { it.id == id } }
                ?: tramos.firstOrNull { it.id == initialDriver.tramoId }?.id
                ?: tramos.first().id
        )
    }
    var showOdometer by remember { mutableStateOf(false) }

    // Estado del seguimiento en vivo
    var isTrackingPlaying by remember { mutableStateOf(true) }
    var speedMultiplier by remember { mutableIntStateOf(1) }
    var progress by remember(selectedDriverId, selectedTramoId) {
        val drv = conductores.firstOrNull { it.id == selectedDriverId }
        mutableFloatStateOf(drv?.progresoInicial ?: 0.25f)
    }
    var mapStyle by remember { mutableStateOf(MapTileStyle.VOYAGER) }
    var followDriver by remember { mutableStateOf(false) }
    var fitBoundsTrigger by remember { mutableIntStateOf(0) }

    val activeDriver = remember(selectedDriverId, conductores) {
        conductores.firstOrNull { it.id == selectedDriverId } ?: conductores.first()
    }
    val activeTramo = remember(selectedTramoId, tramos) {
        tramos.firstOrNull { it.id == selectedTramoId } ?: tramos.first()
    }

    // Motor de simulación fluida de telemetría GPS (cada 550 ms)
    LaunchedEffect(isTrackingPlaying, speedMultiplier, selectedTramoId, selectedDriverId) {
        while (isTrackingPlaying) {
            delay(550L)
            val step = 0.008f * speedMultiplier
            progress = if (progress + step >= 1f) 1f else progress + step
            if (progress >= 1f) {
                isTrackingPlaying = false
            }
        }
    }

    val telemetry = remember(activeTramo, activeDriver, progress, isTrackingPlaying) {
        DriverTrackingEngine.computeTelemetry(
            traslado = activeTramo,
            conductor = activeDriver,
            progress = progress,
            isPlaying = isTrackingPlaying
        )
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "Seguimiento de Conductores",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "TeqRuta GPS · Flota TEQMED Macrozona Sur",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                        IconButton(onClick = { showOdometer = !showOdometer }) {
                            Icon(
                                imageVector = Icons.Default.Speed,
                                contentDescription = "Odómetro Flota TEQMED",
                                tint = if (showOdometer) Color(0xFFDC2626) else TeqPrimary
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                AnimatedVisibility(visible = showOdometer) {
                    TeqOdometerWidget(
                        vehiculos = vehiculosFlota,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }

                // 1. Selector de Conductores Activos en Terreno
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(conductores) { drv ->
                        val isSelected = drv.id == selectedDriverId
                        val statusColor = when (drv.status) {
                            DriverTrackingStatus.EN_RUTA -> TeqSuccess
                            DriverTrackingStatus.EN_PEAJE -> TeqWarning
                            DriverTrackingStatus.EN_HOSPITAL -> TeqPrimary
                            DriverTrackingStatus.DETENIDO -> Color(0xFF64748B)
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) TeqPrimary else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (isSelected) Color.White.copy(alpha = 0.6f) else Color.White.copy(alpha = 0.9f)
                            ),
                            shadowElevation = if (isSelected) 4.dp else 1.dp,
                            modifier = Modifier.clickable {
                                selectedDriverId = drv.id
                                selectedTramoId = drv.tramoId
                                progress = drv.progresoInicial
                                isTrackingPlaying = true
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isSelected) Color.White.copy(alpha = 0.22f)
                                            else TeqPrimary.copy(alpha = 0.12f)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DirectionsCar,
                                        contentDescription = null,
                                        tint = if (isSelected) Color.White else TeqPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(if (isSelected) Color(0xFFD8FF7C) else statusColor)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = drv.nombre,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1
                                        )
                                    }
                                    Text(
                                        text = "${drv.patente} · ${drv.tramoId}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isSelected) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. Selector rápido de Tramos + Capas de Mapa
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(tramos) { t ->
                        val isSelected = t.id == selectedTramoId
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                selectedTramoId = t.id
                                progress = 0.15f
                                isTrackingPlaying = true
                            },
                            label = {
                                Text(
                                    text = "${t.id} · ${t.destinoNombre.substringBefore("(").trim()}",
                                    maxLines = 1
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.AltRoute,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = TeqPrimary,
                                selectedLabelColor = Color.White,
                                selectedLeadingIconColor = Color.White,
                                containerColor = Color.White.copy(alpha = 0.78f),
                                labelColor = MaterialTheme.colorScheme.onSurface
                            ),
                            shape = RoundedCornerShape(10.dp)
                        )
                    }
                }

                // 3. Visor de Mapa Principal con Controles Flotantes
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    TeqRutaMapViewer(
                        traslados = tramos,
                        selectedTramoId = selectedTramoId,
                        showControlsOverlay = false,
                        telemetry = telemetry,
                        conductor = activeDriver,
                        tileStyle = mapStyle,
                        followDriver = followDriver,
                        fitBoundsTrigger = fitBoundsTrigger,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Badge superior izquierdo de estado en vivo
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xEE0D211E),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when (telemetry.status) {
                                            DriverTrackingStatus.EN_RUTA -> Color(0xFF00E676)
                                            DriverTrackingStatus.EN_PEAJE -> Color(0xFFF59E0B)
                                            DriverTrackingStatus.EN_HOSPITAL -> Color(0xFFC9ED74)
                                            DriverTrackingStatus.DETENIDO -> Color(0xFF94A3B8)
                                        }
                                    )
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${telemetry.status.label.uppercase()} · ${mapStyle.label}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }

                    // Botonera flotante derecha (Capas, Seguir Conductor, Encuadrar Ruta)
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                    ) {
                        FilledIconButton(
                            onClick = {
                                val styles = MapTileStyle.entries
                                mapStyle = styles[(styles.indexOf(mapStyle) + 1) % styles.size]
                            },
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = Color(0xEE0D211E),
                                contentColor = Color.White
                            ),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(Icons.Default.Layers, contentDescription = "Cambiar capa de mapa", modifier = Modifier.size(20.dp))
                        }

                        FilledIconButton(
                            onClick = { followDriver = !followDriver },
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = if (followDriver) TeqPrimary else Color(0xEE0D211E),
                                contentColor = Color.White
                            ),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(Icons.Default.MyLocation, contentDescription = "Seguir vehículo", modifier = Modifier.size(20.dp))
                        }

                        FilledIconButton(
                            onClick = {
                                followDriver = false
                                fitBoundsTrigger++
                            },
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = Color(0xEE0D211E),
                                contentColor = Color.White
                            ),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(Icons.Default.FitScreen, contentDescription = "Ver ruta completa", modifier = Modifier.size(20.dp))
                        }
                    }
                }

                // 4. Telemetría y controles del conductor
                TeqCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    cornerRadius = 20.dp,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${activeDriver.nombre} · ${activeDriver.vehiculo}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Próximo hito: ${telemetry.proximoHito}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "${(telemetry.progress * 100).toInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    LinearProgressIndicator(
                        progress = { telemetry.progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = TeqPrimary.copy(alpha = 0.15f)
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // Métricas de Telemetría en Tiempo Real
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TelemetryStatItem("Velocidad", "${telemetry.velocidadActualKmh} km/h", TeqPrimary)
                        TelemetryStatItem("Recorrido", "${telemetry.kmRecorridos} km", TeqSuccess)
                        TelemetryStatItem("ETA", telemetry.etaFormateado, MaterialTheme.colorScheme.onSurface)
                        TelemetryStatItem("Peajes TAG", activeTramo.peajesClp.formatClp(), TeqWarning)
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Controles de Simulación en Vivo + GPS Externo
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isTrackingPlaying) TeqWarning.copy(alpha = 0.16f) else TeqSuccess.copy(alpha = 0.16f),
                            modifier = Modifier.clickable {
                                if (progress >= 0.995f) progress = 0f
                                isTrackingPlaying = !isTrackingPlaying
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (isTrackingPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    tint = if (isTrackingPlaying) TeqWarning else TeqSuccess,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (isTrackingPlaying) "Pausar" else "Seguir",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isTrackingPlaying) TeqWarning else TeqSuccess
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                            modifier = Modifier.clickable {
                                speedMultiplier = when (speedMultiplier) {
                                    1 -> 2
                                    2 -> 5
                                    else -> 1
                                }
                            }
                        ) {
                            Text(
                                text = "${speedMultiplier}x",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.clickable {
                                progress = 0f
                                isTrackingPlaying = true
                            }
                        ) {
                            Box(
                                modifier = Modifier.padding(9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Replay,
                                    contentDescription = "Reiniciar recorrido",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        TeqButton(
                            onClick = {
                                launchExternalGpsNavigation(
                                    context = context,
                                    origenLat = telemetry.lat,
                                    origenLng = telemetry.lng,
                                    destinoLat = activeTramo.destinoLat,
                                    destinoLng = activeTramo.destinoLng,
                                    destinoNombre = activeTramo.destinoNombre
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Navigation,
                                contentDescription = null,
                                tint = LocalContentColor.current,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "GPS Ruta",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = LocalContentColor.current
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryStatItem(
    label: String,
    value: String,
    valueColor: Color
) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.outline
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = valueColor
        )
    }
}
