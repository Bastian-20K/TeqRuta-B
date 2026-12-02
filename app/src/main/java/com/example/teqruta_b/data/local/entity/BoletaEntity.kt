package com.example.teqruta_b.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "boletas",
    foreignKeys = [ForeignKey(
        entity = ViajeEntity::class,
        parentColumns = ["id"],
        childColumns = ["viajeId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("propietario"), Index("viajeId", unique = true)]
)
data class BoletaEntity(
    @PrimaryKey val viajeId: String,
    val propietario: String,
    val rutaLocal: String,
    val tipoContenido: String,
    val tamanoBytes: Long,
    val ancho: Int,
    val alto: Int,
    val revisionLocal: Long,
    val sincronizacion: EstadoSincronizacion = EstadoSincronizacion.PENDIENTE,
    val errorSincronizacion: String? = null,
    val codigoErrorSync: Int? = null,
    val modificadoUtc: Long = System.currentTimeMillis()
)
