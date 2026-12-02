package com.example.teqruta_b.data.remoto

import android.content.Context
import com.google.gson.JsonParser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

internal data class CuentaTeqRuta(val propietario: String, val usuario: String)

internal data class EstadoSesion(
    val cuenta: CuentaTeqRuta? = null,
    val venceUtc: Long? = null,
    val ciclo: Int = 0
)

internal class SesionTeqRuta(context: Context, private val servidorId: String) {
    private val preferencias = context.getSharedPreferences("teqruta_sesion", Context.MODE_PRIVATE)
    private val _estado = MutableStateFlow(
        EstadoSesion(cuenta = preferencias.getString("propietario", null)
            ?.takeIf { it.startsWith("$servidorId:") }
            ?.let { CuentaTeqRuta(it, preferencias.getString("usuario", "").orEmpty()) })
    )
    val estado = _estado.asStateFlow()
    private var credencial: Credencial? = null

    @Synchronized
    fun identificar(usuario: String, respuesta: LoginRespuesta, debeSer: String?): Boolean {
        val nueva = credencialDe(respuesta, servidorId) ?: return false
        if (debeSer != null && nueva.propietario != debeSer) return false
        val anterior = _estado.value
        val cuenta = CuentaTeqRuta(nueva.propietario, usuario)
        preferencias.edit().putString("propietario", cuenta.propietario)
            .putString("usuario", cuenta.usuario).apply()
        credencial = nueva
        _estado.value = EstadoSesion(
            cuenta,
            nueva.venceUtc,
            if (anterior.cuenta?.propietario == cuenta.propietario) anterior.ciclo else anterior.ciclo + 1
        )
        return true
    }

    @Synchronized
    fun credencialPara(propietario: String): Credencial? = credencial?.takeIf {
        it.propietario == propietario && it.venceUtc > System.currentTimeMillis()
    }

    @Synchronized
    fun autorizar(solicitada: Credencial): String? =
        credencialPara(solicitada.propietario)?.takeIf { it === solicitada }?.token

    @Synchronized
    fun invalidar(anterior: Credencial) {
        if (credencial === anterior) {
            credencial = null
            _estado.value = _estado.value.copy(venceUtc = null)
        }
    }

    @Synchronized
    fun comprobarVencimiento() {
        credencial?.takeIf { it.venceUtc <= System.currentTimeMillis() }?.let(::invalidar)
    }

    @Synchronized
    fun cerrar() {
        credencial = null
        preferencias.edit().clear().apply()
        _estado.value = EstadoSesion(ciclo = _estado.value.ciclo + 1)
    }
}

@OptIn(ExperimentalEncodingApi::class)
internal fun credencialDe(
    respuesta: LoginRespuesta,
    servidorId: String,
    ahora: Long = System.currentTimeMillis()
): Credencial? = runCatching {
    require(respuesta.tokenType.equals("Bearer", ignoreCase = true) && respuesta.rol == "TECNICO")
    val jwt = requireNotNull(respuesta.accessToken)
    val partes = jwt.split('.')
    require(partes.size == 3 && partes.all { it.isNotEmpty() })
    // El token proviene del login HTTPS. El servidor verifica firma y autorizaciones.
    val codificado = partes[1]
    val payload = Base64.UrlSafe.decode(codificado.padEnd((codificado.length + 3) / 4 * 4, '='))
        .decodeToString()
    val claims = JsonParser.parseString(payload).asJsonObject
    require(claims["iss"].asString == "teqruta-backend" && claims["rol"].asString == "TECNICO")
    val usuarioId = claims["sub"].asString.toLong()
    require(usuarioId > 0)
    val duracion = requireNotNull(respuesta.expiresIn)
    require(duracion in 1..86_400)
    val vence = minOf(Math.multiplyExact(claims["exp"].asLong, 1000L), ahora + duracion * 1000)
    require(vence > ahora)
    Credencial("$servidorId:$usuarioId", jwt, vence)
}.getOrNull()
