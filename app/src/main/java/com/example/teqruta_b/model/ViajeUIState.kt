package com.example.teqruta_b.model

enum class EstadoViaje {
    NO_INICIADO,
    EN_CURSO,
    FINALIZADO
}

data class ViajeUIState(
    val id: String = "",
    val tecnico: String = "",
    val matricula: String = "",
    val tecnicoId: String = "",
    val vehiculoId: String = "",
    val origen: String = "",
    val destino: String = "",
    val vehiculo: String = "Empresa",
    val peajes: String = "",
    val horaInicio: String = "",
    val horaFin: String = "",
    val odometroInicio: String = "",
    val odometroFin: String = "",
    val distanciaRecorrida: Int? = null,
    val costoTotal: Int? = null,
    val estadoViaje: EstadoViaje = EstadoViaje.NO_INICIADO,
    val isLoading: Boolean = false,
    val isRestoring: Boolean = false,
    val errorPersistencia: String? = null,
    val estadoSincronizacion: String? = null,
    val errorSincronizacion: String? = null,
    val revisionLocal: Long? = null,
    val errores: ViajeErrores = ViajeErrores()
)
