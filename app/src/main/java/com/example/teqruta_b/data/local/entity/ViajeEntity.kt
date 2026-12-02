package com.example.teqruta_b.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class EstadoViajeLocal { EN_CURSO, FINALIZADO }

enum class EstadoSincronizacion { PENDIENTE, SINCRONIZADO, ERROR }

@Entity(
    tableName = "viajes",
    indices = [Index(value = ["propietario", "indicadorActivo"], unique = true)]
)
data class ViajeEntity(
    @PrimaryKey val id: String,
    val tecnico: String,
    val matricula: String,
    val vehiculo: String,
    val origen: String,
    val destino: String,
    val odometroInicio: Int,
    val inicioUtc: Long,
    val modificadoUtc: Long = inicioUtc,
    val odometroFin: Int? = null,
    val distancia: Int? = null,
    val peajes: Int? = null,
    val costoProvisional: Int? = null,
    val finUtc: Long? = null,
    val estado: EstadoViajeLocal = EstadoViajeLocal.EN_CURSO,
    val sincronizacion: EstadoSincronizacion = EstadoSincronizacion.PENDIENTE,
    val revisionLocal: Long = 1,
    // El índice admite un único 1 y múltiples NULL para los viajes finalizados.
    val indicadorActivo: Int? = 1,
    @ColumnInfo(defaultValue = "''") val propietario: String = "",
    val versionServidor: Long? = null,
    val errorSincronizacion: String? = null,
    val codigoErrorSync: Int? = null
)
