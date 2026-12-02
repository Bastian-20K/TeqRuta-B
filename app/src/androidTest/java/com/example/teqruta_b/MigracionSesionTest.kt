package com.example.teqruta_b

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.teqruta_b.data.local.AppDatabase
import com.example.teqruta_b.data.local.entity.EstadoSincronizacion
import com.example.teqruta_b.data.local.entity.ViajeEntity
import com.example.teqruta_b.data.repository.RoomViajeRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class MigracionSesionTest {
    private val contexto: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun migracionConservaViajesV1SinAsignarlosASesiones() = runBlocking {
        val nombre = "migracion-${UUID.randomUUID()}.db"
        val id = UUID.randomUUID().toString()
        try {
            crearBaseV1(nombre).use { db ->
                db.execSQL("""
                    INSERT INTO viajes (id, tecnico, matricula, vehiculo, origen, destino, odometroInicio,
                        inicioUtc, modificadoUtc, estado, sincronizacion, revisionLocal, indicadorActivo)
                    VALUES (?, 'Ana', 'ABCD12', 'Empresa', 'Santiago', 'Providencia', 100,
                        1000, 1000, 'EN_CURSO', 'PENDIENTE', 1, 1)
                """.trimIndent(), arrayOf(id))
            }
            Room.databaseBuilder(contexto, AppDatabase::class.java, nombre)
                .addMigrations(AppDatabase.MIGRACION_1_2, AppDatabase.MIGRACION_2_3).build().usar { db ->
                    assertEquals(3, db.openHelper.writableDatabase.version)
                    val sinCuenta = RoomViajeRepository(db)
                    val esperado = ViajeEntity(
                        id = id,
                        tecnico = "Ana",
                        matricula = "ABCD12",
                        vehiculo = "Empresa",
                        origen = "Santiago",
                        destino = "Providencia",
                        odometroInicio = 100,
                        inicioUtc = 1000L
                    )
                    assertEquals(esperado, sinCuenta.activo.first())
                    assertEquals(1, db.viajes().contarSinPropietario().first())
                    val cuenta = RoomViajeRepository(db, "prueba:1")
                    assertNull(cuenta.obtener(id))
                    assertTrue(cuenta.pendientes.first().isEmpty())
                    val propio = cuenta.iniciar(viaje())
                    assertEquals(propio, cuenta.activo.first())
                    assertEquals(esperado, sinCuenta.activo.first())
                }
        } finally {
            contexto.deleteDatabase(nombre)
        }
    }

    private fun crearBaseV1(nombre: String): SQLiteDatabase {
        val rutaEsquema = "${AppDatabase::class.java.name}/1.json"
        val esquema = InstrumentationRegistry.getInstrumentation().context.assets.open(rutaEsquema)
            .bufferedReader().use { JSONObject(it.readText()).getJSONObject("database") }
        check(esquema.getInt("version") == 1)
        val archivo = contexto.getDatabasePath(nombre)
        check(archivo.parentFile?.let { it.isDirectory || it.mkdirs() } == true)
        // El JSON exportado crea la base v1, incluida la identidad que Room espera encontrar.
        return SQLiteDatabase.openOrCreateDatabase(archivo, null).also { db ->
            try {
                db.beginTransaction()
                try {
                    val entidades = esquema.getJSONArray("entities")
                    for (i in 0 until entidades.length()) {
                        val entidad = entidades.getJSONObject(i)
                        val tabla = entidad.getString("tableName")
                        db.execSQL(entidad.getString("createSql").replace("\${TABLE_NAME}", tabla))
                        val indices = entidad.getJSONArray("indices")
                        for (j in 0 until indices.length()) {
                            db.execSQL(indices.getJSONObject(j).getString("createSql")
                                .replace("\${TABLE_NAME}", tabla))
                        }
                    }
                    val preparacion = esquema.getJSONArray("setupQueries")
                    for (i in 0 until preparacion.length()) db.execSQL(preparacion.getString(i))
                    db.version = 1
                    db.setTransactionSuccessful()
                } finally {
                    db.endTransaction()
                }
            } catch (error: Exception) {
                db.close()
                throw error
            }
        }
    }

    @Test
    fun confirmarPorUuidPropietarioYRevisionConservaEdicionesYSeparaCuentas() = runBlocking {
        Room.inMemoryDatabaseBuilder(contexto, AppDatabase::class.java).build().usar { db ->
            val a = RoomViajeRepository(db, "prueba:1")
            val b = RoomViajeRepository(db, "prueba:2")
            val dao = db.viajes()
            val activo = a.iniciar(viaje())
            val original = a.finalizar(activo.id, 110, 100)
            val activoB = b.iniciar(viaje())
            assertEquals(listOf(activoB), b.pendientes.first())
            assertTrue(b.historial.first().isEmpty())
            assertNull(b.obtener(original.id))
            assertTrue(runCatching { b.editar(original.id, "Otro", "Otro", 0) }.isFailure)

            val editado = a.editar(original.id, "Talcahuano", "Clínica Biobío", 150)
            assertEquals(0, dao.confirmar("prueba:1", original.id, original.revisionLocal, 0, 10, 1600))
            assertEquals(0, dao.confirmar("prueba:2", editado.id, editado.revisionLocal, 0, 10, 1650))
            assertEquals(0, dao.registrarError("prueba:1", original.id, original.revisionLocal, "HTTP 409", true))
            assertEquals(listOf(editado), a.pendientes.first())
            assertEquals(1, dao.confirmar("prueba:1", editado.id, editado.revisionLocal, 1, 10, 1650))
            val sincronizado = requireNotNull(a.obtener(editado.id))
            assertEquals(EstadoSincronizacion.SINCRONIZADO, sincronizado.sincronizacion)
            assertEquals(1L, sincronizado.versionServidor)
            assertEquals(1650, sincronizado.costoProvisional)
            assertTrue(a.pendientes.first().isEmpty())
            assertEquals(activoB, b.activo.first())
        }
    }

    @Test
    fun priorizaCierresYSeparaErroresTemporalesDeConflictos() = runBlocking {
        Room.inMemoryDatabaseBuilder(contexto, AppDatabase::class.java).build().usar { db ->
            val cuenta = "prueba:1"
            val repo = RoomViajeRepository(db, cuenta)
            val dao = db.viajes()
            val anterior = repo.iniciar(viaje())
            val cerrado = repo.finalizar(anterior.id, 110, null)
            val nuevo = repo.iniciar(viaje())
            assertEquals(listOf(cerrado.id, nuevo.id), repo.pendientes.first().map { it.id })
            assertEquals(1, dao.registrarError(cuenta, cerrado.id, cerrado.revisionLocal, "HTTP 503", false))
            assertEquals(cerrado.id, repo.pendientes.first().first().id)
            assertEquals(1, dao.registrarError(cuenta, cerrado.id, cerrado.revisionLocal, "HTTP 409", true, 409))
            assertEquals(EstadoSincronizacion.ERROR, repo.obtener(cerrado.id)?.sincronizacion)
            assertEquals(cerrado.revisionLocal, repo.obtener(cerrado.id)?.revisionLocal)
            assertEquals(listOf(nuevo.id), repo.pendientes.first().map { it.id })
            assertTrue(dao.hayCierreRechazado(cuenta, nuevo.inicioUtc))
            val editado = repo.editar(cerrado.id, "Talcahuano", "Clínica Biobío", 100)
            assertEquals(EstadoSincronizacion.ERROR, editado.sincronizacion)
            assertEquals(409, editado.codigoErrorSync)
            assertEquals(listOf(nuevo.id), repo.pendientes.first().map { it.id })
        }
    }

    private suspend fun AppDatabase.usar(bloque: suspend (AppDatabase) -> Unit) {
        try {
            bloque(this)
        } finally {
            close()
        }
    }

    private fun viaje() = ViajeEntity(
        id = UUID.randomUUID().toString(),
        tecnico = "Ana",
        matricula = "ABCD12",
        vehiculo = "Empresa",
        origen = "Santiago",
        destino = "Providencia",
        odometroInicio = 100,
        inicioUtc = System.currentTimeMillis()
    )
}
