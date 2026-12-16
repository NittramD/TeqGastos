package com.example.teqgastos.data.remote.api

import com.example.teqgastos.data.local.entity.AuditoriaEntity
import com.example.teqgastos.data.local.entity.CategoriaGastoEntity
import com.example.teqgastos.data.local.entity.CentroCostoEntity
import com.example.teqgastos.data.local.entity.GastoEntity
import com.example.teqgastos.data.local.entity.RendicionEntity
import com.example.teqgastos.model.ConductorFlota
import com.example.teqgastos.model.CoordenadaGps
import com.example.teqgastos.model.DriverTrackingStatus
import com.example.teqgastos.model.EstadoGasto
import com.example.teqgastos.model.EstadoRendicion
import com.example.teqgastos.model.FormaPago
import com.example.teqgastos.model.SyncStatus
import com.example.teqgastos.model.TipoMoneda
import com.example.teqgastos.model.TrasladoTeqRuta
import com.google.gson.annotations.SerializedName

data class HealthResponse(
    @SerializedName("status") val status: String,
    @SerializedName("servicio") val servicio: String? = null,
    @SerializedName("empresa") val empresa: String? = null,
    @SerializedName("version") val version: String? = null,
    @SerializedName("entorno") val entorno: String? = null,
    @SerializedName("timestamp") val timestamp: String? = null,
    @SerializedName("uptimeSegundos") val uptimeSegundos: Long? = null
)

// --- Catálogos ---

data class CentroCostoDto(
    @SerializedName("id") val id: Long,
    @SerializedName("codigo") val codigo: String,
    @SerializedName("nombre") val nombre: String,
    @SerializedName("ciudad") val ciudad: String,
    @SerializedName("presupuestoClp") val presupuestoClp: Double = 0.0
) {
    fun toEntity(): CentroCostoEntity = CentroCostoEntity(
        id = id,
        codigo = codigo,
        nombre = nombre,
        ciudad = ciudad
    )
}

data class CategoriaGastoDto(
    @SerializedName("id") val id: Long,
    @SerializedName("codigo") val codigo: String? = null,
    @SerializedName("nombre") val nombre: String,
    @SerializedName("topeMaximoClp") val topeMaximoClp: Double,
    @SerializedName("requiereComprobante") val requiereComprobante: Boolean = true,
    @SerializedName("icono") val icono: String? = null
) {
    fun toEntity(): CategoriaGastoEntity = CategoriaGastoEntity(
        id = id,
        nombre = nombre,
        topeMaximoClp = topeMaximoClp,
        requiereComprobante = requiereComprobante,
        icono = icono ?: "receipt"
    )
}

data class CentrosCostoResponse(
    @SerializedName("success") val success: Boolean = true,
    @SerializedName("centrosCosto") val centrosCosto: List<CentroCostoDto> = emptyList()
)

data class CategoriasGastoResponse(
    @SerializedName("success") val success: Boolean = true,
    @SerializedName("categorias") val categorias: List<CategoriaGastoDto> = emptyList()
)

data class MonedaCatalogoDto(
    @SerializedName("codigo") val codigo: String,
    @SerializedName("simbolo") val simbolo: String = "$",
    @SerializedName("nombre") val nombre: String = ""
)

data class FormaPagoCatalogoDto(
    @SerializedName("codigo") val codigo: String,
    @SerializedName("nombreCorto") val nombreCorto: String = "",
    @SerializedName("descripcion") val descripcion: String = ""
)

data class RolCatalogoDto(
    @SerializedName("codigo") val codigo: String,
    @SerializedName("nombre") val nombre: String = ""
)

data class AllCatalogosResponse(
    @SerializedName("success") val success: Boolean = true,
    @SerializedName("centrosCosto") val centrosCosto: List<CentroCostoDto> = emptyList(),
    @SerializedName("categorias") val categorias: List<CategoriaGastoDto> = emptyList(),
    @SerializedName("monedas") val monedas: List<MonedaCatalogoDto> = emptyList(),
    @SerializedName("formasPago") val formasPago: List<FormaPagoCatalogoDto> = emptyList(),
    @SerializedName("roles") val roles: List<RolCatalogoDto> = emptyList()
)

// --- Auditoría ---

data class AuditoriaDto(
    @SerializedName("id") val id: Long,
    @SerializedName("rendicionId") val rendicionId: Long,
    @SerializedName("usuarioNombre") val usuarioNombre: String,
    @SerializedName("usuarioRut") val usuarioRut: String,
    @SerializedName("accion") val accion: String,
    @SerializedName("detalle") val detalle: String,
    @SerializedName("fechaHora") val fechaHora: String,
    @SerializedName("timestamp") val timestamp: Long
) {
    fun toEntity(localRendicionId: Long = rendicionId): AuditoriaEntity = AuditoriaEntity(
        id = 0L,
        rendicionId = localRendicionId,
        usuarioNombre = usuarioNombre,
        usuarioRut = usuarioRut,
        accion = accion,
        detalle = detalle,
        fechaHora = fechaHora,
        timestamp = timestamp
    )
}

data class AuditoriaListResponse(
    @SerializedName("success") val success: Boolean = true,
    @SerializedName("auditoria") val auditoria: List<AuditoriaDto> = emptyList()
)

// --- Rendiciones ---

data class RendicionDto(
    @SerializedName("id") val id: Long,
    @SerializedName("titulo") val titulo: String,
    @SerializedName("fechaInicio") val fechaInicio: String,
    @SerializedName("fechaFin") val fechaFin: String,
    @SerializedName("tecnicoNombre") val tecnicoNombre: String,
    @SerializedName("tecnicoRut") val tecnicoRut: String,
    @SerializedName("centroCostoId") val centroCostoId: Long,
    @SerializedName("centroCostoNombre") val centroCostoNombre: String,
    @SerializedName("fondoInicial") val fondoInicial: Double = 0.0,
    @SerializedName("estado") val estado: String = "BORRADOR",
    @SerializedName("firmaSupervisorBase64") val firmaSupervisorBase64: String? = null,
    @SerializedName("observacionJefatura") val observacionJefatura: String? = null,
    @SerializedName("idempotencyKey") val idempotencyKey: String,
    @SerializedName("createdAt") val createdAt: Long = System.currentTimeMillis(),
    @SerializedName("lastModified") val lastModified: Long = System.currentTimeMillis(),
    @SerializedName("totalRendido") val totalRendido: Double = 0.0,
    @SerializedName("gastos") val gastos: List<GastoDto>? = null,
    @SerializedName("auditoria") val auditoria: List<AuditoriaDto>? = null
) {
    fun toEntity(existingLocalId: Long = 0L): RendicionEntity {
        val parsedEstado = try {
            EstadoRendicion.valueOf(estado.uppercase())
        } catch (_: Exception) {
            EstadoRendicion.BORRADOR
        }
        return RendicionEntity(
            id = existingLocalId,
            titulo = titulo,
            fechaInicio = fechaInicio,
            fechaFin = fechaFin,
            tecnicoNombre = tecnicoNombre,
            tecnicoRut = tecnicoRut,
            centroCostoId = centroCostoId,
            centroCostoNombre = centroCostoNombre,
            fondoInicial = fondoInicial,
            estado = parsedEstado,
            createdAt = createdAt,
            syncStatus = SyncStatus.SYNCED,
            idempotencyKey = idempotencyKey,
            lastModified = lastModified
        )
    }
}

data class RendicionesListResponse(
    @SerializedName("success") val success: Boolean = false,
    @SerializedName("total") val total: Int = -1,
    @SerializedName("rendiciones") val rendiciones: List<RendicionDto> = emptyList()
)

data class RendicionSingleResponse(
    @SerializedName("success") val success: Boolean = true,
    @SerializedName("mensaje") val mensaje: String? = null,
    @SerializedName("rendicion") val rendicion: RendicionDto? = null
)

data class SyncRendicionRequest(
    @SerializedName("titulo") val titulo: String,
    @SerializedName("fechaInicio") val fechaInicio: String,
    @SerializedName("fechaFin") val fechaFin: String,
    @SerializedName("tecnicoNombre") val tecnicoNombre: String,
    @SerializedName("tecnicoRut") val tecnicoRut: String,
    @SerializedName("centroCostoId") val centroCostoId: Long,
    @SerializedName("centroCostoNombre") val centroCostoNombre: String,
    @SerializedName("fondoInicial") val fondoInicial: Double,
    @SerializedName("estado") val estado: String,
    @SerializedName("idempotencyKey") val idempotencyKey: String
)

fun RendicionEntity.toSyncRequest(): SyncRendicionRequest = SyncRendicionRequest(
    titulo = titulo,
    fechaInicio = fechaInicio,
    fechaFin = fechaFin,
    tecnicoNombre = tecnicoNombre,
    tecnicoRut = tecnicoRut,
    centroCostoId = centroCostoId,
    centroCostoNombre = centroCostoNombre,
    fondoInicial = fondoInicial,
    estado = estado.name,
    idempotencyKey = idempotencyKey
)

data class UpdateEstadoRendicionRequest(
    @SerializedName("nuevoEstado") val nuevoEstado: String,
    @SerializedName("firmaSupervisorBase64") val firmaSupervisorBase64: String? = null,
    @SerializedName("observacion") val observacion: String? = null
)

// --- Gastos ---

data class GastoDto(
    @SerializedName("id") val id: Long,
    @SerializedName("rendicionId") val rendicionId: Long,
    @SerializedName("categoriaId") val categoriaId: Long,
    @SerializedName("categoriaNombre") val categoriaNombre: String,
    @SerializedName("fechaGasto") val fechaGasto: String,
    @SerializedName("rutProveedor") val rutProveedor: String,
    @SerializedName("nombreProveedor") val nombreProveedor: String,
    @SerializedName("nroComprobante") val nroComprobante: String,
    @SerializedName("montoClp") val montoClp: Double,
    @SerializedName("tipoMoneda") val tipoMoneda: String = "CLP",
    @SerializedName("montoOriginal") val montoOriginal: Double = montoClp,
    @SerializedName("tasaConversion") val tasaConversion: Double = 1.0,
    @SerializedName("formaPago") val formaPago: String = "REEMBOLSO_PROPIO",
    @SerializedName("estado") val estado: String = "REGISTRADO",
    @SerializedName("fotoComprobanteUri") val fotoComprobanteUri: String? = null,
    @SerializedName("fotoComprobanteUrl") val fotoComprobanteUrl: String? = null,
    @SerializedName("justificacionTope") val justificacionTope: String? = null,
    @SerializedName("observacionSupervisor") val observacionSupervisor: String? = null,
    @SerializedName("origenTeqRuta") val origenTeqRuta: Boolean = false,
    @SerializedName("esFacturaAfecta") val esFacturaAfecta: Boolean = false,
    @SerializedName("montoNetoClp") val montoNetoClp: Double = montoClp,
    @SerializedName("montoIvaClp") val montoIvaClp: Double = 0.0,
    @SerializedName("idempotencyKey") val idempotencyKey: String,
    @SerializedName("createdAt") val createdAt: Long = System.currentTimeMillis(),
    @SerializedName("lastModified") val lastModified: Long = System.currentTimeMillis()
) {
    fun toEntity(localRendicionId: Long, existingLocalId: Long = 0L): GastoEntity {
        val parsedMoneda = try {
            TipoMoneda.valueOf(tipoMoneda.uppercase())
        } catch (_: Exception) {
            TipoMoneda.CLP
        }
        val parsedFormaPago = when (formaPago.uppercase()) {
            "FONDO_POR_RENDIR" -> FormaPago.FONDO_POR_RENDIR
            "TARJETA_CORPORATIVA", "TARJETA_EMPRESA" -> FormaPago.TARJETA_CORPORATIVA
            else -> FormaPago.REEMBOLSO_PROPIO
        }
        val parsedEstado = when (estado.uppercase()) {
            "APROBADO" -> EstadoGasto.APROBADO
            "OBSERVADO" -> EstadoGasto.OBSERVADO
            "RECHAZADO" -> EstadoGasto.RECHAZADO
            else -> EstadoGasto.REGISTRADO
        }

        return GastoEntity(
            id = existingLocalId,
            rendicionId = localRendicionId,
            categoriaId = categoriaId,
            categoriaNombre = categoriaNombre,
            moneda = parsedMoneda,
            montoOriginal = montoOriginal,
            montoClp = montoClp,
            tipoCambio = tasaConversion,
            formaPago = parsedFormaPago,
            rutProveedor = rutProveedor,
            nombreProveedor = nombreProveedor,
            nroComprobante = nroComprobante,
            fechaGasto = fechaGasto,
            fotoComprobanteUri = fotoComprobanteUrl ?: fotoComprobanteUri,
            justificacionTope = justificacionTope,
            estadoGasto = parsedEstado,
            observacionSupervisor = observacionSupervisor,
            origenTeqRuta = origenTeqRuta,
            isSynced = true,
            createdAt = createdAt,
            syncStatus = SyncStatus.SYNCED,
            idempotencyKey = idempotencyKey,
            lastModified = lastModified
        )
    }
}

data class GastosListResponse(
    @SerializedName("success") val success: Boolean = false,
    @SerializedName("total") val total: Int? = null,
    @SerializedName("gastos") val gastos: List<GastoDto> = emptyList()
)

data class GastoSingleResponse(
    @SerializedName("success") val success: Boolean = true,
    @SerializedName("mensaje") val mensaje: String? = null,
    @SerializedName("topeAlerta") val topeAlerta: String? = null,
    @SerializedName("gasto") val gasto: GastoDto? = null
)

data class DeleteGastoResponse(
    @SerializedName("success") val success: Boolean = true,
    @SerializedName("deleted") val deleted: Boolean = false,
    @SerializedName("message") val message: String? = null
)

data class UploadComprobanteResponse(
    @SerializedName("success") val success: Boolean = true,
    @SerializedName("filename") val filename: String? = null,
    @SerializedName("url") val url: String? = null
)

data class SyncGastoRequest(
    @SerializedName("rendicionId") val rendicionId: Long,
    @SerializedName("rendicionIdempotencyKey") val rendicionIdempotencyKey: String?,
    @SerializedName("categoriaId") val categoriaId: Long,
    @SerializedName("categoriaNombre") val categoriaNombre: String,
    @SerializedName("fechaGasto") val fechaGasto: String,
    @SerializedName("rutProveedor") val rutProveedor: String,
    @SerializedName("nombreProveedor") val nombreProveedor: String,
    @SerializedName("nroComprobante") val nroComprobante: String,
    @SerializedName("montoClp") val montoClp: Double,
    @SerializedName("tipoMoneda") val tipoMoneda: String,
    @SerializedName("montoOriginal") val montoOriginal: Double,
    @SerializedName("tasaConversion") val tasaConversion: Double,
    @SerializedName("formaPago") val formaPago: String,
    @SerializedName("estado") val estado: String,
    @SerializedName("fotoComprobanteUri") val fotoComprobanteUri: String? = null,
    @SerializedName("fotoComprobanteUrl") val fotoComprobanteUrl: String? = null,
    @SerializedName("justificacionTope") val justificacionTope: String? = null,
    @SerializedName("observacionSupervisor") val observacionSupervisor: String? = null,
    @SerializedName("origenTeqRuta") val origenTeqRuta: Boolean = false,
    @SerializedName("esFacturaAfecta") val esFacturaAfecta: Boolean = true,
    @SerializedName("idempotencyKey") val idempotencyKey: String
)

fun GastoEntity.toSyncRequest(
    rendicionIdempotencyKey: String?,
    uploadedComprobanteUrl: String? = null
): SyncGastoRequest = SyncGastoRequest(
    rendicionId = rendicionId,
    rendicionIdempotencyKey = rendicionIdempotencyKey,
    categoriaId = categoriaId,
    categoriaNombre = categoriaNombre,
    fechaGasto = fechaGasto,
    rutProveedor = rutProveedor,
    nombreProveedor = nombreProveedor,
    nroComprobante = nroComprobante,
    montoClp = montoClp,
    tipoMoneda = moneda.name,
    montoOriginal = montoOriginal,
    tasaConversion = tipoCambio,
    formaPago = formaPago.name,
    estado = estadoGasto.name,
    fotoComprobanteUri = fotoComprobanteUri,
    fotoComprobanteUrl = uploadedComprobanteUrl ?: fotoComprobanteUri?.takeIf { it.startsWith("http") },
    justificacionTope = justificacionTope,
    observacionSupervisor = observacionSupervisor,
    origenTeqRuta = origenTeqRuta,
    esFacturaAfecta = nroComprobante.uppercase().startsWith("FAC"),
    idempotencyKey = idempotencyKey
)

data class UpdateEstadoGastoRequest(
    @SerializedName("nuevoEstado") val nuevoEstado: String,
    @SerializedName("observacionSupervisor") val observacionSupervisor: String? = null
)

// --- TeqRuta GPS ---

data class CoordenadaGpsDto(
    @SerializedName("lat") val lat: Double,
    @SerializedName("lng") val lng: Double,
    @SerializedName("etiqueta") val etiqueta: String? = null
)

data class TrasladoTeqRutaDto(
    @SerializedName("id") val id: String,
    @SerializedName("tramo") val tramo: String,
    @SerializedName("kilometros") val kilometros: Double,
    @SerializedName("peajesClp") val peajesClp: Double,
    @SerializedName("combustibleClp") val combustibleClp: Double,
    @SerializedName("fecha") val fecha: String,
    @SerializedName("origenNombre") val origenNombre: String,
    @SerializedName("origenLat") val origenLat: Double,
    @SerializedName("origenLng") val origenLng: Double,
    @SerializedName("destinoNombre") val destinoNombre: String,
    @SerializedName("destinoLat") val destinoLat: Double,
    @SerializedName("destinoLng") val destinoLng: Double,
    @SerializedName("puntosRuta") val puntosRuta: List<CoordenadaGpsDto> = emptyList(),
    @SerializedName("peajesDetalle") val peajesDetalle: List<String> = emptyList(),
    @SerializedName("tiempoEstimado") val tiempoEstimado: String = "1h 45m"
) {
    fun toDomain(): TrasladoTeqRuta = TrasladoTeqRuta(
        id = id,
        tramo = tramo,
        kilometros = kilometros,
        peajesClp = peajesClp,
        combustibleClp = combustibleClp,
        fecha = fecha,
        origenNombre = origenNombre,
        origenLat = origenLat,
        origenLng = origenLng,
        destinoNombre = destinoNombre,
        destinoLat = destinoLat,
        destinoLng = destinoLng,
        puntosRuta = puntosRuta.map { CoordenadaGps(it.lat, it.lng, it.etiqueta) },
        peajesDetalle = peajesDetalle,
        tiempoEstimado = tiempoEstimado
    )
}

data class TramosTeqRutaResponse(
    @SerializedName("success") val success: Boolean = true,
    @SerializedName("tramos") val tramos: List<TrasladoTeqRutaDto> = emptyList()
)

data class ConductorFlotaDto(
    @SerializedName("id") val id: String,
    @SerializedName("nombre") val nombre: String,
    @SerializedName("rut") val rut: String,
    @SerializedName("vehiculo") val vehiculo: String,
    @SerializedName("patente") val patente: String,
    @SerializedName("tramoId") val tramoId: String,
    @SerializedName("estado") val estado: String,
    @SerializedName("lat") val lat: Double,
    @SerializedName("lng") val lng: Double,
    @SerializedName("velocidadKmh") val velocidadKmh: Double,
    @SerializedName("progreso") val progreso: Double,
    @SerializedName("especialidad") val especialidad: String,
    @SerializedName("ultimaActualizacion") val ultimaActualizacion: Long
) {
    fun toDomain(): ConductorFlota {
        val parsedStatus = try {
            DriverTrackingStatus.valueOf(estado.uppercase())
        } catch (_: Exception) {
            DriverTrackingStatus.EN_RUTA
        }
        return ConductorFlota(
            id = id,
            nombre = nombre,
            rut = rut,
            vehiculo = vehiculo,
            patente = patente,
            tramoId = tramoId,
            status = parsedStatus,
            velocidadPromedioKmh = velocidadKmh.toInt().coerceAtLeast(0),
            progresoInicial = progreso.toFloat().coerceIn(0f, 1f),
            especialidad = especialidad
        )
    }
}

data class ConductoresFlotaResponse(
    @SerializedName("success") val success: Boolean = true,
    @SerializedName("conductores") val conductores: List<ConductorFlotaDto> = emptyList()
)

data class UpdateUbicacionConductorRequest(
    @SerializedName("lat") val lat: Double,
    @SerializedName("lng") val lng: Double,
    @SerializedName("velocidadKmh") val velocidadKmh: Double,
    @SerializedName("progreso") val progreso: Double,
    @SerializedName("estado") val estado: String
)

// --- Finanzas / ERP ---

data class FinanzasResumenDto(
    @SerializedName("cantidadRendicionesTotales") val cantidadRendicionesTotales: Int = 0,
    @SerializedName("cantidadPendientesPago") val cantidadPendientesPago: Int = 0,
    @SerializedName("cantidadReembolsadas") val cantidadReembolsadas: Int = 0,
    @SerializedName("totalRendidoGlobalClp") val totalRendidoGlobalClp: Double = 0.0,
    @SerializedName("totalPorPagarClp") val totalPorPagarClp: Double = 0.0,
    @SerializedName("totalReembolsadoClp") val totalReembolsadoClp: Double = 0.0,
    @SerializedName("totalIvaRecuperableClp") val totalIvaRecuperableClp: Double = 0.0
)

data class FinanzasResumenResponse(
    @SerializedName("success") val success: Boolean = true,
    @SerializedName("resumen") val resumen: FinanzasResumenDto? = null
)
