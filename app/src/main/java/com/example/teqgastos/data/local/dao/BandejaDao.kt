package com.example.teqgastos.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import com.example.teqgastos.model.EstadoRendicion
import com.example.teqgastos.model.SyncStatus
import kotlinx.coroutines.flow.Flow

data class FilaBandeja(
    val id: Long,
    val titulo: String,
    val tecnicoNombre: String,
    val tecnicoRut: String,
    val centroCostoNombre: String,
    val fechaInicio: String,
    val fechaFin: String,
    val estado: EstadoRendicion,
    val syncStatus: SyncStatus,
    val monto: Double
)

data class TotalEstado(val estado: EstadoRendicion, val cantidad: Int, val monto: Double)

private const val AMBITO = """ FROM rendiciones AS r
    WHERE r.estado IN (:estados)
      AND (:rut IS NULL OR UPPER(REPLACE(REPLACE(TRIM(r.tecnicoRut), '.', ''), '-', '')) = :rut) """

private const val BUSQUEDA = """ AND (:patron = '' OR r.titulo GLOB :patron
    OR r.centroCostoNombre GLOB :patron OR r.tecnicoNombre GLOB :patron OR r.tecnicoRut GLOB :patron) """

private const val MONTO = """CASE :rol
    WHEN 'TECNICO' THEN r.fondoInicial
    WHEN 'SUPERVISOR' THEN (SELECT TOTAL(g.montoClp) FROM gastos AS g
        WHERE g.rendicionId = r.id AND g.syncStatus != 'PENDING_DELETE')
    ELSE (SELECT TOTAL(g.montoClp) FROM gastos AS g WHERE g.rendicionId = r.id
        AND g.syncStatus != 'PENDING_DELETE' AND g.formaPago = 'REEMBOLSO_PROPIO') END"""

@Dao
interface BandejaDao {
    @Query("SELECT r.estado, COUNT(*) AS cantidad, SUM(" + MONTO + ") AS monto" + AMBITO + " GROUP BY r.estado")
    fun totales(rol: String, estados: List<EstadoRendicion>, rut: String?): Flow<List<TotalEstado>>

    @Query("SELECT COUNT(*)" + AMBITO + BUSQUEDA)
    suspend fun contar(estados: List<EstadoRendicion>, rut: String?, patron: String): Int

    @Query("""SELECT r.id, r.titulo, r.tecnicoNombre, r.tecnicoRut, r.centroCostoNombre,
        r.fechaInicio, r.fechaFin, r.estado, r.syncStatus, """ + MONTO + " AS monto" + AMBITO + BUSQUEDA + """
        ORDER BY
            CASE WHEN :orden = 'FECHA_DESC' THEN r.fechaInicio END DESC,
            CASE WHEN :orden = 'FECHA_ASC' THEN r.fechaInicio END ASC,
            CASE WHEN :orden = 'FONDO_DESC' THEN r.fondoInicial END DESC,
            CASE WHEN :orden = 'FONDO_ASC' THEN r.fondoInicial END ASC,
            CASE WHEN :orden = 'TITULO' THEN r.titulo END COLLATE LOCALIZED ASC,
            r.createdAt DESC, r.id DESC
        LIMIT :limite OFFSET :inicio""")
    suspend fun filas(
        rol: String, estados: List<EstadoRendicion>, rut: String?, patron: String,
        orden: String, limite: Int, inicio: Int
    ): List<FilaBandeja>
}
