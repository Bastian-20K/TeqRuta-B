package com.example.teqruta_b.ui.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import com.example.teqruta_b.model.EstadoViaje
import com.example.teqruta_b.model.IconoVolver
import com.example.teqruta_b.model.NavegacionItem
import com.example.teqruta_b.ui.screen.*
import com.example.teqruta_b.viewmodel.ViajeViewModel
import com.example.teqruta_b.viewmodel.BoletaViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppNavigation(
    viajeViewModel: ViajeViewModel,
    boletaViewModel: BoletaViewModel? = null,
    controlesSesion: @Composable () -> Unit = {}
) {
    val navController = rememberNavController()
    val estado by viajeViewModel.estado.collectAsState()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val rutaActual = navBackStackEntry?.destination?.route ?: "inicio"

    val itemsNavegacion = listOf(
        NavegacionItem.Inicio,
        NavegacionItem.Viaje,
        NavegacionItem.Historial
    )

    val esPantallaDetalleOEditar = rutaActual.startsWith("detalle") || rutaActual.startsWith("editar")

    val tituloTopBar = when {
        rutaActual == "inicio" -> "TeqRuta - Registro"
        rutaActual == "viaje" -> "TeqRuta - Traslado"
        rutaActual == "historial" -> "TeqRuta - Historial"
        rutaActual.startsWith("detalle") -> "TeqRuta - Detalle"
        rutaActual.startsWith("editar") -> "TeqRuta - Edición"
        else -> "TeqRuta"
    }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = { Text(tituloTopBar) },
                    navigationIcon = {
                        if (esPantallaDetalleOEditar) {
                            IconButton(
                                enabled = !estado.isLoading,
                                onClick = { navController.popBackStack() }
                            ) {
                                Icon(
                                    imageVector = IconoVolver,
                                    contentDescription = "Volver"
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                )
                controlesSesion()
                if (estado.isLoading) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
        },
        bottomBar = {
            NavigationBar {
                itemsNavegacion.forEach { item ->
                    val selected = rutaActual == item.ruta
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            if (rutaActual != item.ruta) {
                                val inicioId = navController.graph.findStartDestination().id
                                if (item.ruta == NavegacionItem.Inicio.ruta) {
                                    navController.popBackStack(
                                        destinationId = inicioId,
                                        inclusive = false,
                                        saveState = true
                                    )
                                } else {
                                    navController.navigate(item.ruta) {
                                        popUpTo(inicioId) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            }
                        },
                        icon = { Icon(imageVector = item.icono, contentDescription = item.titulo) },
                        label = { Text(item.titulo) }
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = "inicio",
            modifier = Modifier.padding(innerPadding)
        ) {
            composable("inicio") {
                InicioViajeScreen(navController = navController, viewModel = viajeViewModel)
            }

            composable("viaje") {
                if (estado.isRestoring) {
                    Text(
                        estado.errorPersistencia ?: "Recuperando el viaje guardado…",
                        modifier = Modifier.padding(16.dp)
                    )
                    return@composable
                }
                when (estado.estadoViaje) {
                    EstadoViaje.EN_CURSO -> ViajeEnCursoScreen(viewModel = viajeViewModel)
                    EstadoViaje.FINALIZADO -> Column {
                        Text(
                            "Costo provisional",
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelMedium
                        )
                        estado.estadoSincronizacion?.let {
                            Text(it, Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.labelMedium)
                        }
                        estado.errorSincronizacion?.let {
                            Text(it, Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.error)
                        }
                        ResumenViajeScreen(navController = navController, viewModel = viajeViewModel)
                    }
                    EstadoViaje.NO_INICIADO -> {
                        Surface(modifier = Modifier.padding(16.dp)) {
                            Card(
                                modifier = Modifier.padding(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                androidx.compose.foundation.layout.Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("No tienes un viaje activo en este momento.", style = MaterialTheme.typography.titleMedium)
                                    Text("Puedes registrar un nuevo traslado desde la pestaña Inicio.")
                                    Button(
                                        onClick = { navController.navigate("inicio") },
                                        modifier = Modifier.padding(top = 8.dp)
                                    ) {
                                        Text("Iniciar Nuevo Traslado")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            composable("historial") {
                HistorialViajesScreen(navController = navController, viewModel = viajeViewModel)
            }

            composable(
                route = "detalle/{viajeId}",
                arguments = listOf(navArgument("viajeId") { type = NavType.StringType })
            ) { backStackEntry ->
                val viajeId = backStackEntry.arguments?.getString("viajeId") ?: ""
                DetalleViajeScreen(
                    viajeId = viajeId,
                    navController = navController,
                    viewModel = viajeViewModel,
                    boletaViewModel = boletaViewModel
                )
            }

            composable(
                route = "editar/{viajeId}",
                arguments = listOf(navArgument("viajeId") { type = NavType.StringType })
            ) { backStackEntry ->
                val viajeId = backStackEntry.arguments?.getString("viajeId") ?: ""
                EditarViajeScreen(
                    viajeId = viajeId,
                    navController = navController,
                    viewModel = viajeViewModel
                )
            }
        }
    }
}
