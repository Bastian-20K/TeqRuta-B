package com.example.teqruta_b

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.teqruta_b.data.local.AppDatabase
import com.example.teqruta_b.data.remoto.IntegracionTeqRuta
import com.example.teqruta_b.data.repository.RoomViajeRepository
import com.example.teqruta_b.data.repository.BoletaRepository
import com.example.teqruta_b.data.repository.ViajeRepository
import com.example.teqruta_b.ui.navigation.AppNavigation
import com.example.teqruta_b.ui.screen.IniciarSesionScreen
import com.example.teqruta_b.ui.theme.TeqRutaBTheme
import com.example.teqruta_b.viewmodel.ViajeViewModel
import com.example.teqruta_b.viewmodel.BoletaViewModel
import kotlinx.coroutines.delay
import java.io.File

class MainActivity : ComponentActivity() {
    companion object {
        // La regla instrumentada lo asigna antes de lanzar la actividad y lo limpia al terminar.
        @Volatile
        internal var repositorioPruebas: ViajeRepository? = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TeqRutaBTheme {
                val pruebas = repositorioPruebas
                if (pruebas != null) {
                    val factory = remember(pruebas) {
                        viewModelFactory { initializer { ViajeViewModel(pruebas) } }
                    }
                    AppNavigation(viewModel(factory = factory))
                } else {
                    TeqRutaConSesion(remember { IntegracionTeqRuta.obtener(applicationContext) })
                }
            }
        }
    }
}

@Composable
private fun TeqRutaConSesion(integracion: IntegracionTeqRuta) {
    val contexto = LocalContext.current.applicationContext
    val sesion by integracion.sesion.estado.collectAsState()
    val cuenta = sesion.cuenta
    if (cuenta == null) {
        IniciarSesionScreen(integracion)
        return
    }

    key(cuenta.propietario, sesion.ciclo) {
        var renovar by remember { mutableStateOf(false) }
        val enCurso by integracion.enCurso.collectAsState()
        val dao = remember(integracion) { integracion.db.viajes() }
        val sinPropietario by remember(dao) { dao.contarSinPropietario() }.collectAsState(0)
        val factory = remember(cuenta.propietario) {
            viewModelFactory {
                initializer {
                    ViajeViewModel(RoomViajeRepository(integracion.db, cuenta.propietario) {
                        integracion.encolar(cuenta.propietario)
                    })
                }
            }
        }
        val factoryBoleta = remember(cuenta.propietario) {
            viewModelFactory {
                initializer {
                    BoletaViewModel(BoletaRepository(
                        integracion.db,
                        cuenta.propietario,
                        File(contexto.filesDir, "boletas")
                    ) { integracion.encolar(cuenta.propietario) }) { viajeId ->
                        integracion.descargarBoleta(cuenta.propietario, viajeId)
                    }
                }
            }
        }
        val viajes: ViajeViewModel = viewModel(
            key = "viajes:${cuenta.propietario}:${sesion.ciclo}",
            factory = factory
        )
        val boletas: BoletaViewModel = viewModel(
            key = "boletas:${cuenta.propietario}:${sesion.ciclo}",
            factory = factoryBoleta
        )
        val venceUtc = sesion.venceUtc
        LaunchedEffect(venceUtc) {
            if (venceUtc != null) {
                runCatching { integracion.encolar(cuenta.propietario) }
                delay((venceUtc - System.currentTimeMillis()).coerceAtLeast(0))
                integracion.sesion.comprobarVencimiento()
            }
        }
        AppNavigation(viajes, boletas) {
            Column(Modifier.padding(horizontal = 16.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        cuenta.usuario,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelMedium
                    )
                    if (venceUtc == null) {
                        TextButton(onClick = { renovar = true }) { Text("Reautenticar") }
                    } else {
                        TextButton(
                            enabled = enCurso != cuenta.propietario,
                            onClick = { runCatching { integracion.encolar(cuenta.propietario) } }
                        ) { Text("Sincronizar") }
                    }
                    TextButton(onClick = integracion::cerrarSesion) { Text("Salir") }
                }
                if (enCurso == cuenta.propietario) {
                    Text("Sincronizando viajes…", style = MaterialTheme.typography.labelMedium)
                } else if (venceUtc == null) {
                    Text("Modo local. Renueva la sesión para sincronizar.", style = MaterialTheme.typography.labelMedium)
                }
                if (sinPropietario > 0) {
                    Text(
                        "Viajes anteriores sin cuenta verificada: $sinPropietario. Conservados en el dispositivo.",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }
        if (renovar) IniciarSesionScreen(integracion, cuenta) { renovar = false }
    }
}

@Composable
fun Greeting(name: String, modifier: Modifier = Modifier) {
    Text(
        text = "Hello $name!",
        modifier = modifier
    )
}

@Preview(showBackground = true)
@Composable
fun GreetingPreview() {
    TeqRutaBTheme {
        Greeting("Android")
    }
}
