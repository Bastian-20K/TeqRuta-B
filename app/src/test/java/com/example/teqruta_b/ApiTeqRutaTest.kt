package com.example.teqruta_b

import com.example.teqruta_b.data.local.entity.ViajeEntity
import com.example.teqruta_b.data.remoto.*
import com.google.gson.JsonParser
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import okhttp3.MultipartBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

class ApiTeqRutaTest {
    @Test
    fun putEnviaSoloCamposAceptadosYElBearerDeSuCuenta() = runTest {
        MockWebServer().use { servidor ->
            servidor.enqueue(MockResponse().setResponseCode(200).setBody(
                """{"id":"id-de-prueba","estado":"EN_CURSO","revisionLocal":7,"versionServidor":0}"""
            ))
            val credencial = Credencial("prueba:1", "token-simulado", Long.MAX_VALUE)
            val api = construirApi(servidor.url("/")) { if (it === credencial) it.token else null }
            val viaje = viajeActivo()
            val respuesta = api.sincronizar(viaje.id, viaje.aSolicitud(), credencial)
            assertTrue(checkNotNull(respuesta.body()).confirma(viaje))
            assertFalse(checkNotNull(respuesta.body()).confirma(viaje.copy(revisionLocal = 8)))

            val solicitud = servidor.takeRequest()
            assertEquals("/api/viajes/id-de-prueba", solicitud.path)
            assertEquals("PUT", solicitud.method)
            assertEquals("Bearer token-simulado", solicitud.getHeader("Authorization"))
            val json = JsonParser.parseString(solicitud.body.readUtf8()).asJsonObject
            assertEquals(
                setOf("tecnico", "matricula", "vehiculo", "origen", "destino", "odometroInicio",
                    "inicioUtc", "modificadoUtc", "estado", "revisionLocal"),
                json.keySet()
            )
            assertEquals(7L, json["revisionLocal"].asLong)
            assertEquals(1_780_000_000_000L, json["inicioUtc"].asLong)

            servidor.enqueue(MockResponse().setResponseCode(401))
            val ajena = Credencial("prueba:2", "no-enviar", Long.MAX_VALUE)
            val rechazo = api.sincronizar(viaje.id, viaje.aSolicitud(), ajena)
            rechazo.errorBody()?.close()
            assertEquals(401, rechazo.code())
            assertNull(servidor.takeRequest().getHeader("Authorization"))
        }
    }

    @Test
    @OptIn(ExperimentalEncodingApi::class)
    fun loginIdentificaPorSujetoYRechazaTokensVencidosODeOtrosRoles() = runTest {
        val payload = """{"iss":"teqruta-backend","sub":"42","rol":"TECNICO","exp":1200}"""
        val token = "header.${Base64.UrlSafe.encode(payload.encodeToByteArray()).trimEnd('=')}.firma"
        MockWebServer().use { servidor ->
            servidor.enqueue(MockResponse().setBody(
                """{"accessToken":"$token","tokenType":"Bearer","expiresIn":900,"rol":"TECNICO"}"""
            ))
            val api = construirApi(servidor.url("/")) { null }
            val respuesta = checkNotNull(api.login(LoginSolicitud("tecnico", "clave-ficticia")).body())
            val credencial = checkNotNull(credencialDe(respuesta, "prueba", ahora = 1_000_000L))
            assertEquals("prueba:42", credencial.propietario)
            assertEquals(1_200_000L, credencial.venceUtc)
            assertNull(credencialDe(respuesta, "prueba", ahora = 1_200_000L))
            assertNull(credencialDe(LoginRespuesta(token, "Bearer", 900, "ADMIN"), "prueba", 1_000_000))
            val solicitud = servidor.takeRequest()
            assertEquals("/api/auth/login", solicitud.path)
            assertNull(solicitud.getHeader("Authorization"))
            assertEquals("tecnico", JsonParser.parseString(solicitud.body.readUtf8()).asJsonObject["username"].asString)
        }
    }

    @Test
    fun desconexionDevuelveErrorDeTransporteYElHttpSeClasificaParaReintento() = runTest {
        MockWebServer().use { servidor ->
            servidor.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
            val api = construirApi(servidor.url("/")) { null }
            val error = runCatching { api.salud() }.exceptionOrNull()
            assertTrue(error is IOException)
        }
        assertEquals(AccionRemota.REAUTENTICAR, clasificarRespuesta(401))
        assertEquals(AccionRemota.PROHIBIDO, clasificarRespuesta(403))
        assertEquals(AccionRemota.CONFLICTO, clasificarRespuesta(409))
        assertEquals(AccionRemota.REINTENTAR, clasificarRespuesta(429))
        assertEquals(AccionRemota.REINTENTAR, clasificarRespuesta(503))
        assertEquals(AccionRemota.RECHAZAR, clasificarRespuesta(400))
        assertTrue(puedeReintentar(0))
        assertTrue(puedeReintentar(3))
        assertFalse(puedeReintentar(4))
    }

    @Test
    fun httpSoloSeAdmiteParaElEmuladorEnDebug() {
        assertTrue(runCatching { crearApi("http://10.0.2.2:8080/", false) { null } }.isFailure)
        assertTrue(runCatching { crearApi("http://otros.invalid/", true) { null } }.isFailure)
        assertNotNull(crearApi("http://10.0.2.2:8080/", true) { null })
        assertNotNull(crearApi("https://teqruta.invalid/", false) { null })
    }

    @Test
    fun boletaUsaMultipartBearerYRevisionIndependiente() = runTest {
        MockWebServer().use { servidor ->
            servidor.enqueue(MockResponse().setResponseCode(204).addHeader("X-Revision-Local", "3"))
            val credencial = Credencial("prueba:1", "token-simulado", Long.MAX_VALUE)
            val api = construirApi(servidor.url("/")) { if (it === credencial) it.token else null }
            val foto = "imagen".toByteArray().toRequestBody("image/jpeg".toMediaType())
            val respuesta = api.subirBoleta(
                "id-de-prueba",
                MultipartBody.Part.createFormData("foto", "boleta.jpg", foto),
                "3".toRequestBody("text/plain".toMediaType()),
                credencial
            )
            assertEquals(204, respuesta.code())
            assertEquals("3", respuesta.headers()["X-Revision-Local"])
            val solicitud = servidor.takeRequest()
            assertEquals("PUT", solicitud.method)
            assertEquals("/api/viajes/id-de-prueba/boleta", solicitud.path)
            assertEquals("Bearer token-simulado", solicitud.getHeader("Authorization"))
            val multipart = solicitud.body.readUtf8()
            assertTrue(multipart.contains("name=\"foto\"; filename=\"boleta.jpg\""))
            assertTrue(multipart.contains("name=\"revisionLocal\""))
            assertTrue(multipart.contains("\r\n3\r\n"))
        }
    }

    private fun viajeActivo() = ViajeEntity(
        id = "id-de-prueba",
        tecnico = "Ana",
        matricula = "ABCD12",
        vehiculo = "Empresa",
        origen = "Santiago",
        destino = "Providencia",
        odometroInicio = 100,
        inicioUtc = 1_780_000_000_000,
        revisionLocal = 7
    )
}
