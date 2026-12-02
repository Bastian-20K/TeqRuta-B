package com.example.teqruta_b.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.teqruta_b.data.local.entity.BoletaEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BoletaDao {
    @Query("SELECT * FROM boletas WHERE propietario = :propietario AND viajeId = :viajeId")
    fun observar(viajeId: String, propietario: String): Flow<BoletaEntity?>

    @Query("SELECT * FROM boletas WHERE propietario = :propietario AND viajeId = :viajeId")
    suspend fun obtener(viajeId: String, propietario: String): BoletaEntity?

    @Query("SELECT * FROM boletas WHERE propietario = :propietario AND sincronizacion = 'PENDIENTE' ORDER BY modificadoUtc, viajeId")
    suspend fun pendientes(propietario: String): List<BoletaEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun guardar(boleta: BoletaEntity)

    @Query("""
        UPDATE boletas SET sincronizacion = 'SINCRONIZADO', errorSincronizacion = NULL,
            codigoErrorSync = NULL
        WHERE propietario = :propietario AND viajeId = :viajeId
            AND revisionLocal = :revision AND sincronizacion = 'PENDIENTE'
    """)
    suspend fun confirmar(propietario: String, viajeId: String, revision: Long): Int

    @Query("""
        UPDATE boletas SET errorSincronizacion = :motivo, codigoErrorSync = :codigo,
            sincronizacion = CASE WHEN :permanente THEN 'ERROR' ELSE 'PENDIENTE' END
        WHERE propietario = :propietario AND viajeId = :viajeId
            AND revisionLocal = :revision AND sincronizacion = 'PENDIENTE'
    """)
    suspend fun registrarError(
        propietario: String, viajeId: String, revision: Long, motivo: String,
        permanente: Boolean, codigo: Int? = null
    ): Int
}
