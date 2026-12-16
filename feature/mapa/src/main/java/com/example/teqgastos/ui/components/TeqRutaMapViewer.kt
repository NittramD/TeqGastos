package com.example.teqgastos.ui.components

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.ViewGroup
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AltRoute
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.teqgastos.feature.mapa.DriverLiveTelemetry
import com.example.teqgastos.feature.mapa.DriverTrackingEngine
import com.example.teqgastos.feature.mapa.MapTileStyle
import com.example.teqgastos.model.ConductorFlota
import com.example.teqgastos.model.TrasladoTeqRuta
import com.example.teqgastos.ui.theme.TeqPrimary
import com.example.teqgastos.ui.theme.TeqSuccess
import com.example.teqgastos.ui.theme.TeqWarning

/**
 * Visor Avanzado de Mapas Geográficos y Seguimiento de Conductores en Tiempo Real (TeqRuta).
 * Soporta Leaflet/OpenStreetMap (Voyager, Modo Nocturno, Satelital) con actualización JS fluida
 * del vehículo en ruta y motor vectorial Canvas 100% offline con radar pulsante.
 */
@Composable
fun TeqRutaMapViewer(
    traslados: List<TrasladoTeqRuta>,
    modifier: Modifier = Modifier,
    selectedTramoId: String? = null,
    isOfflineForced: Boolean = false,
    showControlsOverlay: Boolean = true,
    telemetry: DriverLiveTelemetry? = null,
    conductor: ConductorFlota? = null,
    tileStyle: MapTileStyle = if (isOfflineForced) MapTileStyle.OFFLINE_VECTOR else MapTileStyle.VOYAGER,
    followDriver: Boolean = false,
    fitBoundsTrigger: Int = 0
) {
    val context = LocalContext.current
    var internalOfflineToggle by remember { mutableStateOf(isOfflineForced) }
    var webMapLoadFailed by remember(selectedTramoId, tileStyle) { mutableStateOf(false) }
    val effectiveStyle = if (showControlsOverlay && internalOfflineToggle) MapTileStyle.OFFLINE_VECTOR else tileStyle
    val isCanvasMode = effectiveStyle == MapTileStyle.OFFLINE_VECTOR || webMapLoadFailed

    val activeTrasladoIndex = remember(traslados, selectedTramoId) {
        val found = traslados.indexOfFirst { it.id == selectedTramoId }
        if (found >= 0) found else 0
    }

    val currentTraslado = traslados.getOrNull(activeTrasladoIndex) ?: traslados.firstOrNull()

    Box(
        modifier = modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xFF0B1324))
    ) {
        if (currentTraslado != null) {
            if (!isCanvasMode) {
                LeafletWebViewMap(
                    traslado = currentTraslado,
                    telemetry = telemetry,
                    conductor = conductor,
                    tileStyle = effectiveStyle,
                    followDriver = followDriver,
                    fitBoundsTrigger = fitBoundsTrigger,
                    onWebMapUnavailable = { webMapLoadFailed = true },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                TeqRutaOfflineVectorMap(
                    traslado = currentTraslado,
                    telemetry = telemetry,
                    conductor = conductor,
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (showControlsOverlay) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp)
                        .align(Alignment.TopCenter)
                ) {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.AltRoute,
                                        contentDescription = null,
                                        tint = TeqPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = currentTraslado.tramo,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    color = if (isCanvasMode) TeqWarning.copy(alpha = 0.15f) else TeqSuccess.copy(alpha = 0.15f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = if (isCanvasMode) "Offline" else effectiveStyle.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isCanvasMode) TeqWarning else TeqSuccess,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text("Distancia", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                                    Text("${currentTraslado.kilometros} km", fontWeight = FontWeight.Bold, color = TeqPrimary)
                                }
                                Column {
                                    Text("Tiempo Est.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                                    Text(currentTraslado.tiempoEstimado, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                }
                                Column {
                                    Text("Peajes TAG", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                                    Text(currentTraslado.peajesClp.formatClp(), fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                }
                                Column {
                                    Text("Combustible", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                                    Text(currentTraslado.combustibleClp.formatClp(), fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                }
                            }
                        }
                    }
                }

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp)
                        .align(Alignment.BottomCenter)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { internalOfflineToggle = !internalOfflineToggle },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = if (isCanvasMode) Icons.Default.Explore else Icons.Default.DirectionsCar,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isCanvasMode) "Ver Mapa Web" else "Vector Offline",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Button(
                            onClick = {
                                launchExternalGpsNavigation(
                                    context = context,
                                    origenLat = currentTraslado.origenLat,
                                    origenLng = currentTraslado.origenLng,
                                    destinoLat = currentTraslado.destinoLat,
                                    destinoLng = currentTraslado.destinoLng,
                                    destinoNombre = currentTraslado.destinoNombre
                                )
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = TeqPrimary),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Navigation,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = Color.White
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Abrir GPS",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Mapa Interactivo Leaflet con puente JS para seguimiento en vivo del vehículo sin recargar el WebView.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun LeafletWebViewMap(
    traslado: TrasladoTeqRuta,
    telemetry: DriverLiveTelemetry?,
    conductor: ConductorFlota?,
    tileStyle: MapTileStyle,
    followDriver: Boolean,
    fitBoundsTrigger: Int,
    onWebMapUnavailable: () -> Unit,
    modifier: Modifier = Modifier
) {
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var isPageReady by remember { mutableStateOf(false) }

    val waypoints = remember(traslado) { DriverTrackingEngine.buildRouteWaypoints(traslado) }

    val polylineJson = remember(waypoints) {
        waypoints.joinToString(prefix = "[", postfix = "]") { "[${it.lat}, ${it.lng}]" }
    }

    val checkpointsJson = remember(traslado) {
        traslado.puntosRuta.joinToString(prefix = "[", postfix = "]") { pt ->
            val label = (pt.etiqueta ?: "Punto de Control")
                .replace("\\", "\\\\")
                .replace("'", "\\'")
            "{lat:${pt.lat}, lng:${pt.lng}, label:'$label'}"
        }
    }

    val initialLat = telemetry?.lat ?: traslado.origenLat
    val initialLng = telemetry?.lng ?: traslado.origenLng
    val initialProgress = telemetry?.progress ?: 0f
    val initialHeading = telemetry?.headingDegrees ?: 0.0
    val driverLabel = (conductor?.let { "${it.nombre} · ${it.patente}" } ?: "Móvil TEQMED")
        .replace("\\", "\\\\")
        .replace("'", "\\'")
    val loadKey = "${traslado.id}|$driverLabel"

    val htmlContent = remember(loadKey) {
        val origenSafe = traslado.origenNombre.replace("\\", "\\\\").replace("'", "\\'")
        val destinoSafe = traslado.destinoNombre.replace("\\", "\\\\").replace("'", "\\'")
        val initialStyleKey = if (tileStyle == MapTileStyle.OFFLINE_VECTOR) MapTileStyle.VOYAGER.jsKey else tileStyle.jsKey
        """
        <!DOCTYPE html>
        <html>
        <head>
            <meta charset="utf-8" />
            <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
            <link rel="stylesheet" href="https://unpkg.com/leaflet@1.9.4/dist/leaflet.css" />
            <script src="https://unpkg.com/leaflet@1.9.4/dist/leaflet.js"></script>
            <style>
                html, body {
                    width: 100%;
                    height: 100%;
                    margin: 0;
                    padding: 0;
                    overflow: hidden;
                    background-color: #0B1324;
                }
                #map {
                    position: fixed;
                    top: 0;
                    right: 0;
                    bottom: 0;
                    left: 0;
                    width: 100vw;
                    height: 100vh;
                    height: 100dvh;
                    background-color: #0B1324;
                }
                .leaflet-popup-content-wrapper {
                    border-radius: 12px;
                    font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
                    box-shadow: 0 8px 24px rgba(0,0,0,0.3);
                }
                .badge-hospital {
                    background: #0061A4;
                    color: white;
                    padding: 2px 8px;
                    border-radius: 6px;
                    font-weight: bold;
                    font-size: 11px;
                }
                .driver-pulse {
                    width: 34px;
                    height: 34px;
                    border-radius: 50%;
                    background: rgba(0, 229, 255, 0.28);
                    display: flex;
                    align-items: center;
                    justify-content: center;
                    animation: pulseRing 1.6s ease-out infinite;
                }
                .driver-core {
                    width: 22px;
                    height: 22px;
                    border-radius: 50%;
                    background: linear-gradient(135deg, #0061A4, #00ACC1);
                    border: 2.5px solid #FFFFFF;
                    box-shadow: 0 3px 10px rgba(0,0,0,0.55);
                    display: flex;
                    align-items: center;
                    justify-content: center;
                    color: white;
                    font-size: 11px;
                    font-weight: bold;
                }
                @keyframes pulseRing {
                    0% { transform: scale(0.92); box-shadow: 0 0 0 0 rgba(0, 229, 255, 0.7); }
                    70% { transform: scale(1.08); box-shadow: 0 0 0 14px rgba(0, 229, 255, 0); }
                    100% { transform: scale(0.92); box-shadow: 0 0 0 0 rgba(0, 229, 255, 0); }
                }
            </style>
        </head>
        <body>
            <div id="map"></div>
            <script>
                (function() {
                    if (typeof L === 'undefined') {
                        window.__teqMapFailed = true;
                        return;
                    }

                    var routePoints = $polylineJson;
                    var segLengths = [];
                    var totalRouteLen = 0;
                    for (var s = 0; s < routePoints.length - 1; s++) {
                        var len = Math.hypot(
                            routePoints[s + 1][0] - routePoints[s][0],
                            routePoints[s + 1][1] - routePoints[s][1]
                        );
                        segLengths.push(len);
                        totalRouteLen += len;
                    }

                    function buildCompletedTrail(lat, lng, progress) {
                        var trail = [routePoints[0]];
                        var clamped = Math.max(0, Math.min(1, progress || 0));
                        var targetDist = clamped * totalRouteLen;
                        var acc = 0;
                        for (var i = 0; i < segLengths.length; i++) {
                            if (acc + segLengths[i] < targetDist && i + 1 < routePoints.length - 1) {
                                trail.push(routePoints[i + 1]);
                                acc += segLengths[i];
                            } else {
                                break;
                            }
                        }
                        trail.push([lat, lng]);
                        return trail;
                    }

                    var map = L.map('map', { zoomControl: false, attributionControl: true })
                        .setView([$initialLat, $initialLng], 9);
                    map.attributionControl.setPrefix(false);

                    var layers = {
                        voyager: L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
                            maxZoom: 19,
                            attribution: '&copy; OpenStreetMap'
                        }),
                        dark: L.layerGroup([
                            L.tileLayer('https://server.arcgisonline.com/ArcGIS/rest/services/Canvas/World_Dark_Gray_Base/MapServer/tile/{z}/{y}/{x}', {
                                maxZoom: 16,
                                attribution: '&copy; Esri'
                            }),
                            L.tileLayer('https://server.arcgisonline.com/ArcGIS/rest/services/Canvas/World_Dark_Gray_Reference/MapServer/tile/{z}/{y}/{x}', {
                                maxZoom: 16
                            })
                        ]),
                        satellite: L.layerGroup([
                            L.tileLayer('https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}', {
                                maxZoom: 18,
                                attribution: '&copy; Esri'
                            }),
                            L.tileLayer('https://server.arcgisonline.com/ArcGIS/rest/services/Reference/World_Boundaries_and_Places/MapServer/tile/{z}/{y}/{x}', {
                                maxZoom: 18
                            })
                        ])
                    };
                    var activeLayerKey = '$initialStyleKey';
                    var activeLayer = layers[activeLayerKey] || layers.voyager;
                    activeLayer.addTo(map);

                    window.setMapStyle = function(key) {
                        if (!layers[key] || key === activeLayerKey) return;
                        map.removeLayer(activeLayer);
                        activeLayerKey = key;
                        activeLayer = layers[key];
                        activeLayer.addTo(map);
                    };

                    // Halo y polilínea base (ruta pendiente)
                    L.polyline(routePoints, {
                        color: '#00E5FF',
                        weight: 9,
                        opacity: 0.25
                    }).addTo(map);

                    var routeLine = L.polyline(routePoints, {
                        color: '#0061A4',
                        weight: 4.5,
                        opacity: 0.85,
                        dashArray: '8, 6',
                        lineJoin: 'round'
                    }).addTo(map);

                    // Línea de progreso recorrido (verde esmeralda/cian)
                    var completedLine = L.polyline(buildCompletedTrail($initialLat, $initialLng, $initialProgress), {
                        color: '#00E676',
                        weight: 5.5,
                        opacity: 0.95,
                        lineJoin: 'round'
                    }).addTo(map);

                    // Puntos intermedios / Peajes TAG
                    var checkpoints = $checkpointsJson;
                    checkpoints.forEach(function(cp) {
                        var cpIcon = L.divIcon({
                            html: '<div style="background:#F59E0B;width:14px;height:14px;border-radius:50%;border:2.5px solid #FFFFFF;box-shadow:0 2px 6px rgba(0,0,0,0.45);"></div>',
                            className: 'cp-pin',
                            iconSize: [14, 14],
                            iconAnchor: [7, 7]
                        });
                        L.marker([cp.lat, cp.lng], { icon: cpIcon })
                            .addTo(map)
                            .bindPopup('<b>Punto de Control / Peaje</b><br>' + cp.label);
                    });

                    // Marcador de Origen
                    var startIcon = L.divIcon({
                        html: '<div style="background:#16A34A;width:18px;height:18px;border-radius:50%;border:3px solid #FFFFFF;box-shadow:0 0 10px rgba(22,163,74,0.7);"></div>',
                        className: 'start-pin',
                        iconSize: [18, 18],
                        iconAnchor: [9, 9]
                    });
                    L.marker([${traslado.origenLat}, ${traslado.origenLng}], { icon: startIcon })
                        .addTo(map)
                        .bindPopup('<b>Origen:</b> $origenSafe<br><span class="badge-hospital">Base TEQMED</span>');

                    // Marcador de Destino Hospitalario
                    var endIcon = L.divIcon({
                        html: '<div style="background:#DC2626;width:24px;height:24px;border-radius:50%;border:3px solid #FFFFFF;box-shadow:0 0 14px rgba(220,38,38,0.85);display:flex;align-items:center;justify-content:center;color:white;font-weight:bold;font-size:14px;">+</div>',
                        className: 'end-pin',
                        iconSize: [24, 24],
                        iconAnchor: [12, 12]
                    });
                    L.marker([${traslado.destinoLat}, ${traslado.destinoLng}], { icon: endIcon })
                        .addTo(map)
                        .bindPopup('<b>Destino Hospitalario:</b> $destinoSafe<br>Distancia: ${traslado.kilometros} km');

                    // Marcador Móvil del Conductor con Pulso en Tiempo Real
                    var driverIcon = L.divIcon({
                        html: '<div class="driver-pulse"><div class="driver-core"><svg id="driver-arrow" viewBox="0 0 24 24" width="13" height="13" style="display:block;transform:rotate(${initialHeading}deg)"><path d="M12 2L19 20L12 16.5L5 20Z" fill="#FFFFFF"/></svg></div></div>',
                        className: 'driver-marker',
                        iconSize: [34, 34],
                        iconAnchor: [17, 17]
                    });
                    var driverMarker = L.marker([$initialLat, $initialLng], { icon: driverIcon, zIndexOffset: 1000 })
                        .addTo(map)
                        .bindPopup('<b>$driverLabel</b><br>Seguimiento GPS Activo');

                    window.updateDriverPosition = function(lat, lng, heading, speed, follow, progress) {
                        driverMarker.setLatLng([lat, lng]);
                        var arrow = document.getElementById('driver-arrow');
                        if (arrow) {
                            arrow.style.transform = 'rotate(' + heading + 'deg)';
                        }
                        completedLine.setLatLngs(buildCompletedTrail(lat, lng, progress));

                        if (follow) {
                            map.panTo([lat, lng], { animate: true, duration: 0.45 });
                        }
                    };

                    var hasInitialFit = false;
                    window.fitFullRoute = function() {
                        map.invalidateSize(true);
                        var sz = map.getSize();
                        if (sz.x > 0 && sz.y > 0) {
                            map.fitBounds(routeLine.getBounds(), { padding: [48, 48] });
                            hasInitialFit = true;
                        }
                    };

                    function ensureSizedAndFit() {
                        map.invalidateSize(true);
                        var sz = map.getSize();
                        if (sz.x > 0 && sz.y > 0 && !hasInitialFit) {
                            map.fitBounds(routeLine.getBounds(), { padding: [48, 48] });
                            hasInitialFit = true;
                        }
                    }

                    window.addEventListener('resize', function() {
                        map.invalidateSize(true);
                        if (!hasInitialFit) ensureSizedAndFit();
                    });
                    if (typeof ResizeObserver !== 'undefined') {
                        new ResizeObserver(function() {
                            map.invalidateSize(true);
                            if (!hasInitialFit) ensureSizedAndFit();
                        }).observe(document.getElementById('map'));
                    }

                    requestAnimationFrame(ensureSizedAndFit);
                    setTimeout(ensureSizedAndFit, 180);
                    window.__teqMapReady = true;
                })();
            </script>
        </body>
        </html>
        """.trimIndent()
    }

    // Actualizar posición del vehículo vía JS sin recargar el mapa
    LaunchedEffect(telemetry, followDriver, isPageReady) {
        if (isPageReady && telemetry != null) {
            webViewRef?.evaluateJavascript(
                "if (typeof window.updateDriverPosition === 'function') { window.updateDriverPosition(${telemetry.lat}, ${telemetry.lng}, ${telemetry.headingDegrees}, ${telemetry.velocidadActualKmh}, $followDriver, ${telemetry.progress}); }",
                null
            )
        }
    }

    // Cambiar capa de mapa (Voyager / Nocturno / Satelital) vía JS
    LaunchedEffect(tileStyle, isPageReady) {
        if (isPageReady && tileStyle != MapTileStyle.OFFLINE_VECTOR) {
            webViewRef?.evaluateJavascript(
                "if (typeof window.setMapStyle === 'function') { window.setMapStyle('${tileStyle.jsKey}'); }",
                null
            )
        }
    }

    // Re-encuadrar toda la ruta cuando el usuario presiona "Ver Ruta"
    LaunchedEffect(fitBoundsTrigger, isPageReady) {
        if (isPageReady && fitBoundsTrigger > 0) {
            webViewRef?.evaluateJavascript(
                "if (typeof window.fitFullRoute === 'function') { window.fitFullRoute(); }",
                null
            )
        }
    }

    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                setBackgroundColor(android.graphics.Color.parseColor("#0B1324"))
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    cacheMode = WebSettings.LOAD_DEFAULT
                    useWideViewPort = false
                    loadWithOverviewMode = false
                    builtInZoomControls = false
                    displayZoomControls = false
                    userAgentString = "$userAgentString TeqGastos/1.0"
                }
                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        view?.evaluateJavascript("Boolean(window.__teqMapReady)") { result ->
                            if (result == "true") {
                                isPageReady = true
                            } else {
                                onWebMapUnavailable()
                            }
                        }
                    }

                    override fun onReceivedError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        error: WebResourceError?
                    ) {
                        super.onReceivedError(view, request, error)
                        val reqUrl = request?.url?.toString().orEmpty()
                        if (request?.isForMainFrame == true || reqUrl.contains("leaflet.js")) {
                            onWebMapUnavailable()
                        }
                    }
                }
                tag = loadKey
                webViewRef = this
                loadDataWithBaseURL("https://teqgastos.teqmed.cl", htmlContent, "text/html", "UTF-8", null)
            }
        },
        update = { webView ->
            if (webView.layoutParams == null ||
                webView.layoutParams.width != ViewGroup.LayoutParams.MATCH_PARENT ||
                webView.layoutParams.height != ViewGroup.LayoutParams.MATCH_PARENT
            ) {
                webView.layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }
            val lastLoaded = webView.tag as? String
            if (lastLoaded != loadKey) {
                isPageReady = false
                webView.tag = loadKey
                webView.loadDataWithBaseURL("https://teqgastos.teqmed.cl", htmlContent, "text/html", "UTF-8", null)
            }
        },
        onRelease = { webView ->
            webViewRef = null
            isPageReady = false
            webView.stopLoading()
            webView.destroy()
        },
        modifier = modifier
    )
}

/**
 * Motor Vectorial Nativo en Canvas 100% Offline con vehículo animado, radar pulsante,
 * ruta recorrida vs pendiente y peajes TAG destacados.
 */
@Composable
private fun TeqRutaOfflineVectorMap(
    traslado: TrasladoTeqRuta,
    telemetry: DriverLiveTelemetry?,
    conductor: ConductorFlota?,
    modifier: Modifier = Modifier
) {
    val allCoords = remember(traslado) { DriverTrackingEngine.buildRouteWaypoints(traslado) }

    val infiniteTransition = rememberInfiniteTransition(label = "driverRadarPulse")
    val radarRadius by infiniteTransition.animateFloat(
        initialValue = 16f,
        targetValue = 42f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "radarRadius"
    )
    val radarAlpha by infiniteTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "radarAlpha"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF0A1428), Color(0xFF0F1E3A), Color(0xFF091224))
                )
            )
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp, vertical = 48.dp)
        ) {
            val width = size.width
            val height = size.height

            val minLat = allCoords.minOf { it.lat }
            val maxLat = allCoords.maxOf { it.lat }
            val minLng = allCoords.minOf { it.lng }
            val maxLng = allCoords.maxOf { it.lng }

            val latSpan = (maxLat - minLat).coerceAtLeast(0.05)
            val lngSpan = (maxLng - minLng).coerceAtLeast(0.05)

            fun project(lat: Double, lng: Double): Offset {
                val xNorm = ((lng - minLng) / lngSpan).toFloat()
                val yNorm = 1f - ((lat - minLat) / latSpan).toFloat()
                return Offset(
                    x = (xNorm * (width - 110f)) + 55f,
                    y = (yNorm * (height - 140f)) + 70f
                )
            }

            // 1. Cuadrícula táctica GPS
            val gridPaint = Color(0x16FFFFFF)
            for (i in 0..5) {
                val x = width * (i / 5f)
                drawLine(gridPaint, Offset(x, 0f), Offset(x, height), strokeWidth = 1f)
                val y = height * (i / 5f)
                drawLine(gridPaint, Offset(0f, y), Offset(width, y), strokeWidth = 1f)
            }

            val offsets = allCoords.map { project(it.lat, it.lng) }

            // 2. Ruta completa (pendiente)
            val fullPath = Path().apply {
                offsets.forEachIndexed { idx, pt ->
                    if (idx == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
                }
            }
            drawPath(
                path = fullPath,
                color = Color(0x3000E5FF),
                style = Stroke(width = 14f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawPath(
                path = fullPath,
                color = Color(0xFF38BDF8),
                style = Stroke(
                    width = 5f,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 12f), 0f)
                )
            )

            // 3. Ruta recorrida hasta posición actual del conductor
            val driverPt = if (telemetry != null) {
                project(telemetry.lat, telemetry.lng)
            } else {
                offsets.first()
            }

            if (telemetry != null && telemetry.progress > 0.01f && offsets.size >= 2) {
                val segLengths = DoubleArray(allCoords.size - 1) { i ->
                    kotlin.math.hypot(
                        allCoords[i + 1].lat - allCoords[i].lat,
                        allCoords[i + 1].lng - allCoords[i].lng
                    )
                }
                val totalLen = segLengths.sum()
                val targetDist = telemetry.progress.toDouble().coerceIn(0.0, 1.0) * totalLen
                var acc = 0.0
                val completedPath = Path().apply {
                    moveTo(offsets.first().x, offsets.first().y)
                    for (i in segLengths.indices) {
                        if (acc + segLengths[i] < targetDist && i + 1 < offsets.lastIndex) {
                            lineTo(offsets[i + 1].x, offsets[i + 1].y)
                            acc += segLengths[i]
                        } else {
                            break
                        }
                    }
                    lineTo(driverPt.x, driverPt.y)
                }
                drawPath(
                    path = completedPath,
                    color = Color(0xFF00E676),
                    style = Stroke(width = 7f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            // 4. Peajes / Puntos intermedios (Ámbar)
            offsets.drop(1).dropLast(1).forEach { pt ->
                drawCircle(color = Color(0x35F59E0B), radius = 13f, center = pt)
                drawCircle(color = Color(0xFFF59E0B), radius = 6.5f, center = pt)
                drawCircle(color = Color.White, radius = 2.8f, center = pt)
            }

            // 5. Origen (Verde)
            val startPt = offsets.first()
            drawCircle(color = Color(0x4016A34A), radius = 16f, center = startPt)
            drawCircle(color = Color(0xFF16A34A), radius = 9f, center = startPt)
            drawCircle(color = Color.White, radius = 3.5f, center = startPt)

            // 6. Destino Hospitalario (Rojo)
            val endPt = offsets.last()
            drawCircle(color = Color(0x40DC2626), radius = 20f, center = endPt)
            drawCircle(color = Color(0xFFDC2626), radius = 11f, center = endPt)
            drawCircle(color = Color.White, radius = 4.5f, center = endPt)

            // 7. Vehículo del Conductor con Radar Pulsante
            drawCircle(
                color = Color(0xFF00E5FF).copy(alpha = radarAlpha),
                radius = radarRadius,
                center = driverPt
            )
            drawCircle(color = Color(0xFF0061A4), radius = 13f, center = driverPt)
            drawCircle(color = Color.White, radius = 13f, center = driverPt, style = Stroke(width = 3f))
            drawCircle(color = Color(0xFF00E5FF), radius = 5f, center = driverPt)

            // 8. Etiquetas limpias
            val textPaint = android.graphics.Paint().apply {
                color = android.graphics.Color.WHITE
                textSize = 30f
                isAntiAlias = true
                typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
            }
            val subTextPaint = android.graphics.Paint().apply {
                color = android.graphics.Color.parseColor("#94A3B8")
                textSize = 24f
                isAntiAlias = true
            }
            val driverPaint = android.graphics.Paint().apply {
                color = android.graphics.Color.parseColor("#38BDF8")
                textSize = 26f
                isAntiAlias = true
                typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
            }

            drawContext.canvas.nativeCanvas.apply {
                fun clampedX(preferredX: Float, text: String, paint: android.graphics.Paint): Float {
                    val tw = paint.measureText(text)
                    val maxX = (width - tw - 12f).coerceAtLeast(8f)
                    return preferredX.coerceIn(8f, maxX)
                }

                val originLabel = "● ${traslado.origenNombre}"
                val destLabel = "✚ ${traslado.destinoNombre.substringBefore("(").trim()}"
                val badge = conductor?.let { "${it.patente} · ${telemetry?.velocidadActualKmh ?: 0} km/h" } ?: "${traslado.kilometros} km"
                val subLabel = "${traslado.kilometros} km · ${traslado.tiempoEstimado}"

                drawText(originLabel, clampedX(startPt.x + 18f, originLabel, textPaint), startPt.y + 8f, textPaint)
                drawText(destLabel, clampedX(endPt.x + 20f, destLabel, textPaint), endPt.y + 8f, textPaint)
                drawText(badge, clampedX(driverPt.x + 18f, badge, driverPaint), (driverPt.y - 16f).coerceAtLeast(32f), driverPaint)
                drawText(subLabel, clampedX(endPt.x + 20f, subLabel, subTextPaint), endPt.y + 38f, subTextPaint)
            }
        }
    }
}

fun launchExternalGpsNavigation(
    context: Context,
    origenLat: Double,
    origenLng: Double,
    destinoLat: Double,
    destinoLng: Double,
    destinoNombre: String
) {
    try {
        val uri = Uri.parse("https://www.google.com/maps/dir/?api=1&origin=$origenLat,$origenLng&destination=$destinoLat,$destinoLng&travelmode=driving")
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        context.startActivity(intent)
    } catch (_: Exception) {
        val geoUri = Uri.parse("geo:$destinoLat,$destinoLng?q=$destinoLat,$destinoLng($destinoNombre)")
        val fallbackIntent = Intent(Intent.ACTION_VIEW, geoUri).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        context.startActivity(fallbackIntent)
    }
}
