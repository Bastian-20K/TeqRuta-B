package com.example.teqruta_b

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.teqruta_b.data.local.AppDatabase
import com.example.teqruta_b.data.local.entity.BoletaEntity
import com.example.teqruta_b.data.local.entity.EstadoSincronizacion
import com.example.teqruta_b.data.local.entity.ViajeEntity
import com.example.teqruta_b.data.repository.RoomViajeRepository
import com.example.teqruta_b.data.repository.BoletaRepository
import com.example.teqruta_b.data.repository.MAX_BOLETA_BYTES
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID
import java.io.File

@RunWith(AndroidJUnit4::class)
class BoletaRoomTest {
    private val contexto: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun migracionDosATresConservaViajesYCreaBoletas() = runBlocking {
        val nombre = "migracion-boleta-${UUID.randomUUID()}.db"
        val id = UUID.randomUUID().toString()
        try {
            crearBase(nombre, 2).use { db ->
                db.execSQL("""
                    INSERT INTO viajes (id, tecnico, matricula, vehiculo, origen, destino,
                        odometroInicio, inicioUtc, modificadoUtc, estado, sincronizacion,
                        revisionLocal, indicadorActivo, propietario)
                    VALUES (?, 'Ana', 'ABCD12', 'Empresa', 'Santiago', 'Providencia',
                        100, 1000, 1000, 'EN_CURSO', 'PENDIENTE', 1, 1, 'prueba:1')
                """.trimIndent(), arrayOf(id))
            }
            val room = Room.databaseBuilder(contexto, AppDatabase::class.java, nombre)
                .addMigrations(AppDatabase.MIGRACION_2_3).build()
            try {
                assertEquals(3, room.openHelper.writableDatabase.version)
                assertNotNull(room.viajes().obtener(id, "prueba:1"))
                assertNull(room.boletas().obtener(id, "prueba:1"))
            } finally {
                room.close()
            }
        } finally {
            contexto.deleteDatabase(nombre)
        }
    }

    @Test
    fun reemplazoIncrementaRevisionYRespuestaAntiguaNoConfirma() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(contexto, AppDatabase::class.java).build()
        try {
            val propietario = "prueba:1"
            val viaje = RoomViajeRepository(db, propietario).iniciar(viaje())
            val dao = db.boletas()
            val primera = boleta(viaje.id, propietario, 1, "primera.jpg")
            dao.guardar(primera)
            val reemplazo = primera.copy(
                rutaLocal = "segunda.jpg", revisionLocal = 2, tamanoBytes = 200,
                modificadoUtc = primera.modificadoUtc + 1
            )
            dao.guardar(reemplazo)

            assertEquals(0, dao.confirmar(propietario, viaje.id, 1))
            assertEquals(EstadoSincronizacion.PENDIENTE, dao.obtener(viaje.id, propietario)?.sincronizacion)
            assertEquals(2L, dao.obtener(viaje.id, propietario)?.revisionLocal)
            assertEquals(1, dao.confirmar(propietario, viaje.id, 2))
            assertEquals(EstadoSincronizacion.SINCRONIZADO, dao.obtener(viaje.id, propietario)?.sincronizacion)
        } finally {
            db.close()
        }
    }

    @Test
    fun repositorioComprimeYReemplazaSinConservarElArchivoAnterior() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(contexto, AppDatabase::class.java).build()
        try {
            val propietario = "prueba:1"
            val viaje = RoomViajeRepository(db, propietario).iniciar(viaje())
            val directorio = File(contexto.cacheDir, "boletas-${UUID.randomUUID()}")
            val entrada = File(contexto.cacheDir, "entrada-${UUID.randomUUID()}.png")
            try {
                entrada.outputStream().use {
                    Bitmap.createBitmap(3000, 3000, Bitmap.Config.ARGB_8888).run {
                        compress(Bitmap.CompressFormat.PNG, 100, it)
                        recycle()
                    }
                }
                val repo = BoletaRepository(db, propietario, directorio)
                val primera = repo.guardar(viaje.id, contexto.contentResolver, Uri.fromFile(entrada))
                assertTrue(File(primera.rutaLocal).isFile)
                assertTrue(primera.tamanoBytes <= MAX_BOLETA_BYTES)
                val segunda = repo.guardar(viaje.id, contexto.contentResolver, Uri.fromFile(entrada))
                assertEquals(primera.revisionLocal + 1, segunda.revisionLocal)
                assertFalse(File(primera.rutaLocal).exists())
                assertTrue(File(segunda.rutaLocal).isFile)
            } finally {
                entrada.delete()
                directorio.deleteRecursively()
            }
        } finally {
            db.close()
        }
    }

    @Test
    fun conflictoPermaneceVisibleYSeparadoPorCuenta() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(contexto, AppDatabase::class.java).build()
        try {
            val propietario = "prueba:1"
            val viaje = RoomViajeRepository(db, propietario).iniciar(viaje())
            val boleta = boleta(viaje.id, propietario, 1, "foto.jpg")
            db.boletas().guardar(boleta)
            assertEquals(1, db.boletas().registrarError(
                propietario, viaje.id, 1, "Conflicto 409", true, 409
            ))
            val guardada = db.boletas().obtener(viaje.id, propietario)
            assertEquals(EstadoSincronizacion.ERROR, guardada?.sincronizacion)
            assertEquals(409, guardada?.codigoErrorSync)
            assertNull(db.boletas().obtener(viaje.id, "prueba:2"))
        } finally {
            db.close()
        }
    }

    private fun crearBase(nombre: String, version: Int): SQLiteDatabase {
        val ruta = "${AppDatabase::class.java.name}/$version.json"
        val esquema = InstrumentationRegistry.getInstrumentation().context.assets.open(ruta)
            .bufferedReader().use { JSONObject(it.readText()).getJSONObject("database") }
        val archivo = contexto.getDatabasePath(nombre)
        check(archivo.parentFile?.let { it.isDirectory || it.mkdirs() } == true)
        return SQLiteDatabase.openOrCreateDatabase(archivo, null).also { db ->
            db.beginTransaction()
            try {
                val entidades = esquema.getJSONArray("entities")
                for (i in 0 until entidades.length()) {
                    val entidad = entidades.getJSONObject(i)
                    val tabla = entidad.getString("tableName")
                    db.execSQL(entidad.getString("createSql").replace("\${TABLE_NAME}", tabla))
                    val indices = entidad.getJSONArray("indices")
                    for (j in 0 until indices.length()) db.execSQL(
                        indices.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", tabla)
                    )
                }
                val preparacion = esquema.getJSONArray("setupQueries")
                for (i in 0 until preparacion.length()) db.execSQL(preparacion.getString(i))
                db.version = version
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        }
    }

    private fun viaje() = ViajeEntity(
        UUID.randomUUID().toString(), "Ana", "ABCD12", "Empresa",
        "Santiago", "Providencia", 100, System.currentTimeMillis()
    )

    private fun boleta(viajeId: String, propietario: String, revision: Long, ruta: String) =
        BoletaEntity(viajeId, propietario, ruta, "image/jpeg", 100, 100, 100, revision)
}
