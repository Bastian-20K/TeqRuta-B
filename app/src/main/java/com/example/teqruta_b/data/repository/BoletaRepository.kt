package com.example.teqruta_b.data.repository

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.room.withTransaction
import com.example.teqruta_b.data.local.AppDatabase
import com.example.teqruta_b.data.local.entity.BoletaEntity
import com.example.teqruta_b.data.local.entity.EstadoSincronizacion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.ceil
import kotlin.math.sqrt

const val MAX_BOLETA_BYTES = 2L * 1024 * 1024
const val MAX_BOLETA_LADO = 4096
const val MAX_BOLETA_PIXELES = 8_000_000L

data class BoletaProcesada(
    val archivo: File,
    val tipoContenido: String,
    val ancho: Int,
    val alto: Int
)

data class BoletaRemota(val contenido: ByteArray, val tipoContenido: String, val revisionLocal: Long)

class BoletaRepository(
    private val database: AppDatabase,
    private val propietario: String,
    private val directorio: File,
    private val alGuardar: () -> Unit = {}
) {
    private val dao = database.boletas()
    private val escritura = Mutex()

    fun observar(viajeId: String): Flow<BoletaEntity?> = dao.observar(viajeId, propietario)

    suspend fun guardar(viajeId: String, resolver: ContentResolver, origen: Uri): BoletaEntity = escritura.withLock {
        requireNotNull(database.viajes().obtener(viajeId, propietario)) { "El viaje no pertenece a la cuenta activa" }
        val anterior = dao.obtener(viajeId, propietario)
        val procesada = procesarBoleta(resolver, origen, directorio, viajeId)
        val nueva = BoletaEntity(
            viajeId = viajeId,
            propietario = propietario,
            rutaLocal = procesada.archivo.absolutePath,
            tipoContenido = procesada.tipoContenido,
            tamanoBytes = procesada.archivo.length(),
            ancho = procesada.ancho,
            alto = procesada.alto,
            revisionLocal = (anterior?.revisionLocal ?: 0) + 1,
            sincronizacion = EstadoSincronizacion.PENDIENTE
        )
        try {
            database.withTransaction {
                check(database.viajes().obtener(viajeId, propietario) != null)
                dao.guardar(nueva)
            }
        } catch (error: Exception) {
            procesada.archivo.delete()
            throw error
        }
        if (anterior?.rutaLocal != nueva.rutaLocal) anterior?.rutaLocal?.let { File(it).delete() }
        runCatching(alGuardar)
        return nueva
    }

    suspend fun guardarRecuperada(viajeId: String, remota: BoletaRemota): BoletaEntity = escritura.withLock {
        withContext(Dispatchers.IO) {
        require(remota.revisionLocal > 0 && remota.contenido.size <= MAX_BOLETA_BYTES)
        require(remota.tipoContenido == "image/jpeg" || remota.tipoContenido == "image/png")
        val limites = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(remota.contenido, 0, remota.contenido.size, limites)
        require(validarLimitesBoleta(limites.outWidth, limites.outHeight, remota.contenido.size.toLong()))
        check(directorio.isDirectory || directorio.mkdirs())
        val extension = if (remota.tipoContenido == "image/png") "png" else "jpg"
        val temporal = File(directorio, ".${viajeId}-${UUID.randomUUID()}.tmp")
        temporal.writeBytes(remota.contenido)
        val definitivo = File(directorio, "${viajeId}-${UUID.randomUUID()}.$extension")
        check(temporal.renameTo(definitivo)) { temporal.delete(); "No se pudo guardar la fotografía recuperada" }
        var rutaAnterior: String? = null
        try {
            database.withTransaction {
                check(database.viajes().obtener(viajeId, propietario) != null)
                val actual = dao.obtener(viajeId, propietario)
                check(actual == null || (actual.sincronizacion == EstadoSincronizacion.SINCRONIZADO &&
                    actual.revisionLocal < remota.revisionLocal)) { "Existe una fotografía local más reciente" }
                rutaAnterior = actual?.rutaLocal
                dao.guardar(BoletaEntity(
                    viajeId, propietario, definitivo.absolutePath, remota.tipoContenido,
                    definitivo.length(), limites.outWidth, limites.outHeight, remota.revisionLocal,
                    EstadoSincronizacion.SINCRONIZADO
                ))
            }
        } catch (error: Exception) {
            definitivo.delete()
            throw error
        }
        rutaAnterior?.takeIf { it != definitivo.absolutePath }?.let { File(it).delete() }
        checkNotNull(dao.obtener(viajeId, propietario))
        }
    }
}

internal suspend fun procesarBoleta(
    resolver: ContentResolver,
    origen: Uri,
    directorio: File,
    viajeId: String
): BoletaProcesada = withContext(Dispatchers.IO) {
    check(directorio.isDirectory || directorio.mkdirs()) { "No se pudo preparar el almacenamiento privado" }
    val orientacion = resolver.openInputStream(origen)?.use { ExifInterface(it).getAttributeInt(
        ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL
    ) } ?: ExifInterface.ORIENTATION_NORMAL
    val limites = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(origen)?.use { BitmapFactory.decodeStream(it, null, limites) }
    require(limites.outWidth > 0 && limites.outHeight > 0) { "La fotografía no es una imagen válida" }
    val muestra = calcularMuestra(limites.outWidth, limites.outHeight)
    val opciones = BitmapFactory.Options().apply { inSampleSize = muestra }
    val decodificada = resolver.openInputStream(origen)?.use { BitmapFactory.decodeStream(it, null, opciones) }
        ?: error("No se pudo leer la fotografía")
    val orientada = orientar(decodificada, orientacion)
    if (orientada !== decodificada) decodificada.recycle()
    val escala = minOf(
        1.0,
        MAX_BOLETA_LADO.toDouble() / maxOf(orientada.width, orientada.height),
        sqrt(MAX_BOLETA_PIXELES.toDouble() / (orientada.width.toLong() * orientada.height))
    )
    val ajustada = if (escala < 1.0) Bitmap.createScaledBitmap(
        orientada, (orientada.width * escala).toInt().coerceAtLeast(1),
        (orientada.height * escala).toInt().coerceAtLeast(1), true
    ) else orientada
    if (ajustada !== orientada) orientada.recycle()
    val temporal = File(directorio, ".${viajeId}-${UUID.randomUUID()}.tmp")
    var calidad = 92
    do {
        FileOutputStream(temporal, false).use { salida ->
            check(ajustada.compress(Bitmap.CompressFormat.JPEG, calidad, salida))
        }
        calidad -= 8
    } while (temporal.length() > MAX_BOLETA_BYTES && calidad >= 52)
    val ancho = ajustada.width
    val alto = ajustada.height
    ajustada.recycle()
    require(validarLimitesBoleta(ancho, alto, temporal.length())) {
        "La fotografía no puede reducirse a los límites permitidos"
    }
    val definitivo = File(directorio, "${viajeId}-${UUID.randomUUID()}.jpg")
    check(temporal.renameTo(definitivo)) { temporal.delete(); "No se pudo guardar la fotografía" }
    BoletaProcesada(definitivo, "image/jpeg", ancho, alto)
}

internal fun validarLimitesBoleta(ancho: Int, alto: Int, bytes: Long): Boolean =
    ancho in 1..MAX_BOLETA_LADO && alto in 1..MAX_BOLETA_LADO &&
        ancho.toLong() * alto <= MAX_BOLETA_PIXELES && bytes in 1..MAX_BOLETA_BYTES

internal fun calcularMuestra(ancho: Int, alto: Int): Int {
    val porLado = maxOf(ancho.toDouble() / MAX_BOLETA_LADO, alto.toDouble() / MAX_BOLETA_LADO)
    val porPixeles = sqrt(ancho.toDouble() * alto / MAX_BOLETA_PIXELES)
    val necesaria = ceil(maxOf(1.0, porLado, porPixeles)).toInt()
    var muestra = 1
    while (muestra < necesaria) muestra *= 2
    return muestra
}

private fun orientar(origen: Bitmap, orientacion: Int): Bitmap {
    val matriz = Matrix()
    when (orientacion) {
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matriz.setScale(-1f, 1f)
        ExifInterface.ORIENTATION_ROTATE_180 -> matriz.setRotate(180f)
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> matriz.setScale(1f, -1f)
        ExifInterface.ORIENTATION_TRANSPOSE -> { matriz.setRotate(90f); matriz.postScale(-1f, 1f) }
        ExifInterface.ORIENTATION_ROTATE_90 -> matriz.setRotate(90f)
        ExifInterface.ORIENTATION_TRANSVERSE -> { matriz.setRotate(-90f); matriz.postScale(-1f, 1f) }
        ExifInterface.ORIENTATION_ROTATE_270 -> matriz.setRotate(-90f)
        else -> return origen
    }
    return Bitmap.createBitmap(origen, 0, 0, origen.width, origen.height, matriz, true)
}
