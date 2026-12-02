package com.example.teqruta_b.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.teqruta_b.data.local.dao.ViajeDao
import com.example.teqruta_b.data.local.entity.ViajeEntity

@Database(entities = [ViajeEntity::class], version = 1, exportSchema = true)
abstract class AppDatabase : RoomDatabase() {
    abstract fun viajes(): ViajeDao

    companion object {
        @Volatile
        private var instancia: AppDatabase? = null

        fun obtener(context: Context): AppDatabase = instancia ?: synchronized(this) {
            instancia ?: Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "teqruta.db"
            ).build().also { instancia = it }
        }
    }
}
