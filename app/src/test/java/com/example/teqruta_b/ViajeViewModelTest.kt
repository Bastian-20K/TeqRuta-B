package com.example.teqruta_b

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.teqruta_b.data.local.entity.EstadoViajeLocal
import com.example.teqruta_b.data.local.entity.ViajeEntity
import com.example.teqruta_b.data.repository.OperacionViajeException
import com.example.teqruta_b.data.repository.ViajeRepository
import com.example.teqruta_b.data.repository.costoProvisional
import com.example.teqruta_b.model.EstadoViaje
import com.example.teqruta_b.viewmodel.ViajeViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
class ViajeViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val store = ViewModelStore()
    private val repository = RepositorioPrueba()
    private lateinit var viewModel: ViajeViewModel

    @Before
    fun preparar() {
        Dispatchers.setMain(dispatcher)
        val factory = viewModelFactory { initializer { ViajeViewModel(repository) } }
        viewModel = ViewModelProvider(store, factory)[ViajeViewModel::class.java]
        dispatcher.scheduler.runCurrent()
    }

    @After
    fun limpiar() {
        store.clear()
        dispatcher.scheduler.runCurrent()
        Dispatchers.resetMain()
    }

    @Test
    fun ut01_rechazaInicioSinCamposObligatorios() {
        assertFalse(viewModel.validarInicioViaje())

        val estado = viewModel.estado.value
        assertEquals(EstadoViaje.NO_INICIADO, estado.estadoViaje)
        assertTrue(estado.id.isEmpty())
        with(estado.errores) {
            assertNotNull(tecnico)
            assertNotNull(matricula)
            assertNotNull(origen)
            assertNotNull(destino)
            assertNotNull(odometroInicio)
        }
        assertTrue(viewModel.historial.value.isEmpty())
    }

    @Test
    fun ut02_calculaDistanciaYCostoEmpresa() {
        iniciar(vehiculo = "Empresa", odometro = "1000")
        finalizar(odometro = "1025", peajes = "2000")

        val viaje = viewModel.historial.value.single()
        assertEquals(EstadoViaje.FINALIZADO, viaje.estadoViaje)
        assertEquals(25, viaje.distanciaRecorrida)
        assertEquals(5750, viaje.costoTotal)
    }

    @Test
    fun ut03_calculaDistanciaYCostoParticular() {
        iniciar(vehiculo = "Particular", odometro = "2000")
        finalizar(odometro = "2040", peajes = "1500")

        val viaje = viewModel.historial.value.single()
        assertEquals(EstadoViaje.FINALIZADO, viaje.estadoViaje)
        assertEquals(40, viaje.distanciaRecorrida)
        assertEquals(13500, viaje.costoTotal)
    }

    @Test
    fun ut04_evitarIniciosYFinalizacionesDuplicadas() {
        completarInicio()
        assertTrue(viewModel.validarInicioViaje())
        assertFalse(viewModel.validarInicioViaje())
        dispatcher.scheduler.runCurrent()
        val activo = viewModel.estado.value
        assertEquals(activo.id, UUID.fromString(activo.id).toString())
        assertFalse(viewModel.validarInicioViaje())
        assertEquals(activo, viewModel.estado.value)

        viewModel.onOdometroFinChange("1025")
        viewModel.onPeajesChange("2000")
        viewModel.finalizarViaje()
        viewModel.finalizarViaje()
        dispatcher.scheduler.runCurrent()
        val finalizado = viewModel.estado.value
        viewModel.finalizarViaje()

        assertEquals(EstadoViaje.FINALIZADO, finalizado.estadoViaje)
        assertEquals(activo.id, finalizado.id)
        assertEquals(listOf(finalizado), viewModel.historial.value)
        assertEquals(finalizado, viewModel.estado.value)
        assertEquals(1, repository.intentosInicio)
        assertEquals(1, repository.intentosCierre)
    }

    @Test
    fun ut05_editaViajeConservandoLosDatosOriginales() {
        iniciar()
        finalizar()
        val original = viewModel.historial.value.single()

        assertTrue(
            viewModel.actualizarViajeHistorial(original.id, "Talcahuano", "Clínica Biobío", "3500")
        )
        dispatcher.scheduler.runCurrent()
        assertNull(viewModel.estado.value.errorPersistencia)

        val esperado = original.copy(
            origen = "Talcahuano",
            destino = "Clínica Biobío",
            peajes = "3500",
            costoTotal = 7250
        )
        assertEquals(listOf(esperado), viewModel.historial.value)
        assertEquals(esperado, viewModel.estado.value)
    }

    @Test
    fun ut06_rechazaEdicionDeViajeActivoFueraDelHistorial() {
        iniciar()
        val activo = viewModel.estado.value

        assertTrue(viewModel.actualizarViajeHistorial(
            activo.id, "Talcahuano", "Clínica Biobío", "3500"
        ))
        dispatcher.scheduler.runCurrent()

        val resultado = viewModel.estado.value
        assertNotNull(resultado.errorPersistencia)
        assertEquals(activo, resultado.copy(errorPersistencia = null))
        assertTrue(viewModel.historial.value.isEmpty())
        assertNull(viewModel.edicionGuardada.value)
    }

    @Test
    fun conservaFormularioYRestableceControlesSiFallaElInicio() {
        completarInicio()
        val formulario = viewModel.estado.value
        repository.fallarEscritura = true

        assertTrue(viewModel.validarInicioViaje())
        assertTrue(viewModel.estado.value.isLoading)
        assertFalse(viewModel.validarInicioViaje())
        dispatcher.scheduler.runCurrent()

        val estado = viewModel.estado.value
        assertFalse(estado.isLoading)
        assertNotNull(estado.errorPersistencia)
        assertEquals(formulario, estado.copy(errorPersistencia = null))
        assertNull(repository.activoActual())

        repository.fallarEscritura = false
        assertTrue(viewModel.validarInicioViaje())
        dispatcher.scheduler.runCurrent()
        assertEquals(EstadoViaje.EN_CURSO, viewModel.estado.value.estadoViaje)
    }

    @Test
    fun conservaOdometroYPeajesSiFallaElCierre() {
        iniciar()
        viewModel.onOdometroFinChange("1025")
        viewModel.onPeajesChange("2000")
        val formulario = viewModel.estado.value
        repository.fallarEscritura = true

        viewModel.finalizarViaje()
        assertTrue(viewModel.estado.value.isLoading)
        dispatcher.scheduler.runCurrent()

        val estado = viewModel.estado.value
        assertFalse(estado.isLoading)
        assertNotNull(estado.errorPersistencia)
        assertEquals(formulario, estado.copy(errorPersistencia = null))
        assertTrue(viewModel.historial.value.isEmpty())
        assertEquals(formulario.id, repository.activoActual()?.id)
    }

    private fun iniciar(vehiculo: String = "Empresa", odometro: String = "1000") {
        completarInicio(vehiculo, odometro)
        assertTrue(viewModel.validarInicioViaje())
        dispatcher.scheduler.runCurrent()
    }

    private fun completarInicio(vehiculo: String = "Empresa", odometro: String = "1000") {
        viewModel.onTecnicoChange("Ana Torres")
        viewModel.onMatriculaChange("ABCD12")
        viewModel.onOrigenChange("Concepción")
        viewModel.onDestinoChange("Hospital Regional")
        viewModel.onVehiculoChange(vehiculo)
        viewModel.onOdometroInicioChange(odometro)
    }

    private fun finalizar(odometro: String = "1025", peajes: String = "2000") {
        viewModel.onOdometroFinChange(odometro)
        viewModel.onPeajesChange(peajes)
        viewModel.finalizarViaje()
        dispatcher.scheduler.runCurrent()
    }

    private class RepositorioPrueba : ViajeRepository {
        private val viajes = MutableStateFlow<List<ViajeEntity>>(emptyList())
        override val activo = viajes.map { activoActual() }
        override val historial = viajes.map { lista -> lista.filter { it.estado == EstadoViajeLocal.FINALIZADO } }
        override val pendientes = viajes
        var fallarEscritura = false
        var intentosInicio = 0
            private set
        var intentosCierre = 0
            private set

        fun activoActual() = viajes.value.firstOrNull { it.estado == EstadoViajeLocal.EN_CURSO }

        override suspend fun obtener(id: String) = viajes.value.firstOrNull { it.id == id }

        override fun observar(id: String) = viajes.map { lista -> lista.firstOrNull { it.id == id } }

        override suspend fun iniciar(viaje: ViajeEntity): ViajeEntity {
            intentosInicio++
            check(!fallarEscritura)
            check(activoActual() == null)
            viajes.value = viajes.value + viaje
            return viaje
        }

        override suspend fun finalizar(id: String, odometroFin: Int, peajes: Int?): ViajeEntity {
            intentosCierre++
            check(!fallarEscritura)
            val original = checkNotNull(activoActual()?.takeIf { it.id == id })
            val distancia = odometroFin - original.odometroInicio
            return guardar(original.copy(
                estado = EstadoViajeLocal.FINALIZADO,
                indicadorActivo = null,
                odometroFin = odometroFin,
                distancia = distancia,
                peajes = peajes,
                costoProvisional = costoProvisional(original.vehiculo, distancia, peajes),
                finUtc = original.inicioUtc + 60_000
            ))
        }

        override suspend fun editar(id: String, origen: String, destino: String, peajes: Int?): ViajeEntity {
            check(!fallarEscritura)
            val original = obtener(id)?.takeIf { it.estado == EstadoViajeLocal.FINALIZADO }
                ?: throw OperacionViajeException("El viaje seleccionado no existe en el historial")
            return guardar(original.copy(
                origen = origen,
                destino = destino,
                peajes = peajes,
                costoProvisional = costoProvisional(original.vehiculo, checkNotNull(original.distancia), peajes)
            ))
        }

        private fun guardar(viaje: ViajeEntity): ViajeEntity {
            viajes.value = viajes.value.map { if (it.id == viaje.id) viaje else it }
            return viaje
        }
    }
}
