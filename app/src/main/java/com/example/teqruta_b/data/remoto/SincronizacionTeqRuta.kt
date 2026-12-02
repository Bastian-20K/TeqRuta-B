package com.example.teqruta_b.data.remoto

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.teqruta_b.BuildConfig
import com.example.teqruta_b.data.local.AppDatabase
import com.example.teqruta_b.data.local.entity.EstadoViajeLocal
import com.example.teqruta_b.data.local.entity.ViajeEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import java.io.IOException
import java.util.concurrent.TimeUnit

internal class IntegracionTeqRuta private constructor(private val contexto: Context) {
    val sesion = SesionTeqRuta(contexto, BuildConfig.TEQRUTA_SERVIDOR_ID)
    val api by lazy { crearApi(BuildConfig.TEQRUTA_API_URL, BuildConfig.DEBUG, sesion::autorizar) }
    val db by lazy { AppDatabase.obtener(contexto) }
    private val _enCurso = MutableStateFlow<String?>(null)
    val enCurso = _enCurso.asStateFlow()

    fun indicarSincronizacion(propietario: String, ejecutando: Boolean) {
        if (ejecutando) _enCurso.value = propietario
        else _enCurso.compareAndSet(propietario, null)
    }

    fun cerrarSesion() {
        val propietario = sesion.estado.value.cuenta?.propietario
        sesion.cerrar()
        if (propietario != null) {
            runCatching { WorkManager.getInstance(contexto).cancelUniqueWork(nombreTrabajo(propietario)) }
        }
    }

    fun encolar(propietario: String) {
        if (sesion.credencialPara(propietario) == null) return
        val solicitud = OneTimeWorkRequestBuilder<SincronizarViajesWorker>()
            .setInputData(workDataOf(SincronizarViajesWorker.PROPIETARIO to propietario))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(contexto).enqueueUniqueWork(
            nombreTrabajo(propietario),
            ExistingWorkPolicy.APPEND_OR_REPLACE,
            solicitud
        )
    }

    private fun nombreTrabajo(propietario: String) = "teqruta-viajes:$propietario"

    companion object {
        @Volatile private var instancia: IntegracionTeqRuta? = null

        fun obtener(contexto: Context): IntegracionTeqRuta = instancia ?: synchronized(this) {
            instancia ?: IntegracionTeqRuta(contexto.applicationContext).also { instancia = it }
        }
    }
}

class SincronizarViajesWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val propietario = inputData.getString(PROPIETARIO)?.takeIf(String::isNotBlank) ?: return Result.failure()
        val integracion = IntegracionTeqRuta.obtener(applicationContext)
        val credencial = integracion.sesion.credencialPara(propietario) ?: return Result.success()
        val dao = integracion.db.viajes()
        integracion.indicarSincronizacion(propietario, true)
        try {
            while (integracion.sesion.autorizar(credencial) != null) {
                val viaje = dao.observarPendientes(propietario).first().firstOrNull()
                    ?: return Result.success()
                if (viaje.estado == EstadoViajeLocal.EN_CURSO &&
                    dao.hayCierreRechazado(propietario, viaje.inicioUtc)
                ) {
                    dao.registrarError(
                        propietario, viaje.id, viaje.revisionLocal,
                        "Resuelve primero el cierre anterior rechazado por el servidor.", false
                    )
                    return Result.success()
                }

                val respuesta = try {
                    integracion.api.sincronizar(viaje.id, viaje.aSolicitud(), credencial)
                } catch (_: IOException) {
                    val cambio = dao.registrarError(
                        propietario, viaje.id, viaje.revisionLocal,
                        "No se pudo conectar con el servidor.", false
                    )
                    if (cambio == 0) continue
                    return reintentar()
                } catch (_: com.google.gson.JsonParseException) {
                    dao.registrarError(
                        propietario, viaje.id, viaje.revisionLocal,
                        "El servidor respondió con datos no válidos.", true
                    )
                    continue
                }
                respuesta.errorBody()?.close()
                when (clasificarRespuesta(respuesta.code())) {
                    AccionRemota.ACEPTAR -> {
                        val recibido = respuesta.body()
                        val version = recibido?.versionServidor
                        if (recibido != null && version != null && recibido.confirma(viaje)) {
                            dao.confirmar(
                                propietario, viaje.id, viaje.revisionLocal,
                                version, recibido.distancia, recibido.costoProvisional
                            )
                        } else {
                            dao.registrarError(
                                propietario, viaje.id, viaje.revisionLocal,
                                "El servidor no confirmó este viaje y revisión.", true
                            )
                        }
                    }
                    AccionRemota.REAUTENTICAR -> {
                        integracion.sesion.invalidar(credencial)
                        return Result.success()
                    }
                    AccionRemota.REINTENTAR -> {
                        val cambio = dao.registrarError(
                            propietario, viaje.id, viaje.revisionLocal,
                            "El servidor no está disponible (${respuesta.code()}).", false
                        )
                        if (cambio == 0) continue
                        return reintentar()
                    }
                    AccionRemota.PROHIBIDO, AccionRemota.CONFLICTO, AccionRemota.RECHAZAR -> {
                        dao.registrarError(
                            propietario, viaje.id, viaje.revisionLocal,
                            motivoPermanente(respuesta.code()), true, respuesta.code()
                        )
                    }
                }
            }
            return Result.success()
        } finally {
            integracion.indicarSincronizacion(propietario, false)
        }
    }

    private fun reintentar(): Result =
        if (puedeReintentar(runAttemptCount)) Result.retry() else Result.success()

    companion object {
        internal const val PROPIETARIO = "propietario"
    }
}

internal fun puedeReintentar(intentosPrevios: Int) = intentosPrevios < 4

internal enum class AccionRemota { ACEPTAR, REAUTENTICAR, REINTENTAR, PROHIBIDO, CONFLICTO, RECHAZAR }

internal fun clasificarRespuesta(codigo: Int) = when (codigo) {
    200 -> AccionRemota.ACEPTAR
    401 -> AccionRemota.REAUTENTICAR
    403 -> AccionRemota.PROHIBIDO
    409 -> AccionRemota.CONFLICTO
    408, 425, 429, in 500..599 -> AccionRemota.REINTENTAR
    else -> AccionRemota.RECHAZAR
}

private fun motivoPermanente(codigo: Int) = when (codigo) {
    403 -> "La cuenta no tiene permiso para sincronizar este viaje."
    409 -> "Conflicto con el viaje del servidor (409). Se conservó la versión local."
    else -> "El servidor rechazó este viaje ($codigo)."
}

internal fun ViajeRespuesta.confirma(local: ViajeEntity): Boolean =
    id == local.id && revisionLocal == local.revisionLocal &&
        versionServidor?.let { it >= 0 } == true && estado == local.estado.name &&
        if (local.estado == EstadoViajeLocal.EN_CURSO) {
            distancia == null && costoProvisional == null
        } else {
            distancia?.let { it >= 0 } == true && costoProvisional?.let { it >= 0 } == true
        }
