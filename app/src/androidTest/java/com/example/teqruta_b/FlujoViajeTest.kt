package com.example.teqruta_b

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.content.Context
import androidx.room.Room
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.AnnotatedString
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso.pressBack
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.teqruta_b.data.local.AppDatabase
import com.example.teqruta_b.data.repository.RoomViajeRepository
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runner.RunWith
import org.junit.runners.model.Statement
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class FlujoViajeTest {
    val compose = createAndroidComposeRule<MainActivity>()

    private val baseAislada = TestRule { base, _ ->
        object : Statement() {
            override fun evaluate() {
                val contexto = ApplicationProvider.getApplicationContext<Context>()
                val nombre = "flujo-${UUID.randomUUID()}.db"
                val db = Room.databaseBuilder(contexto, AppDatabase::class.java, nombre).build()
                MainActivity.repositorioPruebas = RoomViajeRepository(db)
                try {
                    base.evaluate()
                } finally {
                    MainActivity.repositorioPruebas = null
                    db.close()
                    contexto.deleteDatabase(nombre)
                }
            }
        }
    }

    @get:Rule
    val reglas: RuleChain = RuleChain.outerRule(baseAislada).around(compose)

    @Test
    fun validaCamposDeInicioYPermiteLimpiarFormulario() {
        pulsar("Iniciar Viaje")
        comprobarError("El nombre del técnico es obligatorio")
        comprobarError("El punto de origen es obligatorio")

        completarInicio()
        pulsar("Limpiar Campos")

        listOf("inicio_tecnico", "inicio_matricula", "inicio_origen", "inicio_destino", "inicio_odometro")
            .forEach { comprobarValor(it, "") }
        compose.onNodeWithText("El punto de origen es obligatorio", useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun cambiaPestanasYConservaElViajeActivo() {
        iniciarViaje()
        escribir("viaje_odometro_final", "1025")
        escribir("viaje_peajes", "2000")

        pestana("Historial").performClick().assertIsSelected()
        compose.onNodeWithText("Historial de Viajes (0)").assertIsDisplayed()
        pulsarInicioYComprobar("Continuar Viaje en Curso")
        compose.onNodeWithText("Continuar Viaje en Curso").assertIsDisplayed()
        pestana("Viaje").performClick().assertIsSelected()

        comprobarViajeActivo()
    }

    @Test
    fun validaElCierreYMuestraElResumenCalculado() {
        iniciarViaje()
        escribir("viaje_odometro_final", "999")
        escribir("viaje_peajes", "-1")
        pulsar("Finalizar Viaje y Calcular")
        comprobarError(
            "El kilometraje final debe ser mayor o igual al inicial (1000 Kms)"
        )
        comprobarError("El monto de peajes no puede ser negativo")

        finalizarViaje()
        comprobarTextoDesplazable("Resumen del Traslado")
        comprobarTextoDesplazable("Distancia: 25 Kms")
        comprobarTextoDesplazable("Costo Total: \$5750")
    }

    @Test
    fun consultaElDetalleDesdeElHistorial() {
        abrirDetalle()

        comprobarTextoDesplazable("Identificador (ID):")
        comprobarTextoDesplazable("Origen: Concepción")
        comprobarTextoDesplazable("Destino: Hospital Regional")
        comprobarTextoDesplazable("Kilometraje Inicial: 1000 Kms")
        comprobarTextoDesplazable("Kilometraje Final: 1025 Kms")
        comprobarTextoDesplazable("Costo Total: \$5750")
    }

    @Test
    fun guardaLaEdicionYActualizaElDetalleYElHistorial() {
        abrirEdicion()
        editarBorrador()
        pulsar("Guardar Cambios")

        comprobarTextoDesplazable("Origen: Talcahuano")
        comprobarTextoDesplazable("Destino: Clínica Biobío")
        comprobarTextoDesplazable("Peajes: \$3500")
        comprobarTextoDesplazable("Costo Total: \$7250")
        pestana("Historial").performClick()
        esperarTexto("Historial de Viajes (1)")
        esperarTexto("Destino: Clínica Biobío")
        compose.onNodeWithText("Historial de Viajes (1)").assertIsDisplayed()
        compose.onNode(hasClickAction() and hasText("Destino: Clínica Biobío")).assertIsDisplayed()
    }

    @Test
    fun cancelarEdicionConservaLosDatosGuardados() {
        abrirEdicion()
        editarBorrador()
        pulsar("Cancelar")

        comprobarTextoDesplazable("Origen: Concepción")
        comprobarTextoDesplazable("Destino: Hospital Regional")
        comprobarTextoDesplazable("Peajes: \$2000")
        comprobarTextoDesplazable("Costo Total: \$5750")
    }

    @Test
    fun conservaElViajeActivoAlRotar() {
        iniciarViaje()
        escribir("viaje_odometro_final", "1025")
        escribir("viaje_peajes", "2000")

        rotarPantalla()

        comprobarViajeActivo()
    }

    @Test
    fun conservaElBorradorDeEdicionAlRotar() {
        abrirEdicion()
        editarBorrador()
        comprobarBorrador()

        rotarPantalla()

        comprobarBorrador()
        pulsar("Cancelar")
        comprobarTextoDesplazable("Costo Total: \$5750")
    }

    @Test
    fun iniciaOtroTrasladoSinPerderElHistorial() {
        iniciarViaje()
        finalizarViaje()
        pulsar("Iniciar Nuevo Traslado")

        comprobarValor("inicio_tecnico", "")
        comprobarValor("inicio_odometro", "")
        completarInicio(tecnico = "Luis Soto")
        pulsar("Iniciar Viaje")
        comprobarTextoDesplazable("Técnico: Luis Soto")

        pestana("Historial").performClick()
        esperarTexto("Historial de Viajes (1)")
        compose.onNodeWithText("Historial de Viajes (1)").assertIsDisplayed()
        compose.onNode(hasClickAction() and hasText("Destino: Hospital Regional")).assertIsDisplayed()
    }

    @Test
    fun vuelvePorElBackStackSinPerderViajesNiCompartirBorradores() {
        iniciarViaje()
        finalizarViaje()
        pulsar("Iniciar Nuevo Traslado")
        completarInicio(tecnico = "Luis Soto", destino = "Hospital Las Higueras")
        pulsar("Iniciar Viaje")
        finalizarViaje()

        repeat(3) {
            pulsarInicioYComprobar("Ver Resumen")
            compose.onNodeWithText("TeqRuta - Registro").assertIsDisplayed()
            pestana("Viaje").performClick().assertIsSelected()
            comprobarTextoDesplazable("Resumen del Traslado")
            pestana("Historial").performClick().assertIsSelected()
            esperarTexto("Historial de Viajes (2)")
            compose.onNodeWithText("Historial de Viajes (2)").assertIsDisplayed()
        }

        compose.onNode(hasClickAction() and hasText("Destino: Hospital Regional")).performClick()
        pulsar("Editar Viaje")
        compose.onNodeWithText("TeqRuta - Edición").assertIsDisplayed()
        seleccionarDestino("edicion_destino", "Clínica Biobío")
        comprobarValor("edicion_destino", "Clínica Biobío")

        pressBack()
        compose.onNodeWithText("TeqRuta - Detalle").assertIsDisplayed()
        comprobarTextoDesplazable("Destino: Hospital Regional")
        comprobarTextoDesplazable("Costo Total: \$5750")
        pressBack()
        pestana("Historial").assertIsSelected()
        compose.onNodeWithText("Historial de Viajes (2)").assertIsDisplayed()

        compose.onNode(hasClickAction() and hasText("Destino: Hospital Las Higueras")).performClick()
        pulsar("Editar Viaje")
        comprobarValor("edicion_destino", "Hospital Las Higueras")
        pressBack()
        compose.onNodeWithText("TeqRuta - Detalle").assertIsDisplayed()
        comprobarTextoDesplazable("Técnico: Luis Soto")
        pressBack()
        pestana("Historial").assertIsSelected()
        compose.onNodeWithText("Historial de Viajes (2)").assertIsDisplayed()
        pressBack()
        pestana("Inicio").assertIsSelected()
        compose.onNodeWithText("TeqRuta - Registro").assertIsDisplayed()
    }

    private fun completarInicio(tecnico: String = "Ana Torres", destino: String = "Hospital Regional") {
        escribir("inicio_tecnico", tecnico)
        escribir("inicio_matricula", "ABCD12")
        escribir("inicio_origen", "Concepción")
        seleccionarDestino("inicio_destino", destino)
        escribir("inicio_odometro", "1000")
    }

    private fun iniciarViaje() {
        completarInicio()
        pulsar("Iniciar Viaje")
        esperarTexto("Viaje en Curso")
    }

    private fun finalizarViaje() {
        escribir("viaje_odometro_final", "1025")
        escribir("viaje_peajes", "2000")
        pulsar("Finalizar Viaje y Calcular")
        esperarTexto("Resumen del Traslado")
    }

    private fun abrirDetalle() {
        iniciarViaje()
        finalizarViaje()
        pulsar("Ver Historial")
        esperarTexto("Historial de Viajes (1)")
        compose.onNodeWithText("Historial de Viajes (1)").assertIsDisplayed()
        compose.onNode(hasClickAction() and hasText("Destino: Hospital Regional")).performClick()
    }

    private fun abrirEdicion() {
        abrirDetalle()
        pulsar("Editar Viaje")
    }

    private fun editarBorrador() {
        escribir("edicion_origen", "Talcahuano")
        seleccionarDestino("edicion_destino", "Clínica Biobío")
        escribir("edicion_peajes", "3500")
    }

    private fun comprobarBorrador() {
        comprobarValor("edicion_origen", "Talcahuano")
        comprobarValor("edicion_destino", "Clínica Biobío")
        comprobarValor("edicion_peajes", "3500")
    }

    private fun comprobarViajeActivo() {
        comprobarTextoDesplazable("Técnico: Ana Torres")
        comprobarTextoDesplazable("Destino: Hospital Regional")
        comprobarTextoDesplazable("Kilometraje inicial: 1000 Kms")
        comprobarValor("viaje_odometro_final", "1025")
        comprobarValor("viaje_peajes", "2000")
    }

    private fun rotarPantalla() {
        val escenario = compose.activityRule.scenario
        var orientacionEsperada = Configuration.ORIENTATION_LANDSCAPE
        lateinit var actividadAnterior: MainActivity
        escenario.onActivity { actividad ->
            actividadAnterior = actividad
            val estabaHorizontal =
                actividad.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
            orientacionEsperada = if (estabaHorizontal) {
                Configuration.ORIENTATION_PORTRAIT
            } else {
                Configuration.ORIENTATION_LANDSCAPE
            }
            actividad.requestedOrientation = if (estabaHorizontal) {
                ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            } else {
                ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            }
        }

        compose.waitUntil(timeoutMillis = 10_000) {
            var recreadaEnNuevaOrientacion = false
            escenario.onActivity { actividad ->
                recreadaEnNuevaOrientacion = actividad !== actividadAnterior &&
                    actividad.resources.configuration.orientation == orientacionEsperada
            }
            recreadaEnNuevaOrientacion
        }
    }

    private fun campo(etiqueta: String) = compose.onNodeWithTag(etiqueta)

    private fun pestana(nombre: String): SemanticsNodeInteraction {
        val selector = hasClickAction() and hasText(nombre, substring = false, ignoreCase = false)
        compose.onAllNodes(selector).assertCountEquals(1)
        return compose.onNode(selector)
    }

    private fun pulsarInicioYComprobar(componenteEsperado: String) {
        var etapa = "inyección del clic"
        try {
            pestana("Inicio").performClick()
            etapa = "espera de inactividad de Compose tras el clic"
            compose.waitForIdle()
            etapa = "comprobación del destino con Compose inactivo"
            pestana("Inicio").assertIsSelected()
            compose.onNodeWithText("TeqRuta - Registro").assertIsDisplayed()
            compose.onNodeWithText("TeqRuta - Iniciar Traslado").assertIsDisplayed()
            compose.onNodeWithText(componenteEsperado).assertIsDisplayed()
        } catch (fallo: AssertionError) {
            throw AssertionError(diagnosticarClicInicio(etapa, componenteEsperado), fallo)
        } catch (fallo: RuntimeException) {
            throw AssertionError(diagnosticarClicInicio(etapa, componenteEsperado), fallo)
        }
    }

    private fun diagnosticarClicInicio(etapa: String, componenteEsperado: String): String {
        // Capturar el fallo del clic físico antes de probar el callback semántico.
        val estadoTrasClic = capturarNavegacion(componenteEsperado)
        val arbol = runCatching { compose.onRoot(useUnmergedTree = true).printToString(maxDepth = 7) }
            .getOrElse { "Árbol no disponible: ${it.message}" }
        val pruebaSemantica = runCatching {
            var aceptado: Boolean? = null
            pestana("Inicio").performSemanticsAction(SemanticsActions.OnClick) { accion ->
                aceptado = accion()
            }
            compose.waitForIdle()
            "OnClick devolvió $aceptado. ${capturarNavegacion(componenteEsperado)}"
        }.getOrElse { "No se pudo completar OnClick: ${it.message}" }

        return """
            |Falló el clic en Inicio durante: $etapa.
            |Estado del clic original: $estadoTrasClic
            |Jerarquía sin fusionar tras el clic original:
            |$arbol
            |Sonda semántica posterior al fallo: $pruebaSemantica
        """.trimMargin()
    }

    private fun capturarNavegacion(componenteEsperado: String): String = runCatching {
        val titulos = listOf(
            "TeqRuta - Registro", "TeqRuta - Traslado", "TeqRuta - Historial",
            "TeqRuta - Detalle", "TeqRuta - Edición", "TeqRuta"
        ).filter { compose.onNodeWithText(it).isDisplayed() }
        val componentes = listOf(
            "TeqRuta - Iniciar Traslado", componenteEsperado, "Viaje en Curso",
            "Resumen del Traslado", "Historial de Viajes (0)", "Historial de Viajes (2)"
        )
            .associateWith { compose.onNodeWithText(it).isDisplayed() }
        val seleccion = listOf("Inicio", "Viaje", "Historial").associateWith { nombre ->
            pestana(nombre).fetchSemanticsNode().config.getOrNull(SemanticsProperties.Selected)
        }
        "TopAppBar visible=$titulos, componentes visibles=$componentes, Selected=$seleccion"
    }.getOrElse { "Estado semántico no disponible: ${it.message}" }

    private fun escribir(etiqueta: String, valor: String) {
        esperarNodo(hasTestTag(etiqueta) and isEnabled())
        campo(etiqueta).performScrollTo().performTextReplacement(valor)
    }

    private fun comprobarValor(etiqueta: String, valor: String) {
        esperarNodo(hasTestTag(etiqueta))
        campo(etiqueta).performScrollTo().assert(
            SemanticsMatcher.expectValue(
                SemanticsProperties.EditableText,
                AnnotatedString(valor)
            )
        )
    }

    private fun seleccionarDestino(etiqueta: String, destino: String) {
        esperarNodo(hasTestTag(etiqueta) and isEnabled())
        campo(etiqueta).performScrollTo().performClick()
        compose.onNode(hasClickAction() and hasText(destino)).performClick()
    }

    private fun pulsar(texto: String) {
        val selector = hasClickAction() and hasText(texto)
        esperarNodo(selector and isEnabled())
        compose.onNode(selector).performScrollTo().performClick()
    }

    private fun comprobarTextoDesplazable(texto: String) {
        esperarTexto(texto)
        compose.onNodeWithText(texto).performScrollTo().assertIsDisplayed()
    }

    private fun esperarTexto(texto: String) = esperarNodo(hasText(texto))

    private fun esperarNodo(selector: SemanticsMatcher) {
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodes(selector).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun comprobarError(texto: String) {
        compose.onNodeWithText(texto, useUnmergedTree = true).assertExists()
    }
}
