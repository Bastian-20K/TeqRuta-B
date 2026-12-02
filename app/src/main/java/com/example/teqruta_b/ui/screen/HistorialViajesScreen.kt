package com.example.teqruta_b.ui.screen

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.example.teqruta_b.viewmodel.ViajeViewModel

@Composable
fun HistorialViajesScreen(
    navController: NavController,
    viewModel: ViajeViewModel
) {
    val historial by viewModel.historial.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            text = "Historial de Viajes (${historial.size})",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(bottom = 12.dp)
        )

        if (historial.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No hay viajes finalizados en el historial.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(
                    items = historial,
                    key = { it.id }
                ) { viaje ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { navController.navigate("detalle/${viaje.id}") },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(text = "Destino: ${viaje.destino}", style = MaterialTheme.typography.titleMedium)
                            Text(text = "Origen: ${viaje.origen}", style = MaterialTheme.typography.bodyMedium)
                            Text(text = "Técnico: ${viaje.tecnico} | Matrícula: ${viaje.matricula}", style = MaterialTheme.typography.bodySmall)
                            Text(text = "Horario: ${viaje.horaInicio} - ${viaje.horaFin}", style = MaterialTheme.typography.bodySmall)
                            Text(text = "Distancia: ${viaje.distanciaRecorrida} Kms | Costo: $${viaje.costoTotal}", style = MaterialTheme.typography.titleSmall)
                            viaje.estadoSincronizacion?.let { Text(it, style = MaterialTheme.typography.labelMedium) }
                        }
                    }
                }
            }
        }
    }
}
