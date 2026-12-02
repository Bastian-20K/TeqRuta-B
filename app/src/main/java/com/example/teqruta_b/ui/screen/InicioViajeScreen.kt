package com.example.teqruta_b.ui.screen

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.example.teqruta_b.model.EstadoViaje
import com.example.teqruta_b.viewmodel.ViajeViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InicioViajeScreen(
    navController: NavController,
    viewModel: ViajeViewModel
) {
    val estado by viewModel.estado.collectAsState()

    var menuExpandido by remember { mutableStateOf(false) }
    var esperaInicio by rememberSaveable { mutableStateOf(false) }
    val clinicas = listOf("Hospital Regional", "Sanatorio Alemán", "Clínica Biobío", "Hospital Las Higueras", "Clínica Andes Salud")

    val estaEditable = estado.estadoViaje == EstadoViaje.NO_INICIADO &&
        !estado.isLoading && !estado.isRestoring
    val tieneViajeActivo = estado.estadoViaje == EstadoViaje.EN_CURSO
    val tieneViajeFinalizado = estado.estadoViaje == EstadoViaje.FINALIZADO

    LaunchedEffect(esperaInicio, estado.isLoading, estado.estadoViaje) {
        val resultado = viewModel.estado.value
        if (esperaInicio && !resultado.isLoading) {
            esperaInicio = false
            if (resultado.estadoViaje == EstadoViaje.EN_CURSO &&
                navController.currentDestination?.route == "inicio"
            ) {
                navController.navigate("viaje")
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "TeqRuta - Iniciar Traslado",
            style = MaterialTheme.typography.headlineMedium
        )

        estado.errorPersistencia?.let {
            Text(text = it, color = MaterialTheme.colorScheme.error)
        }
        if (estado.isRestoring) {
            if (estado.errorPersistencia == null) {
                CircularProgressIndicator()
            } else {
                OutlinedButton(onClick = viewModel::recuperarViajeActivo) {
                    Text("Reintentar")
                }
            }
        }

        // Banner de viaje en curso
        if (tieneViajeActivo) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "⚠️ Tienes un viaje en curso activo",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(text = "Destino: ${estado.destino}", style = MaterialTheme.typography.bodyMedium)
                    Button(
                        onClick = { navController.navigate("viaje") },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Continuar Viaje en Curso")
                    }
                }
            }
        }

        // Banner de viaje finalizado
        if (tieneViajeFinalizado) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "✅ Viaje finalizado recientemente",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(text = "Destino: ${estado.destino} | Distancia: ${estado.distanciaRecorrida} Kms", style = MaterialTheme.typography.bodyMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { navController.navigate("viaje") },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Ver Resumen")
                        }
                        Button(
                            onClick = { viewModel.iniciarNuevoViaje() },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Nuevo Traslado")
                        }
                    }
                }
            }
        }

        // Campo: Técnico
        OutlinedTextField(
            value = estado.tecnico,
            onValueChange = viewModel::onTecnicoChange,
            label = { Text("Nombre del Técnico") },
            enabled = estaEditable,
            isError = estado.errores.tecnico != null,
            supportingText = {
                estado.errores.tecnico?.let {
                    Text(text = it, color = MaterialTheme.colorScheme.error)
                }
            },
            modifier = Modifier.testTag("inicio_tecnico").fillMaxWidth()
        )

        // Campo: Matrícula
        OutlinedTextField(
            value = estado.matricula,
            onValueChange = viewModel::onMatriculaChange,
            label = { Text("Matrícula del Vehículo") },
            enabled = estaEditable,
            isError = estado.errores.matricula != null,
            supportingText = {
                estado.errores.matricula?.let {
                    Text(text = it, color = MaterialTheme.colorScheme.error)
                }
            },
            modifier = Modifier.testTag("inicio_matricula").fillMaxWidth()
        )

        // Campo: Origen (Nuevo)
        OutlinedTextField(
            value = estado.origen,
            onValueChange = viewModel::onOrigenChange,
            label = { Text("Lugar de Origen") },
            enabled = estaEditable,
            isError = estado.errores.origen != null,
            supportingText = {
                estado.errores.origen?.let {
                    Text(text = it, color = MaterialTheme.colorScheme.error)
                }
            },
            modifier = Modifier.testTag("inicio_origen").fillMaxWidth()
        )

        // Catastro de Clínicas (Destino)
        ExposedDropdownMenuBox(
            expanded = menuExpandido && estaEditable,
            onExpandedChange = { if (estaEditable) menuExpandido = !menuExpandido }
        ) {
            OutlinedTextField(
                value = estado.destino,
                onValueChange = {},
                readOnly = true,
                enabled = estaEditable,
                label = { Text("Clínica u Hospital Destino") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = menuExpandido) },
                isError = estado.errores.destino != null,
                supportingText = {
                    estado.errores.destino?.let {
                        Text(text = it, color = MaterialTheme.colorScheme.error)
                    }
                },
                modifier = Modifier.testTag("inicio_destino")
                    .menuAnchor()
                    .fillMaxWidth()
            )
            ExposedDropdownMenu(
                expanded = menuExpandido && estaEditable,
                onDismissRequest = { menuExpandido = false }
            ) {
                clinicas.forEach { seleccion ->
                    DropdownMenuItem(
                        text = { Text(seleccion) },
                        onClick = {
                            viewModel.onDestinoChange(seleccion)
                            menuExpandido = false
                        }
                    )
                }
            }
        }

        // Campo: Kilometraje Inicial
        OutlinedTextField(
            value = estado.odometroInicio,
            onValueChange = viewModel::onOdometroInicioChange,
            label = { Text("Kilometraje Inicial") },
            enabled = estaEditable,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            isError = estado.errores.odometroInicio != null,
            supportingText = {
                estado.errores.odometroInicio?.let {
                    Text(text = it, color = MaterialTheme.colorScheme.error)
                }
            },
            modifier = Modifier.testTag("inicio_odometro").fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(4.dp))

        // Selección de Vehículo
        Text("Vehículo asignado:", style = MaterialTheme.typography.bodyLarge)
        Row(verticalAlignment = Alignment.CenterVertically) {
            RadioButton(
                selected = estado.vehiculo == "Empresa",
                onClick = { if (estaEditable) viewModel.onVehiculoChange("Empresa") },
                enabled = estaEditable
            )
            Text("De la Empresa")

            Spacer(modifier = Modifier.width(16.dp))

            RadioButton(
                selected = estado.vehiculo == "Particular",
                onClick = { if (estaEditable) viewModel.onVehiculoChange("Particular") },
                enabled = estaEditable
            )
            Text("Particular")
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Acciones: Iniciar Viaje y Limpiar Formulario
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { viewModel.limpiarFormulario() },
                enabled = estaEditable,
                modifier = Modifier.weight(1f)
            ) {
                Text("Limpiar Campos")
            }

            Button(
                onClick = {
                    if (viewModel.validarInicioViaje()) esperaInicio = true
                },
                enabled = estaEditable,
                modifier = Modifier.weight(1f)
            ) {
                Text("Iniciar Viaje")
            }
        }
    }
}
