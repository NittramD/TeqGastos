package com.example.teqgastos.data.repository

import androidx.room.withTransaction
import com.example.teqgastos.data.local.AppDatabase
import com.example.teqgastos.data.local.dao.FilaBandeja
import com.example.teqgastos.data.security.PasswordHasher
import com.example.teqgastos.model.EstadoRendicion
import com.example.teqgastos.model.UserRole
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

enum class OrdenBandeja(val etiqueta: String) {
    FECHA_DESC("Más recientes"), FECHA_ASC("Más antiguas"),
    TITULO("Título A–Z"), FONDO_DESC("Mayor fondo"), FONDO_ASC("Menor fondo")
}

data class PaginaLista<T>(val filas: List<T>, val total: Int, val indice: Int) {
    val ultima: Int get() = ultimoIndice(total)

    companion object {
        const val TAMANO = 10
        fun ultimoIndice(total: Int) = (total - 1).coerceAtLeast(0) / TAMANO

        fun <T> deLista(lista: List<T>, indice: Int): PaginaLista<T> {
            val actual = indice.coerceIn(0, ultimoIndice(lista.size))
            val inicio = actual * TAMANO
            return PaginaLista(lista.subList(inicio, minOf(inicio + TAMANO, lista.size)), lista.size, actual)
        }
    }
}

class BandejaRendiciones(private val db: AppDatabase, val rol: UserRole) {
    val estados = when (rol) {
        UserRole.TECNICO -> EstadoRendicion.entries
        UserRole.SUPERVISOR -> listOf(EstadoRendicion.ENVIADA, EstadoRendicion.OBSERVADA)
        UserRole.FINANZAS -> listOf(
            EstadoRendicion.APROBADA_JEFATURA, EstadoRendicion.APROBADA_FINANZAS, EstadoRendicion.REEMBOLSADA
        )
    }

    private fun rutTecnico(rut: String) = if (rol == UserRole.TECNICO) PasswordHasher.normalizeRutKey(rut) else null

    fun totales(rut: String) = db.bandejaDao().totales(rol.name, estados, rutTecnico(rut)).distinctUntilChanged()

    fun pagina(
        rut: String, texto: String, estado: EstadoRendicion?, orden: OrdenBandeja, indice: Int
    ): Flow<PaginaLista<FilaBandeja>> {
        val permitidos = if (estado == null) estados else estados.filter { it == estado }
        val tecnico = rutTecnico(rut)
        val patron = patronBusqueda(texto)
        val dao = db.bandejaDao()
        return db.invalidationTracker.createFlow("rendiciones", "gastos").map {
            db.withTransaction {
                val total = dao.contar(permitidos, tecnico, patron)
                val actual = indice.coerceIn(0, PaginaLista.ultimoIndice(total))
                val filas = dao.filas(rol.name, permitidos, tecnico, patron, orden.name,
                    PaginaLista.TAMANO, actual * PaginaLista.TAMANO)
                PaginaLista(filas, total, actual)
            }
        }.distinctUntilChanged()
    }
}

// SQLite GLOB respeta mayúsculas. Los grupos cubren el alfabeto español y escapan comodines literales.
private fun patronBusqueda(texto: String): String {
    if (texto.isBlank()) return ""
    return buildString {
        append('*')
        for (c in texto.trim()) {
            when (c.lowercaseChar()) {
                'a', 'á' -> append("[aAáÁ]")
                'e', 'é' -> append("[eEéÉ]")
                'i', 'í' -> append("[iIíÍ]")
                'o', 'ó' -> append("[oOóÓ]")
                'u', 'ú', 'ü' -> append("[uUúÚüÜ]")
                '*', '?', '[' -> append("[$c]")
                else -> if (c.isLetter()) append("[${c.lowercaseChar()}${c.uppercaseChar()}]") else append(c)
            }
        }
        append('*')
    }
}
