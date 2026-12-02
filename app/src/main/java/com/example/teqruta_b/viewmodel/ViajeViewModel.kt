package com.example.teqruta_b.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.teqruta_b.data.local.entity.EstadoViajeLocal
import com.example.teqruta_b.data.local.entity.EstadoSincronizacion
import com.example.teqruta_b.data.local.entity.ViajeEntity
import com.example.teqruta_b.data.repository.OperacionViajeException
import com.example.teqruta_b.data.repository.ViajeRepository
import com.example.teqruta_b.data.repository.costoProvisional
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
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

class ViajeViewModel(private val repository: ViajeRepository) : ViewModel() {

    private val _estado = MutableStateFlow(ViajeUIState(isRestoring = true))
    val estado: StateFlow<ViajeUIState> = _estado.asStateFlow()

    val historial: StateFlow<List<ViajeUIState>> = repository.historial
        .map { viajes -> viajes.map { it.toUiState() } }
        .catch { mostrarError("No se pudo leer el historial de viajes") }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _edicionGuardada = MutableStateFlow<String?>(null)
    val edicionGuardada = _edicionGuardada.asStateFlow()
    private var recuperacion: Job? = null

    init {
        recuperarViajeActivo()
        viewModelScope.launch {
            estado.map { it.id }.distinctUntilChanged().collectLatest { id ->
                if (id.isEmpty()) return@collectLatest
                repository.observar(id).catch { }.collect { viaje ->
                    if (viaje == null) return@collect
                    _estado.update { actual ->
                        if (actual.id != id || actual.revisionLocal != viaje.revisionLocal) actual
                        else actual.copy(
                            costoTotal = viaje.costoProvisional,
                            distanciaRecorrida = viaje.distancia,
                            estadoSincronizacion = viaje.etiquetaSync(),
                            errorSincronizacion = viaje.errorSincronizacion
                        )
                    }
                }
            }
        }
    }

    fun recuperarViajeActivo() {
        if (!_estado.value.isRestoring || recuperacion?.isActive == true) return
        _estado.update { it.copy(errorPersistencia = null) }
        recuperacion = viewModelScope.launch {
            try {
                val activo = repository.activo.first()
                _estado.value = activo?.toUiState() ?: ViajeUIState()
            } catch (cancelacion: CancellationException) {
                throw cancelacion
            } catch (_: Exception) {
                mostrarError("No se pudo recuperar el viaje activo. Intenta nuevamente.")
            }
        }
    }

    fun onTecnicoChange(nuevoTecnico: String) {
        if (_estado.value.estadoViaje != EstadoViaje.NO_INICIADO || _estado.value.isLoading || _estado.value.isRestoring) return
        _estado.update {
            it.copy(
                tecnico = nuevoTecnico,
                errores = it.errores.copy(tecnico = null)
            )
        }
    }

    fun onMatriculaChange(nuevaMatricula: String) {
        if (_estado.value.estadoViaje != EstadoViaje.NO_INICIADO || _estado.value.isLoading || _estado.value.isRestoring) return
        _estado.update {
            it.copy(
                matricula = nuevaMatricula,
                errores = it.errores.copy(matricula = null)
            )
        }
    }

    fun onOrigenChange(nuevoOrigen: String) {
        if (_estado.value.estadoViaje != EstadoViaje.NO_INICIADO || _estado.value.isLoading || _estado.value.isRestoring) return
        _estado.update {
            it.copy(
                origen = nuevoOrigen,
                errores = it.errores.copy(origen = null)
            )
        }
    }

    fun onDestinoChange(nuevoDestino: String) {
        if (_estado.value.estadoViaje != EstadoViaje.NO_INICIADO || _estado.value.isLoading || _estado.value.isRestoring) return
        _estado.update {
            it.copy(
                destino = nuevoDestino,
                errores = it.errores.copy(destino = null)
            )
        }
    }

    fun onOdometroInicioChange(nuevoOdometro: String) {
        if (_estado.value.estadoViaje != EstadoViaje.NO_INICIADO || _estado.value.isLoading || _estado.value.isRestoring) return
        _estado.update {
            it.copy(
                odometroInicio = nuevoOdometro,
                errores = it.errores.copy(odometroInicio = null)
            )
        }
    }

    fun onOdometroFinChange(nuevoOdometro: String) {
        if (_estado.value.estadoViaje != EstadoViaje.EN_CURSO || _estado.value.isLoading) return
        _estado.update {
            it.copy(
                odometroFin = nuevoOdometro,
                errores = it.errores.copy(odometroFin = null)
            )
        }
    }

    fun onVehiculoChange(nuevoVehiculo: String) {
        if (_estado.value.estadoViaje != EstadoViaje.NO_INICIADO || _estado.value.isLoading || _estado.value.isRestoring) return
        _estado.update { it.copy(vehiculo = nuevoVehiculo) }
    }

    fun onPeajesChange(nuevosPeajes: String) {
        if (_estado.value.estadoViaje != EstadoViaje.EN_CURSO || _estado.value.isLoading) return
        _estado.update {
            it.copy(
                peajes = nuevosPeajes,
                errores = it.errores.copy(peajes = null)
            )
        }
    }

    fun limpiarFormulario() {
        if (_estado.value.estadoViaje != EstadoViaje.NO_INICIADO || _estado.value.isLoading || _estado.value.isRestoring) return
        _estado.update {
            ViajeUIState(
                estadoViaje = EstadoViaje.NO_INICIADO,
                isLoading = false
            )
        }
    }

    fun validarInicioViaje(): Boolean {
        val estadoActual = _estado.value

        if (estadoActual.estadoViaje != EstadoViaje.NO_INICIADO || estadoActual.isLoading || estadoActual.isRestoring) {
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

        val viaje = ViajeEntity(
            id = UUID.randomUUID().toString(),
            tecnico = estadoActual.tecnico,
            matricula = estadoActual.matricula,
            vehiculo = estadoActual.vehiculo,
            origen = estadoActual.origen,
            destino = estadoActual.destino,
            odometroInicio = checkNotNull(odoInicioVal),
            inicioUtc = System.currentTimeMillis()
        )
        guardar("No se pudo iniciar el viaje") {
            _estado.value = repository.iniciar(viaje).toUiState().copy(isLoading = true)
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
        val peajes = peajesTrimmed.toIntOrNull()

        if (peajesTrimmed.isNotEmpty()) {
            if (peajes == null) {
                errorPeajes = "El monto de peajes debe ser un entero válido"
            } else if (peajes < 0) {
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

        val fin = checkNotNull(odoFinVal)
        try {
            costoProvisional(estadoActual.vehiculo, fin - odoInicioVal, peajes)
        } catch (error: OperacionViajeException) {
            _estado.update { it.copy(errores = it.errores.copy(peajes = error.message)) }
            return
        }

        guardar("No se pudo finalizar el viaje") {
            _estado.value = repository.finalizar(estadoActual.id, fin, peajes)
                .toUiState().copy(isLoading = true)
        }
    }

    fun iniciarNuevoViaje() {
        val estadoActual = _estado.value
        if (estadoActual.estadoViaje == EstadoViaje.EN_CURSO || estadoActual.isLoading || estadoActual.isRestoring) {
            return
        }
        _estado.value = ViajeUIState(estadoViaje = EstadoViaje.NO_INICIADO)
    }

    fun observarViaje(id: String) = repository.observar(id)
        .map { Result.success(it?.toUiState()) }
        .catch { emit(Result.failure(it)) }

    fun consumirEdicionGuardada(id: String) {
        _edicionGuardada.compareAndSet(id, null)
    }

    fun actualizarViajeHistorial(
        id: String,
        nuevoOrigen: String,
        nuevoDestino: String,
        nuevosPeajes: String
    ): Boolean {
        if (_estado.value.isLoading || _estado.value.isRestoring) return false

        val origen = nuevoOrigen.trim()
        val destino = nuevoDestino.trim()
        val textoPeajes = nuevosPeajes.trim()
        val peajes = textoPeajes.toIntOrNull()
        val error = when {
            id.isEmpty() -> "Identificador de viaje inválido"
            origen.isEmpty() -> "El punto de origen no puede estar vacío"
            destino.isEmpty() -> "El punto de destino no puede estar vacío"
            textoPeajes.isNotEmpty() && peajes == null -> "El valor de peajes debe ser un número entero válido"
            peajes != null && peajes < 0 -> "El valor de peajes no puede ser negativo"
            else -> null
        }
        if (error != null) {
            mostrarError(error)
            return false
        }

        _edicionGuardada.value = null
        guardar("No se pudo guardar la edición") {
            val editado = repository.editar(id, origen, destino, peajes).toUiState()
            _estado.update { actual ->
                if (actual.id == id && actual.estadoViaje == EstadoViaje.FINALIZADO) {
                    editado.copy(isLoading = true)
                } else {
                    actual
                }
            }
            _edicionGuardada.value = id
        }
        return true
    }

    fun limpiarErrorPersistencia() {
        _estado.update { it.copy(errorPersistencia = null) }
    }

    private fun mostrarError(mensaje: String) {
        _estado.update { it.copy(errorPersistencia = mensaje) }
    }

    private fun guardar(mensajeError: String, escritura: suspend () -> Unit) {
        // Se activa antes de lanzar la corrutina para que dos pulsaciones no encolen dos escrituras.
        _estado.update { it.copy(isLoading = true, errorPersistencia = null) }
        viewModelScope.launch {
            try {
                escritura()
            } catch (cancelacion: CancellationException) {
                throw cancelacion
            } catch (error: OperacionViajeException) {
                mostrarError(error.message ?: mensajeError)
            } catch (_: Exception) {
                mostrarError("$mensajeError. Intenta nuevamente.")
            } finally {
                _estado.update { it.copy(isLoading = false) }
            }
        }
    }

    private fun ViajeEntity.toUiState(): ViajeUIState {
        val formato = SimpleDateFormat("HH:mm", Locale.getDefault())
        return ViajeUIState(
            id = id,
            tecnico = tecnico,
            matricula = matricula,
            vehiculo = vehiculo,
            origen = origen,
            destino = destino,
            odometroInicio = odometroInicio.toString(),
            odometroFin = odometroFin?.toString().orEmpty(),
            peajes = peajes?.toString().orEmpty(),
            distanciaRecorrida = distancia,
            costoTotal = costoProvisional,
            estadoSincronizacion = etiquetaSync(),
            errorSincronizacion = errorSincronizacion,
            revisionLocal = revisionLocal,
            horaInicio = formato.format(Date(inicioUtc)),
            horaFin = finUtc?.let { formato.format(Date(it)) }.orEmpty(),
            estadoViaje = when (estado) {
                EstadoViajeLocal.EN_CURSO -> EstadoViaje.EN_CURSO
                EstadoViajeLocal.FINALIZADO -> EstadoViaje.FINALIZADO
            }
        )
    }

    private fun ViajeEntity.etiquetaSync(): String? = if (propietario.isEmpty()) null else when (sincronizacion) {
        EstadoSincronizacion.PENDIENTE -> "Pendiente de sincronización"
        EstadoSincronizacion.SINCRONIZADO -> "Sincronizado"
        EstadoSincronizacion.ERROR -> "Error de sincronización"
    }
}
