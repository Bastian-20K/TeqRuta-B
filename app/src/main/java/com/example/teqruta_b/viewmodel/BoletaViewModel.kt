package com.example.teqruta_b.viewmodel

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.teqruta_b.data.local.entity.BoletaEntity
import com.example.teqruta_b.data.repository.BoletaRepository
import com.example.teqruta_b.data.repository.BoletaRemota
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class EstadoGuardadoBoleta(val procesando: Boolean = false, val error: String? = null)

class BoletaViewModel(
    private val repository: BoletaRepository,
    private val descargar: (suspend (String) -> BoletaRemota?)? = null
) : ViewModel() {
    private val _guardado = MutableStateFlow(EstadoGuardadoBoleta())
    val guardado = _guardado.asStateFlow()

    fun observar(viajeId: String): Flow<BoletaEntity?> = repository.observar(viajeId)

    fun guardar(viajeId: String, resolver: ContentResolver, uri: Uri, alCompletar: () -> Unit) {
        if (_guardado.value.procesando) return
        _guardado.value = EstadoGuardadoBoleta(procesando = true)
        viewModelScope.launch {
            try {
                repository.guardar(viajeId, resolver, uri)
                alCompletar()
                _guardado.value = EstadoGuardadoBoleta()
            } catch (cancelacion: CancellationException) {
                throw cancelacion
            } catch (error: Exception) {
                _guardado.value = EstadoGuardadoBoleta(
                    error = error.message ?: "No se pudo guardar la fotografía"
                )
            }
        }
    }

    fun limpiarError() {
        _guardado.value = _guardado.value.copy(error = null)
    }

    fun recuperar(viajeId: String) {
        val operacion = descargar ?: return
        if (_guardado.value.procesando) return
        _guardado.value = EstadoGuardadoBoleta(procesando = true)
        viewModelScope.launch {
            try {
                val remota = operacion(viajeId) ?: error("No hay una fotografía disponible en el servidor")
                repository.guardarRecuperada(viajeId, remota)
                _guardado.value = EstadoGuardadoBoleta()
            } catch (cancelacion: CancellationException) {
                throw cancelacion
            } catch (error: Exception) {
                _guardado.value = EstadoGuardadoBoleta(error = error.message ?: "No se pudo recuperar la fotografía")
            }
        }
    }
}
