package com.example.teqruta_b.ui.screen

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.navigation.NavController
import com.example.teqruta_b.data.local.entity.EstadoSincronizacion
import com.example.teqruta_b.viewmodel.BoletaViewModel
import com.example.teqruta_b.viewmodel.ViajeViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun DetalleViajeScreen(
    viajeId: String,
    navController: NavController,
    viewModel: ViajeViewModel,
    boletaViewModel: BoletaViewModel? = null
) {
    val consulta by remember(viewModel, viajeId) { viewModel.observarViaje(viajeId) }
        .collectAsState(initial = null)
    val viaje = consulta?.getOrNull()
    val contexto = LocalContext.current
    val flujoBoleta = remember(boletaViewModel, viajeId) { boletaViewModel?.observar(viajeId) }
    val estadoBoleta = if (flujoBoleta != null) flujoBoleta.collectAsState(initial = null)
        else remember { mutableStateOf(null) }
    val boleta = estadoBoleta.value
    val estadoGuardado = if (boletaViewModel != null) boletaViewModel.guardado.collectAsState()
        else remember { mutableStateOf(com.example.teqruta_b.viewmodel.EstadoGuardadoBoleta()) }
    val guardado = estadoGuardado.value
    var capturaPendiente by remember(viajeId) { mutableStateOf<Uri?>(null) }
    var capturaTemporal by remember(viajeId) { mutableStateOf<File?>(null) }
    val camara = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { tomada ->
        if (!tomada) {
            capturaTemporal?.delete()
            capturaTemporal = null
            capturaPendiente = null
        }
    }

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

            if (boletaViewModel != null) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Fotografía de boleta", style = MaterialTheme.typography.titleMedium)
                        val uriVisible = capturaPendiente ?: boleta?.rutaLocal?.let { Uri.fromFile(File(it)) }
                        uriVisible?.let { uri ->
                            val bitmap by produceState<android.graphics.Bitmap?>(null, uri) {
                                value = withContext(Dispatchers.IO) {
                                    decodificarPreview(contexto.contentResolver, uri)
                                }
                            }
                            bitmap?.let {
                                Image(
                                    bitmap = it.asImageBitmap(),
                                    contentDescription = "Previsualización de la boleta",
                                    modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
                                    contentScale = ContentScale.Fit
                                )
                            } ?: CircularProgressIndicator()
                        }
                        if (capturaPendiente != null) {
                            Text("Revisa la fotografía antes de guardarla.")
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    enabled = !guardado.procesando,
                                    onClick = {
                                        boletaViewModel.guardar(
                                            viajeId, contexto.contentResolver, checkNotNull(capturaPendiente)
                                        ) {
                                            capturaTemporal?.delete()
                                            capturaTemporal = null
                                            capturaPendiente = null
                                        }
                                    }
                                ) { Text("Confirmar") }
                                OutlinedButton(
                                    enabled = !guardado.procesando,
                                    onClick = {
                                        capturaTemporal?.delete()
                                        capturaTemporal = null
                                        capturaPendiente = null
                                    }
                                ) { Text("Cancelar") }
                            }
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    enabled = !guardado.procesando,
                                    onClick = {
                                    val archivo = File.createTempFile("captura-boleta-", ".jpg", contexto.cacheDir)
                                    val uri = FileProvider.getUriForFile(
                                        contexto, "${contexto.packageName}.fileprovider", archivo
                                    )
                                    capturaTemporal = archivo
                                    capturaPendiente = uri
                                    camara.launch(uri)
                                    }
                                ) { Text(if (boleta == null) "Tomar fotografía" else "Reemplazar fotografía") }
                                if (boleta == null) {
                                    OutlinedButton(
                                        enabled = !guardado.procesando,
                                        onClick = { boletaViewModel.recuperar(viajeId) }
                                    ) { Text("Recuperar") }
                                }
                            }
                        }
                        if (guardado.procesando) {
                            LinearProgressIndicator(Modifier.fillMaxWidth())
                            Text("Procesando fotografía…")
                        }
                        boleta?.let {
                            Text("Revisión local: ${it.revisionLocal}", style = MaterialTheme.typography.labelMedium)
                            Text(
                                when (it.sincronizacion) {
                                    EstadoSincronizacion.PENDIENTE -> "Fotografía pendiente de sincronización"
                                    EstadoSincronizacion.SINCRONIZADO -> "Fotografía sincronizada"
                                    EstadoSincronizacion.ERROR -> "Error al sincronizar la fotografía"
                                },
                                style = MaterialTheme.typography.labelMedium
                            )
                            it.errorSincronizacion?.let { mensaje ->
                                Text(mensaje, color = MaterialTheme.colorScheme.error)
                            }
                        }
                        guardado.error?.let {
                            Text(it, color = MaterialTheme.colorScheme.error)
                            TextButton(onClick = boletaViewModel::limpiarError) { Text("Cerrar") }
                        }
                    }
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

private fun decodificarPreview(resolver: android.content.ContentResolver, uri: Uri): android.graphics.Bitmap? {
    val limites = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, limites) }
    if (limites.outWidth <= 0 || limites.outHeight <= 0) return null
    var muestra = 1
    while (maxOf(limites.outWidth, limites.outHeight) / muestra > 1024) muestra *= 2
    return resolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = muestra })
    }
}
