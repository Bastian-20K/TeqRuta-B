package com.example.teqruta_b.ui.screen

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.example.teqruta_b.viewmodel.ViajeViewModel

@Composable
fun ResumenViajeScreen(
    navController: NavController,
    viewModel: ViajeViewModel
) {
    val estado by viewModel.estado.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Traslado Finalizado",
            style = MaterialTheme.typography.headlineMedium
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("Resumen del Traslado", style = MaterialTheme.typography.titleMedium)
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Text("Técnico: ${estado.tecnico}")
                Text("Matrícula: ${estado.matricula}")
                Text("Vehículo: ${estado.vehiculo}")
                Text("Origen: ${estado.origen}")
                Text("Destino: ${estado.destino}")
                Text("Horario: ${estado.horaInicio} - ${estado.horaFin}")
                Text("Kilometraje: ${estado.odometroInicio} Kms -> ${estado.odometroFin} Kms")
                Text("Distancia: ${estado.distanciaRecorrida ?: 0} Kms")
                Text("Peajes: $${if (estado.peajes.isBlank()) "0" else estado.peajes}")
                Text("Costo Total: $${estado.costoTotal ?: 0}", style = MaterialTheme.typography.headlineSmall)
            }
        }

        Button(
            onClick = { navController.navigate("historial") },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Ver Historial")
        }

        OutlinedButton(
            onClick = {
                if (estado.id.isNotEmpty()) {
                    navController.navigate("editar/${estado.id}")
                }
            },
            enabled = estado.id.isNotEmpty(),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Editar Este Viaje")
        }

        Button(
            onClick = {
                viewModel.iniciarNuevoViaje()
                navController.navigate("inicio")
            },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
        ) {
            Text("Iniciar Nuevo Traslado")
        }
    }
}
