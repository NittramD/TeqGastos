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
import com.example.teqgastos.model.CoordenadaGps
import com.example.teqgastos.model.DriverTrackingStatus
import com.example.teqgastos.model.TeqRutaFleetCatalog
import com.example.teqgastos.model.TrasladoTeqRuta
import com.example.teqgastos.ui.components.TeqButton
import com.example.teqgastos.ui.components.TeqCard
import com.example.teqgastos.ui.components.TeqOdometerWidget
import com.example.teqgastos.ui.components.TeqRutaMapViewer
import com.example.teqgastos.ui.components.formatClp
import com.example.teqgastos.ui.components.launchExternalGpsNavigation
import com.example.teqgastos.ui.theme.TeqPrimary
import com.example.teqgastos.ui.theme.TeqSuccess
import com.example.teqgastos.ui.theme.TeqWarning
import kotlinx.coroutines.delay

val TRAMOS_CATALOGO_TEQRUTA = listOf(
    TrasladoTeqRuta(
        id = "TR-01",
        tramo = "Concepción ➔ Hospital Los Ángeles",
        kilometros = 132.5,
        peajesClp = 4900.0,
        combustibleClp = 23800.0,
        fecha = "2026-11-24",
        origenNombre = "Base TEQMED Concepción",
        origenLat = -36.8270,
        origenLng = -73.0503,
        destinoNombre = "Hospital Dr. Víctor Ríos Ruiz (Los Ángeles)",
        destinoLat = -37.4697,
        destinoLng = -72.3537,
        puntosRuta = listOf(
            CoordenadaGps(-36.8850, -72.8250, "Peaje Chaimávida (Ruta 146)"),
            CoordenadaGps(-37.0340, -72.4040, "Enlace Cabrero / Ruta 5 Sur"),
            CoordenadaGps(-37.2150, -72.3830, "Salto del Laja")
        ),
        peajesDetalle = listOf("Peaje Chaimávida", "Peaje Cabrero"),
        tiempoEstimado = "1h 45m"
    ),
    TrasladoTeqRuta(
        id = "TR-02",
        tramo = "Los Ángeles ➔ Hospital Regional Temuco",
        kilometros = 168.0,
        peajesClp = 6200.0,
        combustibleClp = 31000.0,
        fecha = "2026-11-25",
        origenNombre = "Hospital Los Ángeles",
        origenLat = -37.4697,
        origenLng = -72.3537,
        destinoNombre = "Hospital Dr. Hernán Henríquez Aravena (Temuco)",
        destinoLat = -38.7397,
        destinoLng = -72.5901,
        puntosRuta = listOf(
            CoordenadaGps(-37.7170, -72.2410, "Mulchén / Peaje Las Maicas"),
            CoordenadaGps(-37.9550, -72.4340, "Collipulli / Viaducto Malleco"),
            CoordenadaGps(-38.2320, -72.3330, "Victoria / Peaje Púa"),
            CoordenadaGps(-38.5310, -72.4410, "Lautaro")
        ),
        peajesDetalle = listOf("Peaje Las Maicas", "Peaje Púa"),
        tiempoEstimado = "2h 10m"
    ),
    TrasladoTeqRuta(
        id = "TR-03",
        tramo = "Temuco ➔ Hospital Las Higueras Talcahuano",
        kilometros = 285.0,
        peajesClp = 9500.0,
        combustibleClp = 48500.0,
        fecha = "2026-11-26",
        origenNombre = "Hospital Temuco",
        origenLat = -38.7397,
        origenLng = -72.5901,
        destinoNombre = "Hospital Las Higueras (Talcahuano)",
        destinoLat = -36.7262,
        destinoLng = -73.1166,
        puntosRuta = listOf(
            CoordenadaGps(-38.2320, -72.3330, "Victoria / Peaje Púa"),
            CoordenadaGps(-37.4697, -72.3537, "Los Ángeles"),
            CoordenadaGps(-37.0340, -72.4040, "Cabrero / Ruta 146"),
            CoordenadaGps(-36.8270, -73.0503, "Concepción")
        ),
        peajesDetalle = listOf("Peaje Púa", "Peaje Las Maicas", "Peaje Chaimávida"),
        tiempoEstimado = "3h 30m"
    ),
    TrasladoTeqRuta(
        id = "TR-04",
        tramo = "Concepción ➔ Hospital Herminda Martín Chillán",
        kilometros = 104.0,
        peajesClp = 4700.0,
        combustibleClp = 19200.0,
        fecha = "2026-11-27",
        origenNombre = "Base TEQMED Concepción",
        origenLat = -36.8270,
        origenLng = -73.0503,
        destinoNombre = "Hospital Clínico Herminda Martín (Chillán)",
        destinoLat = -36.6066,
        destinoLng = -72.1034,
        puntosRuta = listOf(
            CoordenadaGps(-36.7450, -72.7630, "Autopista del Itata / Peaje Agua Amarilla")
        ),
        peajesDetalle = listOf("Peaje Agua Amarilla"),
        tiempoEstimado = "1h 15m"
    )
)

/**
 * Pantalla Completa de Seguimiento de Conductores y Mapa de Tramos TeqRuta.
 * Permite monitorear la flota de técnicos biomédicos en tiempo real, simular desplazamiento GPS,
 * cambiar capas de mapa (Voyager, Nocturno, Satélite, Vector Offline) y lanzar navegación asistida.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapaRutaScreen(
    rendicionId: Long = 0L,
    initialTramoId: String? = null,
    conductores: List<ConductorFlota> = TeqRutaFleetCatalog.CONDUCTORES,
    tramos: List<TrasladoTeqRuta> = TRAMOS_CATALOGO_TEQRUTA,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val safeConductores = conductores.ifEmpty { TeqRutaFleetCatalog.CONDUCTORES }
    val safeTramos = tramos.ifEmpty { TRAMOS_CATALOGO_TEQRUTA }

    val initialDriver = remember(initialTramoId, safeConductores) {
        safeConductores.firstOrNull { it.tramoId == initialTramoId } ?: safeConductores.first()
    }

    var selectedDriverId by remember { mutableStateOf(initialDriver.id) }
    var selectedTramoId by remember { mutableStateOf(initialTramoId ?: initialDriver.tramoId) }
    var showOdometer by remember { mutableStateOf(false) }

    // Estado del seguimiento en vivo
    var isTrackingPlaying by remember { mutableStateOf(true) }
    var speedMultiplier by remember { mutableIntStateOf(1) }
    var progress by remember(selectedDriverId, selectedTramoId) {
        val drv = safeConductores.firstOrNull { it.id == selectedDriverId }
        mutableFloatStateOf(drv?.progresoInicial ?: 0.25f)
    }
    var mapStyle by remember { mutableStateOf(MapTileStyle.VOYAGER) }
    var followDriver by remember { mutableStateOf(false) }
    var fitBoundsTrigger by remember { mutableIntStateOf(0) }

    val activeDriver = remember(selectedDriverId, safeConductores) {
        safeConductores.firstOrNull { it.id == selectedDriverId } ?: safeConductores.first()
    }
    val activeTramo = remember(selectedTramoId, safeTramos) {
        safeTramos.firstOrNull { it.id == selectedTramoId } ?: safeTramos.first()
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
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }

                // 1. Selector de Conductores Activos en Terreno
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(safeConductores) { drv ->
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
                    items(safeTramos) { t ->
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
                        traslados = safeTramos,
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
