package com.example.teqgastos.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.teqgastos.data.local.dao.AuditoriaDao
import com.example.teqgastos.data.local.dao.CatalogDao
import com.example.teqgastos.data.local.dao.GastoDao
import com.example.teqgastos.data.local.dao.RendicionDao
import com.example.teqgastos.data.local.dao.UsuarioDao
import com.example.teqgastos.data.local.entity.AuditoriaEntity
import com.example.teqgastos.data.local.entity.CategoriaGastoEntity
import com.example.teqgastos.data.local.entity.CentroCostoEntity
import com.example.teqgastos.data.local.entity.GastoEntity
import com.example.teqgastos.data.local.entity.RendicionEntity
import com.example.teqgastos.data.local.entity.UsuarioEntity

@Database(
    entities = [
        RendicionEntity::class,
        GastoEntity::class,
        CategoriaGastoEntity::class,
        CentroCostoEntity::class,
        AuditoriaEntity::class,
        UsuarioEntity::class
    ],
    version = 4,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun rendicionDao(): RendicionDao
    abstract fun gastoDao(): GastoDao
    abstract fun catalogDao(): CatalogDao
    abstract fun auditoriaDao(): AuditoriaDao
    abstract fun usuarioDao(): UsuarioDao

    companion object {
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `usuarios` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `rut` TEXT NOT NULL,
                        `rutNormalizado` TEXT NOT NULL,
                        `nombre` TEXT NOT NULL,
                        `email` TEXT NOT NULL,
                        `passwordHash` TEXT NOT NULL,
                        `rol` TEXT NOT NULL,
                        `isSyncedWithBackend` INTEGER NOT NULL DEFAULT 0,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_usuarios_rutNormalizado` ON `usuarios` (`rutNormalizado`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_usuarios_email` ON `usuarios` (`email`)"
                )
            }
        }

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "teqgastos_database"
                )
                    .addMigrations(MIGRATION_3_4)
                    .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                    .fallbackToDestructiveMigration(true)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
