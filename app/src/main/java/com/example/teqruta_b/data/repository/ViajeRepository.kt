package com.example.teqruta_b.data.repository

import com.example.teqruta_b.data.local.entity.ViajeEntity
import kotlinx.coroutines.flow.Flow

interface ViajeRepository {
    val activo: Flow<ViajeEntity?>
    val historial: Flow<List<ViajeEntity>>
    val pendientes: Flow<List<ViajeEntity>>

    suspend fun obtener(id: String): ViajeEntity?
    fun observar(id: String): Flow<ViajeEntity?>
    suspend fun iniciar(viaje: ViajeEntity): ViajeEntity
    suspend fun finalizar(id: String, odometroFin: Int, peajes: Int?): ViajeEntity
    suspend fun editar(id: String, origen: String, destino: String, peajes: Int?): ViajeEntity
}

class OperacionViajeException(message: String) : Exception(message)

internal fun costoProvisional(vehiculo: String, distancia: Int, peajes: Int?): Int {
    val tarifa = if (vehiculo == "Particular") 300 else 150
    val total = distancia.toLong() * tarifa + (peajes ?: 0)
    if (total > Int.MAX_VALUE) {
        throw OperacionViajeException("El costo total calculado excede el límite permitido")
    }
    return total.toInt()
}
