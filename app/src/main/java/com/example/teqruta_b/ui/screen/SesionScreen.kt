package com.example.teqruta_b.ui.screen

import android.util.Log
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.teqruta_b.BuildConfig
import com.example.teqruta_b.data.remoto.CuentaTeqRuta
import com.example.teqruta_b.data.remoto.IntegracionTeqRuta
import com.example.teqruta_b.data.remoto.LoginSolicitud
import com.example.teqruta_b.data.remoto.TAG_AUTH
import com.google.gson.JsonParseException
import com.google.gson.stream.MalformedJsonException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.io.IOException

@Composable
internal fun IniciarSesionScreen(
    integracion: IntegracionTeqRuta,
    renovar: CuentaTeqRuta? = null,
    alCerrar: (() -> Unit)? = null
) {
    val contenido: @Composable () -> Unit = {
        FormularioSesion(integracion, renovar, alCerrar)
    }
    if (alCerrar == null) {
        Surface(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(Modifier.widthIn(max = 440.dp)) { contenido() }
            }
        }
    } else {
        AlertDialog(
            onDismissRequest = alCerrar,
            title = { Text("Renovar sesión") },
            text = contenido,
            confirmButton = {},
            dismissButton = { TextButton(onClick = alCerrar) { Text("Seguir sin conexión") } }
        )
    }
}

@Composable
private fun FormularioSesion(
    integracion: IntegracionTeqRuta,
    renovar: CuentaTeqRuta?,
    alCerrar: (() -> Unit)?
) {
    val scope = rememberCoroutineScope()
    var usuario by remember { mutableStateOf(renovar?.usuario.orEmpty()) }
    var contrasena by remember { mutableStateOf("") }
    var cargando by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (renovar == null) Text("TeqRuta", style = MaterialTheme.typography.headlineMedium)
        OutlinedTextField(
            value = usuario,
            onValueChange = { usuario = it; error = null },
            label = { Text("Usuario") },
            singleLine = true,
            enabled = !cargando && renovar == null,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = contrasena,
            onValueChange = { contrasena = it; error = null },
            label = { Text("Contraseña") },
            singleLine = true,
            enabled = !cargando,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth()
        )
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (cargando) LinearProgressIndicator(Modifier.fillMaxWidth())
        Button(
            enabled = !cargando && usuario.isNotBlank() && contrasena.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                if (!cargando) {
                    cargando = true
                    error = null
                    scope.launch {
                        try {
                            if (BuildConfig.DEBUG) Log.d(TAG_AUTH, "Inicio de solicitud POST api/auth/login")
                            val nombre = usuario.trim()
                            val respuesta = integracion.api.login(LoginSolicitud(nombre, contrasena))
                            respuesta.errorBody()?.close()
                            val datos = respuesta.body()
                            if (respuesta.isSuccessful && datos != null &&
                                integracion.sesion.identificar(nombre, datos, renovar?.propietario)
                            ) {
                                contrasena = ""
                                alCerrar?.invoke()
                            } else {
                                if (BuildConfig.DEBUG && respuesta.isSuccessful) {
                                    Log.w(TAG_AUTH, "Procesamiento: respuesta de login no aceptada por la sesión")
                                }
                                error = when (respuesta.code()) {
                                    401 -> "Usuario o contraseña incorrectos."
                                    403 -> "La cuenta no tiene acceso a los viajes."
                                    in 500..599 -> "El servidor no está disponible. Intenta más tarde."
                                    else -> "No se pudo iniciar sesión con una cuenta de técnico válida."
                                }
                            }
                        } catch (cancelacion: CancellationException) {
                            throw cancelacion
                        } catch (fallo: IOException) {
                            if (BuildConfig.DEBUG) {
                                val categoria = if (fallo is MalformedJsonException) "Deserialización" else "IOException"
                                Log.w(TAG_AUTH, "$categoria: ${fallo.javaClass.simpleName}")
                            }
                            error = "No se pudo conectar. Revisa la conexión e inténtalo de nuevo."
                        } catch (fallo: JsonParseException) {
                            if (BuildConfig.DEBUG) Log.w(TAG_AUTH, "Deserialización: ${fallo.javaClass.simpleName}")
                            error = "No se pudo iniciar sesión. Revisa la configuración de la API."
                        } catch (fallo: Exception) {
                            if (BuildConfig.DEBUG) Log.w(TAG_AUTH, "Procesamiento inesperado: ${fallo.javaClass.simpleName}")
                            error = "No se pudo iniciar sesión. Revisa la configuración de la API."
                        } finally {
                            cargando = false
                        }
                    }
                }
            }
        ) {
            Text(if (renovar == null) "Iniciar sesión" else "Volver a identificarme")
        }
    }
}
