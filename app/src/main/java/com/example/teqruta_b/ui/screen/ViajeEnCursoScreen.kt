package com.example.teqruta_b.ui.screen

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.teqruta_b.model.EstadoViaje
import com.example.teqruta_b.viewmodel.ViajeViewModel

@Composable
fun ViajeEnCursoScreen(
    viewModel: ViajeViewModel
) {
    val estado by viewModel.estado.collectAsState()
    val puedeFinalizar = estado.estadoViaje == EstadoViaje.EN_CURSO && !estado.isLoading

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Viaje en Curso",
            style = MaterialTheme.typography.headlineMedium
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(text = "Técnico: ${estado.tecnico}", style = MaterialTheme.typography.bodyLarge)
                Text(text = "Matrícula: ${estado.matricula}", style = MaterialTheme.typography.bodyLarge)
                Text(text = "Origen: ${estado.origen}", style = MaterialTheme.typography.bodyLarge)
                Text(text = "Destino: ${estado.destino}", style = MaterialTheme.typography.bodyLarge)
                Text(text = "Vehículo: ${estado.vehiculo}", style = MaterialTheme.typography.bodyLarge)
                Text(text = "Hora de inicio: ${estado.horaInicio}", style = MaterialTheme.typography.bodyLarge)
                Text(text = "Kilometraje inicial: ${estado.odometroInicio} Kms", style = MaterialTheme.typography.bodyLarge)
            }
        }

        OutlinedTextField(
            value = estado.odometroFin,
            onValueChange = viewModel::onOdometroFinChange,
            label = { Text("Kilometraje Final") },
            enabled = puedeFinalizar,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            isError = estado.errores.odometroFin != null,
            supportingText = {
                estado.errores.odometroFin?.let {
                    Text(text = it, color = MaterialTheme.colorScheme.error)
                }
            },
            modifier = Modifier.testTag("viaje_odometro_final").fillMaxWidth()
        )

        OutlinedTextField(
            value = estado.peajes,
            onValueChange = viewModel::onPeajesChange,
            label = { Text("Gasto en Peajes ($)") },
            enabled = puedeFinalizar,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            isError = estado.errores.peajes != null,
            supportingText = {
                estado.errores.peajes?.let {
                    Text(text = it, color = MaterialTheme.colorScheme.error)
                }
            },
            modifier = Modifier.testTag("viaje_peajes").fillMaxWidth()
        )

        estado.estadoSincronizacion?.let { Text(it, style = MaterialTheme.typography.labelMedium) }
        estado.errorSincronizacion?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        estado.errorPersistencia?.let {
            Text(text = it, color = MaterialTheme.colorScheme.error)
        }

        Button(
            onClick = { viewModel.finalizarViaje() },
            enabled = puedeFinalizar,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Finalizar Viaje y Calcular")
        }
    }
}
