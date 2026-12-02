package com.example.teqruta_b.ui.screen

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.example.teqruta_b.viewmodel.ViajeViewModel

@Composable
fun DetalleViajeScreen(
    viajeId: String,
    navController: NavController,
    viewModel: ViajeViewModel
) {
    val consulta by remember(viewModel, viajeId) { viewModel.observarViaje(viajeId) }
        .collectAsState(initial = null)
    val viaje = consulta?.getOrNull()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Detalle del Traslado",
            style = MaterialTheme.typography.headlineMedium
        )

        if (consulta == null) {
            CircularProgressIndicator()
        } else if (viaje == null) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
            ) {
                Text(
                    text = if (consulta?.isFailure == true) {
                        "No se pudo leer el viaje guardado."
                    } else {
                        "El viaje solicitado no existe o no fue encontrado."
                    },
                    modifier = Modifier.padding(16.dp),
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
            Button(
                onClick = { navController.popBackStack() },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Volver al Historial")
            }
        } else {
            Card(
                modifier = Modifier.fillMaxWidth(),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(text = "Identificador (ID):", style = MaterialTheme.typography.labelMedium)
                    Text(text = viaje.id, style = MaterialTheme.typography.bodySmall)
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text(text = "Técnico: ${viaje.tecnico}", style = MaterialTheme.typography.bodyLarge)
                    Text(text = "Matrícula: ${viaje.matricula}", style = MaterialTheme.typography.bodyLarge)
                    Text(text = "Vehículo: ${viaje.vehiculo}", style = MaterialTheme.typography.bodyLarge)
                    Text(text = "Origen: ${viaje.origen}", style = MaterialTheme.typography.bodyLarge)
                    Text(text = "Destino: ${viaje.destino}", style = MaterialTheme.typography.bodyLarge)
                    Text(text = "Horario: ${viaje.horaInicio} - ${viaje.horaFin}", style = MaterialTheme.typography.bodyLarge)
                    Text(text = "Kilometraje Inicial: ${viaje.odometroInicio} Kms", style = MaterialTheme.typography.bodyLarge)
                    Text(text = "Kilometraje Final: ${viaje.odometroFin} Kms", style = MaterialTheme.typography.bodyLarge)
                    Text(text = "Distancia Recorrida: ${viaje.distanciaRecorrida} Kms", style = MaterialTheme.typography.bodyLarge)
                    Text(text = "Peajes: $${if (viaje.peajes.isBlank()) "0" else viaje.peajes}", style = MaterialTheme.typography.bodyLarge)
                    Text(text = "Costo Total: $${viaje.costoTotal}", style = MaterialTheme.typography.headlineSmall)
                    Text("Costo provisional", style = MaterialTheme.typography.labelMedium)
                    viaje.estadoSincronizacion?.let { Text(it, style = MaterialTheme.typography.labelMedium) }
                    viaje.errorSincronizacion?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            }

            Button(
                onClick = { navController.navigate("editar/${viaje.id}") },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Editar Viaje")
            }

            OutlinedButton(
                onClick = { navController.popBackStack() },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Volver")
            }
        }
    }
}
