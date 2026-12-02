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

    @Query("SELECT * FROM viajes WHERE propietario = :propietario AND indicadorActivo = 1 LIMIT 1")
    abstract fun observarActivo(propietario: String): Flow<ViajeEntity?>

    @Query("SELECT * FROM viajes WHERE propietario = :propietario AND indicadorActivo = 1 LIMIT 1")
    abstract suspend fun obtenerActivo(propietario: String): ViajeEntity?

    @Query("SELECT * FROM viajes WHERE propietario = :propietario AND id = :id")
    abstract suspend fun obtener(id: String, propietario: String): ViajeEntity?

    @Query("SELECT * FROM viajes WHERE propietario = :propietario AND id = :id")
    abstract fun observar(id: String, propietario: String): Flow<ViajeEntity?>

    @Query("SELECT * FROM viajes WHERE propietario = :propietario AND estado = 'FINALIZADO' ORDER BY finUtc DESC, id ASC")
    abstract fun observarHistorial(propietario: String): Flow<List<ViajeEntity>>

    @Query("SELECT * FROM viajes WHERE propietario = :propietario AND sincronizacion = 'PENDIENTE' ORDER BY indicadorActivo IS NOT NULL, inicioUtc, id")
    abstract fun observarPendientes(propietario: String): Flow<List<ViajeEntity>>

    @Query("""
        UPDATE viajes
        SET odometroFin = :odometroFin, distancia = :distancia, peajes = :peajes,
            costoProvisional = :costo, finUtc = :ahora, modificadoUtc = :ahora,
            estado = 'FINALIZADO', indicadorActivo = NULL,
            sincronizacion = CASE WHEN codigoErrorSync = 409 THEN 'ERROR' ELSE 'PENDIENTE' END,
            errorSincronizacion = CASE WHEN codigoErrorSync = 409 THEN errorSincronizacion ELSE NULL END,
            codigoErrorSync = CASE WHEN codigoErrorSync = 409 THEN codigoErrorSync ELSE NULL END,
            revisionLocal = revisionLocal + 1
        WHERE propietario = :propietario AND id = :id AND estado = 'EN_CURSO' AND indicadorActivo = 1
    """)
    abstract suspend fun finalizar(id: String, odometroFin: Int, distancia: Int, peajes: Int?, costo: Int, ahora: Long, propietario: String): Int

    @Query("""
        UPDATE viajes
        SET origen = :origen, destino = :destino, peajes = :peajes,
            costoProvisional = :costo, modificadoUtc = :ahora,
            sincronizacion = CASE WHEN codigoErrorSync = 409 THEN 'ERROR' ELSE 'PENDIENTE' END,
            errorSincronizacion = CASE WHEN codigoErrorSync = 409 THEN errorSincronizacion ELSE NULL END,
            codigoErrorSync = CASE WHEN codigoErrorSync = 409 THEN codigoErrorSync ELSE NULL END,
            revisionLocal = revisionLocal + 1
        WHERE propietario = :propietario AND id = :id AND estado = 'FINALIZADO'
    """)
    abstract suspend fun editar(id: String, origen: String, destino: String, peajes: Int?, costo: Int, ahora: Long, propietario: String): Int

    @Query("SELECT COUNT(*) FROM viajes WHERE propietario = ''")
    abstract fun contarSinPropietario(): Flow<Int>

    @Query("""
        SELECT EXISTS(SELECT 1 FROM viajes WHERE propietario = :propietario
        AND estado = 'FINALIZADO' AND sincronizacion = 'ERROR' AND inicioUtc <= :inicio
        AND (codigoErrorSync = 409 OR versionServidor IS NOT NULL))
    """)
    abstract suspend fun hayCierreRechazado(propietario: String, inicio: Long): Boolean

    @Query("""
        UPDATE viajes SET sincronizacion = 'SINCRONIZADO', versionServidor = :version,
            distancia = :distancia, costoProvisional = :costo,
            errorSincronizacion = NULL, codigoErrorSync = NULL
        WHERE propietario = :propietario AND id = :id AND revisionLocal = :revision
            AND sincronizacion = 'PENDIENTE'
    """)
    abstract suspend fun confirmar(
        propietario: String, id: String, revision: Long, version: Long, distancia: Int?, costo: Int?
    ): Int

    @Query("""
        UPDATE viajes SET errorSincronizacion = :motivo, codigoErrorSync = :codigo,
            sincronizacion = CASE WHEN :permanente THEN 'ERROR' ELSE 'PENDIENTE' END
        WHERE propietario = :propietario AND id = :id AND revisionLocal = :revision
            AND sincronizacion = 'PENDIENTE'
    """)
    abstract suspend fun registrarError(
        propietario: String, id: String, revision: Long, motivo: String, permanente: Boolean, codigo: Int? = null
    ): Int
}
