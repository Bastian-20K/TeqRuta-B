package com.example.teqruta_b.viewmodel

import androidx.lifecycle.ViewModel
import com.example.teqruta_b.model.EstadoViaje
import com.example.teqruta_b.model.ViajeErrores
import com.example.teqruta_b.model.ViajeUIState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class ViajeViewModel : ViewModel() {

    private val _estado = MutableStateFlow(ViajeUIState())
    val estado: StateFlow<ViajeUIState> = _estado.asStateFlow()

    private val _historial = MutableStateFlow<List<ViajeUIState>>(emptyList())
    val historial: StateFlow<List<ViajeUIState>> = _historial.asStateFlow()

    fun onTecnicoChange(nuevoTecnico: String) {
        if (_estado.value.estadoViaje != EstadoViaje.NO_INICIADO) return
        _estado.update {
            it.copy(
                tecnico = nuevoTecnico,
                errores = it.errores.copy(tecnico = null)
            )
        }
    }

    fun onMatriculaChange(nuevaMatricula: String) {
        if (_estado.value.estadoViaje != EstadoViaje.NO_INICIADO) return
        _estado.update {
            it.copy(
                matricula = nuevaMatricula,
                errores = it.errores.copy(matricula = null)
            )
        }
    }

    fun onOrigenChange(nuevoOrigen: String) {
        if (_estado.value.estadoViaje != EstadoViaje.NO_INICIADO) return
        _estado.update {
            it.copy(
                origen = nuevoOrigen,
                errores = it.errores.copy(origen = null)
            )
        }
    }

    fun onDestinoChange(nuevoDestino: String) {
        if (_estado.value.estadoViaje != EstadoViaje.NO_INICIADO) return
        _estado.update {
            it.copy(
                destino = nuevoDestino,
                errores = it.errores.copy(destino = null)
            )
        }
    }

    fun onOdometroInicioChange(nuevoOdometro: String) {
        if (_estado.value.estadoViaje != EstadoViaje.NO_INICIADO) return
        _estado.update {
            it.copy(
                odometroInicio = nuevoOdometro,
                errores = it.errores.copy(odometroInicio = null)
            )
        }
    }

    fun onOdometroFinChange(nuevoOdometro: String) {
        if (_estado.value.estadoViaje == EstadoViaje.FINALIZADO) return
        _estado.update {
            it.copy(
                odometroFin = nuevoOdometro,
                errores = it.errores.copy(odometroFin = null)
            )
        }
    }

    fun onVehiculoChange(nuevoVehiculo: String) {
        if (_estado.value.estadoViaje != EstadoViaje.NO_INICIADO) return
        _estado.update { it.copy(vehiculo = nuevoVehiculo) }
    }

    fun onPeajesChange(nuevosPeajes: String) {
        if (_estado.value.estadoViaje == EstadoViaje.FINALIZADO) return
        _estado.update {
            it.copy(
                peajes = nuevosPeajes,
                errores = it.errores.copy(peajes = null)
            )
        }
    }

    fun limpiarFormulario() {
        if (_estado.value.estadoViaje != EstadoViaje.NO_INICIADO) return
        _estado.update {
            ViajeUIState(
                estadoViaje = EstadoViaje.NO_INICIADO,
                isLoading = false
            )
        }
    }

    fun validarInicioViaje(): Boolean {
        val estadoActual = _estado.value

        if (estadoActual.estadoViaje != EstadoViaje.NO_INICIADO || estadoActual.isLoading) {
            return false
        }

        var errorTecnico: String? = null
        var errorMatricula: String? = null
        var errorOrigen: String? = null
        var errorDestino: String? = null
        var errorOdometroInicio: String? = null

        if (estadoActual.tecnico.trim().isEmpty()) {
            errorTecnico = "El nombre del técnico es obligatorio"
        }

        if (estadoActual.matricula.trim().isEmpty()) {
            errorMatricula = "La matrícula del vehículo es obligatoria"
        }

        if (estadoActual.origen.trim().isEmpty()) {
            errorOrigen = "El punto de origen es obligatorio"
        }

        if (estadoActual.destino.trim().isEmpty()) {
            errorDestino = "Debe seleccionar una clínica u hospital de destino"
        }

        val odoInicioVal = estadoActual.odometroInicio.trim().toIntOrNull()
        if (estadoActual.odometroInicio.trim().isEmpty()) {
            errorOdometroInicio = "El kilometraje inicial es obligatorio"
        } else if (odoInicioVal == null) {
            errorOdometroInicio = "Debe ingresar un número entero válido"
        } else if (odoInicioVal < 0) {
            errorOdometroInicio = "El kilometraje inicial no puede ser negativo"
        }

        val hayErrores = errorTecnico != null || errorMatricula != null || errorOrigen != null || errorDestino != null || errorOdometroInicio != null

        if (hayErrores) {
            _estado.update {
                it.copy(
                    errores = ViajeErrores(
                        tecnico = errorTecnico,
                        matricula = errorMatricula,
                        origen = errorOrigen,
                        destino = errorDestino,
                        odometroInicio = errorOdometroInicio
                    )
                )
            }
            return false
        }

        val nuevoId = UUID.randomUUID().toString()
        val horaActual = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        _estado.update {
            it.copy(
                id = nuevoId,
                horaInicio = horaActual,
                estadoViaje = EstadoViaje.EN_CURSO,
                errores = ViajeErrores()
            )
        }
        return true
    }

    fun finalizarViaje() {
        val estadoActual = _estado.value

        if (estadoActual.estadoViaje != EstadoViaje.EN_CURSO || estadoActual.isLoading) {
            return
        }

        var errorOdometroFin: String? = null
        var errorPeajes: String? = null

        val odoInicioVal = estadoActual.odometroInicio.trim().toIntOrNull() ?: 0
        val odoFinVal = estadoActual.odometroFin.trim().toIntOrNull()

        if (estadoActual.odometroFin.trim().isEmpty()) {
            errorOdometroFin = "El kilometraje final es obligatorio"
        } else if (odoFinVal == null) {
            errorOdometroFin = "Debe ingresar un número entero válido"
        } else if (odoFinVal < 0) {
            errorOdometroFin = "El kilometraje final no puede ser negativo"
        } else if (odoFinVal < odoInicioVal) {
            errorOdometroFin = "El kilometraje final debe ser mayor o igual al inicial ($odoInicioVal Kms)"
        }

        val peajesTrimmed = estadoActual.peajes.trim()
        val peajesVal = if (peajesTrimmed.isEmpty()) 0 else peajesTrimmed.toIntOrNull()

        if (peajesTrimmed.isNotEmpty()) {
            if (peajesVal == null) {
                errorPeajes = "El monto de peajes debe ser un entero válido"
            } else if (peajesVal < 0) {
                errorPeajes = "El monto de peajes no puede ser negativo"
            }
        }

        val hayErrores = errorOdometroFin != null || errorPeajes != null

        if (hayErrores) {
            _estado.update {
                it.copy(
                    errores = it.errores.copy(
                        odometroFin = errorOdometroFin,
                        peajes = errorPeajes
                    )
                )
            }
            return
        }

        val fin = odoFinVal!!
        val costoPeajes = peajesVal ?: 0
        val distanciaLong = fin.toLong() - odoInicioVal.toLong()

        if (distanciaLong > Int.MAX_VALUE) {
            _estado.update {
                it.copy(
                    errores = it.errores.copy(odometroFin = "La distancia calculada excede el límite permitido")
                )
            }
            return
        }

        val distancia = distanciaLong.toInt()
        val tarifaPorKm = if (estadoActual.vehiculo == "Particular") 300 else 150
        val costoKmLong = distanciaLong * tarifaPorKm
        val costoTotalLong = costoKmLong + costoPeajes.toLong()

        if (costoTotalLong > Int.MAX_VALUE) {
            _estado.update {
                it.copy(
                    errores = it.errores.copy(peajes = "El costo total calculado excede el límite permitido")
                )
            }
            return
        }

        val costoTotal = costoTotalLong.toInt()
        val horaActual = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())

        val estadoFinalizado = estadoActual.copy(
            distanciaRecorrida = distancia,
            costoTotal = costoTotal,
            horaFin = horaActual,
            estadoViaje = EstadoViaje.FINALIZADO,
            errores = ViajeErrores()
        )

        _estado.value = estadoFinalizado

        _historial.update { historialActual ->
            historialActual + estadoFinalizado
        }
    }

    fun iniciarNuevoViaje() {
        val estadoActual = _estado.value
        if (estadoActual.estadoViaje == EstadoViaje.EN_CURSO) {
            return
        }
        _estado.value = ViajeUIState(estadoViaje = EstadoViaje.NO_INICIADO)
    }

    fun obtenerViajePorId(id: String): ViajeUIState? {
        if (id.isEmpty()) return null
        return _historial.value.find { it.id == id } ?: if (_estado.value.id == id) _estado.value else null
    }

    fun actualizarViajeHistorial(
        id: String,
        nuevoOrigen: String,
        nuevoDestino: String,
        nuevosPeajes: String
    ): String? {
        if (id.isEmpty()) return "Identificador de viaje inválido"

        val viajeOriginal = _historial.value.find {
            it.id == id && it.estadoViaje == EstadoViaje.FINALIZADO
        } ?: return "El viaje seleccionado no existe en el registro"

        val origenTrimmed = nuevoOrigen.trim()
        val destinoTrimmed = nuevoDestino.trim()
        val peajesTrimmed = nuevosPeajes.trim()

        if (origenTrimmed.isEmpty()) return "El punto de origen no puede estar vacío"
        if (destinoTrimmed.isEmpty()) return "El punto de destino no puede estar vacío"

        val peajesVal = if (peajesTrimmed.isEmpty()) 0 else peajesTrimmed.toIntOrNull()
        if (peajesTrimmed.isNotEmpty()) {
            if (peajesVal == null) return "El valor de peajes debe ser un número entero válido"
            if (peajesVal < 0) return "El valor de peajes no puede ser negativo"
        }

        val costoPeajes = peajesVal ?: 0
        val distancia = viajeOriginal.distanciaRecorrida ?: 0
        val tarifaPorKm = if (viajeOriginal.vehiculo == "Particular") 300 else 150
        val costoKmLong = distancia.toLong() * tarifaPorKm
        val costoTotalLong = costoKmLong + costoPeajes.toLong()

        if (costoTotalLong > Int.MAX_VALUE) {
            return "El costo total recalculado excede el límite permitido"
        }

        val nuevoCostoTotal = costoTotalLong.toInt()

        val viajeEditado = viajeOriginal.copy(
            origen = origenTrimmed,
            destino = destinoTrimmed,
            peajes = peajesTrimmed,
            costoTotal = nuevoCostoTotal
        )

        _historial.update { lista ->
            lista.map { item ->
                if (item.id == id) viajeEditado else item
            }
        }

        _estado.update { actual ->
            if (actual.id == id && actual.estadoViaje == EstadoViaje.FINALIZADO) {
                viajeEditado
            } else {
                actual
            }
        }

        return null
    }
}
