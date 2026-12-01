package com.example.teqruta_b

import com.example.teqruta_b.model.EstadoViaje
import com.example.teqruta_b.model.ViajeUIState
import com.example.teqruta_b.viewmodel.ViajeViewModel
import org.junit.Assert.*
import org.junit.Test
import java.util.UUID

class ViajeViewModelTest {
    private val viewModel = ViajeViewModel()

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
        iniciar()
        val activo = viewModel.estado.value
        assertEquals(activo.id, UUID.fromString(activo.id).toString())
        assertFalse(viewModel.validarInicioViaje())
        assertEquals(activo, viewModel.estado.value)

        finalizar()
        val finalizado = viewModel.estado.value
        viewModel.finalizarViaje()

        assertEquals(EstadoViaje.FINALIZADO, finalizado.estadoViaje)
        assertEquals(activo.id, finalizado.id)
        assertEquals(listOf(finalizado), viewModel.historial.value)
        assertEquals(finalizado, viewModel.estado.value)
    }

    @Test
    fun ut05_editaViajeConservandoLosDatosOriginales() {
        iniciar()
        finalizar()
        val original = viewModel.historial.value.single()

        assertNull(
            viewModel.actualizarViajeHistorial(original.id, "Talcahuano", "Clínica Biobío", "3500")
        )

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

        val error = viewModel.actualizarViajeHistorial(
            activo.id, "Talcahuano", "Clínica Biobío", "3500"
        )

        assertEquals(
            "Editar un UUID ausente del historial debe rechazar la operación y conservar el viaje activo",
            Triple(true, activo, emptyList<ViajeUIState>()),
            Triple(error != null, viewModel.estado.value, viewModel.historial.value)
        )
    }

    private fun iniciar(vehiculo: String = "Empresa", odometro: String = "1000") {
        viewModel.onTecnicoChange("Ana Torres")
        viewModel.onMatriculaChange("ABCD12")
        viewModel.onOrigenChange("Concepción")
        viewModel.onDestinoChange("Hospital Regional")
        viewModel.onVehiculoChange(vehiculo)
        viewModel.onOdometroInicioChange(odometro)
        assertTrue(viewModel.validarInicioViaje())
    }

    private fun finalizar(odometro: String = "1025", peajes: String = "2000") {
        viewModel.onOdometroFinChange(odometro)
        viewModel.onPeajesChange(peajes)
        viewModel.finalizarViaje()
    }
}
