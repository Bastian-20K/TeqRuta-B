package com.example.teqruta_b.ui.screen

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.example.teqruta_b.viewmodel.ViajeViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditarViajeScreen(
    viajeId: String,
    navController: NavController,
    viewModel: ViajeViewModel
) {
    val consulta by remember(viewModel, viajeId) { viewModel.observarViaje(viajeId) }
        .collectAsState(initial = null)
    val estado by viewModel.estado.collectAsState()
    val edicionGuardada by viewModel.edicionGuardada.collectAsState()
    var esperaEdicion by rememberSaveable(viajeId) { mutableStateOf(false) }
    val viaje = consulta?.getOrNull()

    LaunchedEffect(esperaEdicion, estado.isLoading, edicionGuardada) {
        if (esperaEdicion && !viewModel.estado.value.isLoading) {
            esperaEdicion = false
            if (viewModel.edicionGuardada.value == viajeId) {
                viewModel.consumirEdicionGuardada(viajeId)
                val entrada = navController.currentBackStackEntry
                if (entrada?.destination?.route == "editar/{viajeId}" &&
                    entrada.arguments?.getString("viajeId") == viajeId
                ) {
                    navController.popBackStack()
                }
            }
        }
    }

    if (consulta == null) {
        CircularProgressIndicator(modifier = Modifier.padding(16.dp))
        return
    }

    if (viaje == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("Error", style = MaterialTheme.typography.headlineMedium)
            Text(
                if (consulta?.isFailure == true) "No se pudo leer el viaje guardado."
                else "El viaje a editar no se encuentra registrado."
            )
            Button(onClick = { navController.popBackStack() }) {
                Text("Volver")
            }
        }
        return
    }

    var origen by rememberSaveable(viajeId) { mutableStateOf(viaje.origen) }
    var destino by rememberSaveable(viajeId) { mutableStateOf(viaje.destino) }
    var peajes by rememberSaveable(viajeId) { mutableStateOf(viaje.peajes) }
    var menuExpandido by remember { mutableStateOf(false) }

    val clinicas = listOf("Hospital Regional", "Sanatorio Alemán", "Clínica Biobío", "Hospital Las Higueras", "Clínica Andes Salud")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Editar Registro de Viaje",
            style = MaterialTheme.typography.headlineMedium
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text("Técnico: ${viaje.tecnico} | Matrícula: ${viaje.matricula}")
                Text("Horario original: ${viaje.horaInicio} - ${viaje.horaFin}")
                Text("Distancia original: ${viaje.distanciaRecorrida} Kms (${viaje.vehiculo})")
            }
        }

        OutlinedTextField(
            value = origen,
            onValueChange = { origen = it; viewModel.limpiarErrorPersistencia() },
            enabled = !estado.isLoading,
            label = { Text("Lugar de Origen") },
            modifier = Modifier.testTag("edicion_origen").fillMaxWidth()
        )

        ExposedDropdownMenuBox(
            expanded = menuExpandido && !estado.isLoading,
            onExpandedChange = { if (!estado.isLoading) menuExpandido = !menuExpandido }
        ) {
            OutlinedTextField(
                value = destino,
                onValueChange = {},
                readOnly = true,
                enabled = !estado.isLoading,
                label = { Text("Clínica u Hospital Destino") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = menuExpandido) },
                modifier = Modifier.testTag("edicion_destino")
                    .menuAnchor()
                    .fillMaxWidth()
            )
            ExposedDropdownMenu(
                expanded = menuExpandido && !estado.isLoading,
                onDismissRequest = { menuExpandido = false }
            ) {
                clinicas.forEach { seleccion ->
                    DropdownMenuItem(
                        text = { Text(seleccion) },
                        onClick = {
                            destino = seleccion
                            menuExpandido = false
                            viewModel.limpiarErrorPersistencia()
                        }
                    )
                }
            }
        }

        OutlinedTextField(
            value = peajes,
            onValueChange = { peajes = it; viewModel.limpiarErrorPersistencia() },
            enabled = !estado.isLoading,
            label = { Text("Gasto en Peajes ($)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.testTag("edicion_peajes").fillMaxWidth()
        )

        estado.errorPersistencia?.let { msg ->
            Text(
                text = msg,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { navController.popBackStack() },
                enabled = !estado.isLoading,
                modifier = Modifier.weight(1f)
            ) {
                Text("Cancelar")
            }

            Button(
                onClick = {
                    if (viewModel.actualizarViajeHistorial(viajeId, origen, destino, peajes)) {
                        esperaEdicion = true
                    }
                },
                enabled = !estado.isLoading && !estado.isRestoring,
                modifier = Modifier.weight(1f)
            ) {
                Text("Guardar Cambios")
            }
        }
    }
}
