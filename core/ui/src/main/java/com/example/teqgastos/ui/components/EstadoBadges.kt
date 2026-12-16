package com.example.teqgastos.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.example.teqgastos.model.EstadoGasto
import com.example.teqgastos.model.EstadoRendicion
import com.example.teqgastos.model.SyncStatus
import com.example.teqgastos.ui.theme.*

private enum class EstadoVisual(val fondo: Color, val tinta: Color, val icono: ImageVector) {
    BORRADOR(TeqNeutral, TeqInk, Icons.Default.Edit),
    EN_CURSO(TeqPrimary, TeqPaper, Icons.Default.Schedule),
    ATENCION(TeqSand, TeqInk, Icons.Default.Warning),
    APROBADO(TeqLimeSoft, TeqPrimary, Icons.Default.CheckCircle),
    PAGADO(TeqPrimary, TeqPaper, Icons.Default.Payments),
    ERROR(TeqErrorContainer, TeqError, Icons.Default.Error)
}

@Composable
private fun EtiquetaEstado(texto: String, estilo: EstadoVisual, modifier: Modifier) {
    Surface(modifier = modifier, color = estilo.fondo, contentColor = estilo.tinta, shape = RoundedCornerShape(50)) {
        Row(
            Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(estilo.icono, null, Modifier.size(14.dp))
            Text(texto, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
fun EstadoRendicionBadge(estado: EstadoRendicion, modifier: Modifier = Modifier) {
    val estilo = when (estado) {
        EstadoRendicion.BORRADOR -> EstadoVisual.BORRADOR
        EstadoRendicion.ENVIADA -> EstadoVisual.EN_CURSO
        EstadoRendicion.OBSERVADA -> EstadoVisual.ATENCION
        EstadoRendicion.APROBADA_JEFATURA, EstadoRendicion.APROBADA_FINANZAS -> EstadoVisual.APROBADO
        EstadoRendicion.REEMBOLSADA -> EstadoVisual.PAGADO
        EstadoRendicion.RECHAZADA -> EstadoVisual.ERROR
    }
    EtiquetaEstado(estado.label, estilo, modifier)
}

@Composable
fun EstadoGastoBadge(estado: EstadoGasto, modifier: Modifier = Modifier) {
    val estilo = when (estado) {
        EstadoGasto.REGISTRADO -> EstadoVisual.BORRADOR
        EstadoGasto.APROBADO -> EstadoVisual.APROBADO
        EstadoGasto.OBSERVADO -> EstadoVisual.ATENCION
        EstadoGasto.RECHAZADO -> EstadoVisual.ERROR
    }
    EtiquetaEstado(estado.label, estilo, modifier)
}

@Composable
fun SyncStatusBadge(status: SyncStatus, modifier: Modifier = Modifier) {
    val (texto, estilo) = when (status) {
        SyncStatus.SYNCED -> "Sincronizado" to EstadoVisual.APROBADO
        SyncStatus.PENDING_INSERT -> "Por enviar" to EstadoVisual.EN_CURSO
        SyncStatus.PENDING_UPDATE -> "Por actualizar" to EstadoVisual.EN_CURSO
        SyncStatus.PENDING_DELETE -> "Por eliminar" to EstadoVisual.ATENCION
        SyncStatus.FAILED -> "Error al sincronizar" to EstadoVisual.ERROR
    }
    EtiquetaEstado(texto, estilo, modifier)
}
