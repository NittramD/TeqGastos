package com.example.teqgastos.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.teqgastos.model.UserRole

@Entity(
    tableName = "usuarios",
    indices = [
        Index(value = ["rutNormalizado"], unique = true),
        Index(value = ["email"])
    ]
)
data class UsuarioEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val rut: String,
    val rutNormalizado: String,
    val nombre: String,
    val email: String,
    val passwordHash: String,
    val rol: UserRole,
    val isSyncedWithBackend: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)
