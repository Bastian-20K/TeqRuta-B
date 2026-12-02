package com.example.teqruta_b.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.teqruta_b.data.local.entity.EstadoViajeLocal
import com.example.teqruta_b.data.local.entity.ViajeEntity
import kotlinx.coroutines.flow.Flow

@Dao
abstract class ViajeDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    protected abstract suspend fun insertar(viaje: ViajeEntity)

    suspend fun insertarActivo(viaje: ViajeEntity) {
        require(viaje.estado == EstadoViajeLocal.EN_CURSO && viaje.indicadorActivo == 1)
        insertar(viaje)
    }

    @Query("SELECT * FROM viajes WHERE indicadorActivo = 1 LIMIT 1")
    abstract fun observarActivo(): Flow<ViajeEntity?>

    @Query("SELECT * FROM viajes WHERE indicadorActivo = 1 LIMIT 1")
    abstract suspend fun obtenerActivo(): ViajeEntity?

    @Query("SELECT * FROM viajes WHERE id = :id")
    abstract suspend fun obtener(id: String): ViajeEntity?

    @Query("SELECT * FROM viajes WHERE id = :id")
    abstract fun observar(id: String): Flow<ViajeEntity?>

    @Query("SELECT * FROM viajes WHERE estado = 'FINALIZADO' ORDER BY finUtc DESC, id ASC")
    abstract fun observarHistorial(): Flow<List<ViajeEntity>>

    @Query("SELECT * FROM viajes WHERE sincronizacion = 'PENDIENTE' ORDER BY modificadoUtc, id")
    abstract fun observarPendientes(): Flow<List<ViajeEntity>>

    @Query("""
        UPDATE viajes
        SET odometroFin = :odometroFin, distancia = :distancia, peajes = :peajes,
            costoProvisional = :costo, finUtc = :ahora, modificadoUtc = :ahora,
            estado = 'FINALIZADO', indicadorActivo = NULL,
            sincronizacion = 'PENDIENTE', revisionLocal = revisionLocal + 1
        WHERE id = :id AND estado = 'EN_CURSO' AND indicadorActivo = 1
    """)
    abstract suspend fun finalizar(id: String, odometroFin: Int, distancia: Int, peajes: Int?, costo: Int, ahora: Long): Int

    @Query("""
        UPDATE viajes
        SET origen = :origen, destino = :destino, peajes = :peajes,
            costoProvisional = :costo, modificadoUtc = :ahora,
            sincronizacion = 'PENDIENTE', revisionLocal = revisionLocal + 1
        WHERE id = :id AND estado = 'FINALIZADO'
    """)
    abstract suspend fun editar(id: String, origen: String, destino: String, peajes: Int?, costo: Int, ahora: Long): Int
}
