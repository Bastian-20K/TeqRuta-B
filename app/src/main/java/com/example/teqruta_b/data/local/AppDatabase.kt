package com.example.teqruta_b.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.teqruta_b.data.local.dao.ViajeDao
import com.example.teqruta_b.data.local.entity.ViajeEntity

@Database(entities = [ViajeEntity::class], version = 2, exportSchema = true)
abstract class AppDatabase : RoomDatabase() {
    abstract fun viajes(): ViajeDao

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

        @Volatile
        private var instancia: AppDatabase? = null

        fun obtener(context: Context): AppDatabase = instancia ?: synchronized(this) {
            instancia ?: Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "teqruta.db"
            ).addMigrations(MIGRACION_1_2).build().also { instancia = it }
        }
    }
}
