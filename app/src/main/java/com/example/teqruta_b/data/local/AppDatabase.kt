package com.example.teqruta_b.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.teqruta_b.data.local.dao.ViajeDao
import com.example.teqruta_b.data.local.dao.BoletaDao
import com.example.teqruta_b.data.local.entity.BoletaEntity
import com.example.teqruta_b.data.local.entity.ViajeEntity

@Database(entities = [ViajeEntity::class, BoletaEntity::class], version = 3, exportSchema = true)
abstract class AppDatabase : RoomDatabase() {
    abstract fun viajes(): ViajeDao
    abstract fun boletas(): BoletaDao

    companion object {
        val MIGRACION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE viajes ADD COLUMN propietario TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE viajes ADD COLUMN versionServidor INTEGER")
                db.execSQL("ALTER TABLE viajes ADD COLUMN errorSincronizacion TEXT")
                db.execSQL("ALTER TABLE viajes ADD COLUMN codigoErrorSync INTEGER")
                db.execSQL("DROP INDEX index_viajes_indicadorActivo")
                db.execSQL(
                    "CREATE UNIQUE INDEX index_viajes_propietario_indicadorActivo ON viajes (propietario, indicadorActivo)"
                )
            }
        }

        val MIGRACION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS boletas (
                        viajeId TEXT NOT NULL PRIMARY KEY,
                        propietario TEXT NOT NULL,
                        rutaLocal TEXT NOT NULL,
                        tipoContenido TEXT NOT NULL,
                        tamanoBytes INTEGER NOT NULL,
                        ancho INTEGER NOT NULL,
                        alto INTEGER NOT NULL,
                        revisionLocal INTEGER NOT NULL,
                        sincronizacion TEXT NOT NULL,
                        errorSincronizacion TEXT,
                        codigoErrorSync INTEGER,
                        modificadoUtc INTEGER NOT NULL,
                        FOREIGN KEY(viajeId) REFERENCES viajes(id) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS index_boletas_propietario ON boletas (propietario)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_boletas_viajeId ON boletas (viajeId)")
            }
        }

        @Volatile
        private var instancia: AppDatabase? = null

        fun obtener(context: Context): AppDatabase = instancia ?: synchronized(this) {
            instancia ?: Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "teqruta.db"
            ).addMigrations(MIGRACION_1_2, MIGRACION_2_3).build().also { instancia = it }
        }
    }
}
