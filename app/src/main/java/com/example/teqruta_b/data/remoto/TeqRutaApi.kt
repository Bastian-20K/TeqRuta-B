package com.example.teqruta_b.data.remoto

import android.security.NetworkSecurityPolicy
import android.util.Log
import androidx.annotation.Keep
import com.example.teqruta_b.BuildConfig
import com.example.teqruta_b.data.local.entity.ViajeEntity
import okhttp3.Call
import okhttp3.Connection
import okhttp3.EventListener
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.MultipartBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.Part
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Tag
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.concurrent.TimeUnit

internal const val TAG_AUTH = "TeqRutaAuth"

@Keep
internal class LoginSolicitud(val username: String, val password: String)

@Keep
internal class LoginRespuesta(
    val accessToken: String?,
    val tokenType: String?,
    val expiresIn: Long?,
    val rol: String?
)

@Keep
internal data class ViajeSolicitud(
    val tecnico: String,
    val matricula: String,
    val vehiculo: String,
    val origen: String,
    val destino: String,
    val odometroInicio: Int,
    val inicioUtc: Long,
    val modificadoUtc: Long,
    val odometroFin: Int?,
    val peajes: Int?,
    val finUtc: Long?,
    val estado: String,
    val revisionLocal: Long
)

@Keep
internal data class ViajeRespuesta(
    val id: String?,
    val tecnico: String?,
    val matricula: String?,
    val vehiculo: String?,
    val origen: String?,
    val destino: String?,
    val odometroInicio: Int?,
    val inicioUtc: Long?,
    val modificadoUtc: Long?,
    val odometroFin: Int?,
    val distancia: Int?,
    val peajes: Int?,
    val costoProvisional: Int?,
    val finUtc: Long?,
    val estado: String?,
    val revisionLocal: Long?,
    val versionServidor: Long?
)

@Keep
internal data class SaludRespuesta(val status: String?)

internal fun ViajeEntity.aSolicitud() = ViajeSolicitud(
    tecnico, matricula, vehiculo, origen, destino, odometroInicio,
    inicioUtc, modificadoUtc, odometroFin, peajes, finUtc, estado.name, revisionLocal
)

internal class Credencial(
    val propietario: String,
    val token: String,
    val venceUtc: Long
)

internal interface TeqRutaApi {
    @POST("api/auth/login")
    suspend fun login(@Body datos: LoginSolicitud): Response<LoginRespuesta>

    @GET("api/viajes")
    suspend fun viajes(@Tag credencial: Credencial): Response<List<ViajeRespuesta>>

    @GET("api/viajes/{id}")
    suspend fun viaje(@Path("id") id: String, @Tag credencial: Credencial): Response<ViajeRespuesta>

    @PUT("api/viajes/{id}")
    suspend fun sincronizar(
        @Path("id") id: String,
        @Body viaje: ViajeSolicitud,
        @Tag credencial: Credencial
    ): Response<ViajeRespuesta>

    @Multipart
    @PUT("api/viajes/{id}/boleta")
    suspend fun subirBoleta(
        @Path("id") id: String,
        @Part foto: MultipartBody.Part,
        @Part("revisionLocal") revisionLocal: okhttp3.RequestBody,
        @Tag credencial: Credencial
    ): Response<Unit>

    @GET("api/viajes/{id}/boleta")
    suspend fun descargarBoleta(
        @Path("id") id: String,
        @Tag credencial: Credencial
    ): Response<ResponseBody>

    @GET("actuator/health")
    suspend fun salud(): Response<SaludRespuesta>
}

internal fun crearApi(
    url: String,
    permiteHttp: Boolean,
    autorizar: (Credencial) -> String?
): TeqRutaApi {
    val base = url.trim().trimEnd('/').plus('/').toHttpUrl()
    val destinoLocal = base.host == "127.0.0.1" || base.host == "10.0.2.2"
    require(base.isHttps || (permiteHttp && destinoLocal)) {
        "La API requiere HTTPS. Debug admite HTTP en 127.0.0.1 y 10.0.2.2."
    }
    require(base.username.isEmpty() && base.password.isEmpty() &&
        base.query == null && base.fragment == null) { "La URL de la API no admite credenciales ni parámetros" }
    return construirApi(base, diagnosticoLogin = BuildConfig.DEBUG, autorizar = autorizar)
}

internal fun construirApi(
    base: HttpUrl,
    diagnosticoLogin: Boolean = false,
    autorizar: (Credencial) -> String?
): TeqRutaApi {
    val cliente = OkHttpClient.Builder()
        .apply {
            if (BuildConfig.DEBUG && diagnosticoLogin) {
                eventListenerFactory { llamada ->
                    val solicitud = llamada.request()
                    if (solicitud.method == "POST" && solicitud.url.encodedPath.endsWith("/api/auth/login")) {
                        TrazaConexionLogin(llamada)
                    } else {
                        EventListener.NONE
                    }
                }
            }
        }
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .retryOnConnectionFailure(false)
        .addInterceptor { cadena ->
            val solicitud = cadena.request()
            val token = solicitud.tag(Credencial::class.java)?.let(autorizar)
            val registrar = BuildConfig.DEBUG && diagnosticoLogin &&
                solicitud.method == "POST" && solicitud.url.encodedPath.endsWith("/api/auth/login")
            if (registrar && !solicitud.url.isHttps) {
                val permitido = NetworkSecurityPolicy.getInstance()
                    .isCleartextTrafficPermitted(solicitud.url.host)
                Log.d(TAG_AUTH, "HTTP permitido por Android=$permitido")
            }
            val respuesta = cadena.proceed(
                if (token == null) solicitud
                else solicitud.newBuilder().header("Authorization", "Bearer $token").build()
            )
            if (registrar) Log.d(TAG_AUTH, "Respuesta HTTP ${respuesta.code}")
            respuesta
        }
        .build()
    return Retrofit.Builder()
        .baseUrl(base)
        .client(cliente)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(TeqRutaApi::class.java)
}

private class TrazaConexionLogin(llamada: Call) : EventListener() {
    private val id = System.identityHashCode(llamada).toString(16)
    private val inicioLlamada = System.nanoTime()
    private var etapa = "cola e interceptores"
    private var inicioEtapa = inicioLlamada

    override fun callStart(call: Call) = registrar("llamada inicio")

    override fun proxySelectStart(call: Call, url: HttpUrl) = iniciar("selección de proxy")
    override fun proxySelectEnd(call: Call, url: HttpUrl, proxies: List<Proxy>) =
        terminar("candidatos=${proxies.joinToString { describirProxy(it) }}")

    override fun connectStart(call: Call, inetSocketAddress: InetSocketAddress, proxy: Proxy) =
        iniciar("conexión", "destino=${inetSocketAddress.hostString}:${inetSocketAddress.port}, proxy=${describirProxy(proxy)}")

    override fun connectEnd(call: Call, inetSocketAddress: InetSocketAddress, proxy: Proxy, protocol: Protocol?) =
        terminar("protocolo=$protocol")

    override fun connectFailed(
        call: Call, inetSocketAddress: InetSocketAddress, proxy: Proxy, protocol: Protocol?, ioe: IOException
    ) = fallo("conexión fallida", ioe)

    override fun connectionAcquired(call: Call, connection: Connection) =
        registrar("conexión adquirida, proxy=${describirProxy(connection.route().proxy)}")

    override fun requestHeadersStart(call: Call) = iniciar("envío de encabezados")
    override fun requestHeadersEnd(call: Call, request: Request) = terminar()
    override fun requestBodyStart(call: Call) = iniciar("envío del cuerpo")
    override fun requestBodyEnd(call: Call, byteCount: Long) = terminar()
    override fun requestFailed(call: Call, ioe: IOException) = fallo("envío fallido", ioe)

    override fun responseHeadersStart(call: Call) = iniciar("recepción de encabezados")
    override fun responseHeadersEnd(call: Call, response: okhttp3.Response) =
        terminar("HTTP ${response.code}")
    override fun responseBodyStart(call: Call) = iniciar("recepción del cuerpo")
    override fun responseBodyEnd(call: Call, byteCount: Long) = terminar()
    override fun responseFailed(call: Call, ioe: IOException) = fallo("recepción fallida", ioe)

    override fun callEnd(call: Call) = registrar("llamada fin")
    override fun callFailed(call: Call, ioe: IOException) = fallo("llamada fallida", ioe)

    private fun iniciar(nombre: String, detalle: String = "") {
        etapa = nombre
        inicioEtapa = System.nanoTime()
        registrar("$nombre inicio $detalle".trimEnd())
    }

    private fun terminar(detalle: String = "") {
        registrar("$etapa fin en ${milisegundos(inicioEtapa)} ms $detalle".trimEnd())
        etapa = "entre etapas"
        inicioEtapa = System.nanoTime()
    }

    private fun fallo(evento: String, error: IOException) {
        Log.w(TAG_AUTH, "[$id +${milisegundos(inicioLlamada)} ms] $evento: $etapa " +
            "tras ${milisegundos(inicioEtapa)} ms (${error.javaClass.simpleName})")
    }

    private fun registrar(evento: String) {
        Log.d(TAG_AUTH, "[$id +${milisegundos(inicioLlamada)} ms] $evento")
    }

    private fun milisegundos(desde: Long) = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - desde)

    private fun describirProxy(proxy: Proxy): String {
        val direccion = proxy.address() as? InetSocketAddress ?: return proxy.type().name
        return "${proxy.type().name} ${direccion.hostString}:${direccion.port}"
    }
}
