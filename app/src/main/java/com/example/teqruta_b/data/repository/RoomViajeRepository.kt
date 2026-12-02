package com.example.teqruta_b.data.repository

import androidx.room.withTransaction
import com.example.teqruta_b.data.local.AppDatabase
import com.example.teqruta_b.data.local.entity.EstadoSincronizacion
import com.example.teqruta_b.data.local.entity.EstadoViajeLocal
import com.example.teqruta_b.data.local.entity.ViajeEntity
import java.util.UUID

class RoomViajeRepository(private val database: AppDatabase) : ViajeRepository {
    private val dao = database.viajes()

    override val activo = dao.observarActivo()
    override val historial = dao.observarHistorial()
    override val pendientes = dao.observarPendientes()

    override suspend fun obtener(id: String) = dao.obtener(id)

    override fun observar(id: String) = dao.observar(id)

    override suspend fun iniciar(viaje: ViajeEntity): ViajeEntity = database.withTransaction {
        if (dao.obtenerActivo() != null) {
            throw OperacionViajeException("Ya hay un viaje en curso")
        }
        if (runCatching { UUID.fromString(viaje.id).toString() }.getOrNull() != viaje.id) {
            throw OperacionViajeException("Identificador de viaje inválido")
        }
        if (dao.obtener(viaje.id) != null) {
            throw OperacionViajeException("El viaje ya existe en el registro")
        }
        if (viaje.odometroInicio < 0) {
            throw OperacionViajeException("El kilometraje inicial no puede ser negativo")
        }
        val activo = viaje.copy(
            estado = EstadoViajeLocal.EN_CURSO,
            indicadorActivo = 1,
            sincronizacion = EstadoSincronizacion.PENDIENTE,
            revisionLocal = 1,
            modificadoUtc = viaje.inicioUtc,
            odometroFin = null,
            distancia = null,
            peajes = null,
            costoProvisional = null,
            finUtc = null
        )
        dao.insertarActivo(activo)
        activo
    }

    override suspend fun finalizar(id: String, odometroFin: Int, peajes: Int?): ViajeEntity =
        database.withTransaction {
            val original = dao.obtener(id)?.takeIf { it.estado == EstadoViajeLocal.EN_CURSO }
                ?: throw OperacionViajeException("El viaje ya no está en curso")
            if (odometroFin < original.odometroInicio || (peajes != null && peajes < 0)) {
                throw OperacionViajeException("Revisa el kilometraje y los peajes")
            }
            val distancia = odometroFin - original.odometroInicio
            val costo = costoProvisional(original.vehiculo, distancia, peajes)
            val ahora = maxOf(System.currentTimeMillis(), original.modificadoUtc)
            if (dao.finalizar(id, odometroFin, distancia, peajes, costo, ahora) != 1) {
                throw OperacionViajeException("El viaje ya no está en curso")
            }
            checkNotNull(dao.obtener(id))
        }

    override suspend fun editar(id: String, origen: String, destino: String, peajes: Int?): ViajeEntity =
        database.withTransaction {
            val original = dao.obtener(id)?.takeIf { it.estado == EstadoViajeLocal.FINALIZADO }
                ?: throw OperacionViajeException("El viaje seleccionado no existe en el historial")
            if (origen.isBlank() || destino.isBlank() || (peajes != null && peajes < 0)) {
                throw OperacionViajeException("Revisa el origen, el destino y los peajes")
            }
            val costo = costoProvisional(original.vehiculo, checkNotNull(original.distancia), peajes)
            val ahora = maxOf(System.currentTimeMillis(), original.modificadoUtc)
            if (dao.editar(id, origen.trim(), destino.trim(), peajes, costo, ahora) != 1) {
                throw OperacionViajeException("El viaje seleccionado no existe en el historial")
            }
            checkNotNull(dao.obtener(id))
        }
}
