package com.example.teqgastos.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.teqgastos.data.local.dao.AuditoriaDao
import com.example.teqgastos.data.local.dao.BandejaDao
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
    version = 5,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun bandejaDao(): BandejaDao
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

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Purga registros locales sembrados por el antiguo mockdata;
                // a partir de v5 solo se muestran registros reales sincronizados con MySQL.
                db.execSQL("DELETE FROM gastos")
                db.execSQL("DELETE FROM auditoria")
                db.execSQL("DELETE FROM rendiciones")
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
                    .addMigrations(MIGRATION_3_4, MIGRATION_4_5)
                    .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                    .fallbackToDestructiveMigration(true)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
