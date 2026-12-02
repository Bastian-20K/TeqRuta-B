package com.example.teqruta_b

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Process
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.teqruta_b.data.local.AppDatabase
import com.example.teqruta_b.data.local.entity.EstadoSincronizacion
import com.example.teqruta_b.data.local.entity.EstadoViajeLocal
import com.example.teqruta_b.data.local.entity.ViajeEntity
import com.example.teqruta_b.data.repository.OperacionViajeException
import com.example.teqruta_b.data.repository.RoomViajeRepository
import com.example.teqruta_b.model.EstadoViaje
import com.example.teqruta_b.viewmodel.ViajeViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class ViajeRoomTest {
    private val contexto: Context = ApplicationProvider.getApplicationContext()
    private val nombre = "viaje-room-${UUID.randomUUID()}.db"
    private lateinit var db: AppDatabase

    @Before
    fun abrirBase() {
        db = abrir()
    }

    @After
    fun cerrarBase() {
        if (::db.isInitialized) db.close()
        contexto.deleteDatabase(nombre)
    }

    @Test
    fun insertaYRecuperaPorUuidYComoViajeActivo() = runBlocking {
        val repo = RoomViajeRepository(db)
        val viaje = nuevoViaje()
        assertEquals(viaje, repo.iniciar(viaje))
        assertEquals(viaje, repo.obtener(viaje.id))
        assertEquals(viaje, repo.observar(viaje.id).first())
        assertEquals(viaje, repo.activo.first())
        assertEquals(listOf(viaje), repo.pendientes.first())
        assertTrue(repo.historial.first().isEmpty())
    }

    @Test
    fun soloUnoDeDosIniciosConcurrentesSeGuarda() = runBlocking {
        val repo = RoomViajeRepository(db)
        val viajes = List(2) { nuevoViaje() }
        val resultados = viajes.map { viaje ->
            async(Dispatchers.Default) { runCatching { repo.iniciar(viaje) } }
        }.awaitAll()

        assertEquals(1, resultados.count { it.isSuccess })
        assertTrue(resultados.single { it.isFailure }.exceptionOrNull() is OperacionViajeException)
        val activo = repo.activo.first()
        assertEquals(resultados.single { it.isSuccess }.getOrThrow(), activo)
        assertEquals(1, viajes.count { repo.obtener(it.id) != null })
    }

    @Test
    fun sqliteRechazaDuplicarElIndicadorActivoYElUuid() = runBlocking {
        val repositorio = RoomViajeRepository(db)
        val primero = repositorio.iniciar(nuevoViaje())
        val segundo = nuevoViaje()

        assertTrue(runCatching { db.viajes().insertarActivo(segundo) }.isFailure)
        assertNull(repositorio.obtener(segundo.id))
        val cerrado = repositorio.finalizar(primero.id, 1025, null)
        assertTrue(runCatching { db.viajes().insertarActivo(primero) }.isFailure)
        assertEquals(cerrado, repositorio.obtener(primero.id))
        assertEquals(segundo, repositorio.iniciar(segundo))
    }

    @Test
    fun rechazaEditarUnViajeActivoSinCambiarElRegistro() = runBlocking {
        val repo = RoomViajeRepository(db)
        val activo = repo.iniciar(nuevoViaje())
        val resultado = runCatching { repo.editar(activo.id, "Talcahuano", "Clínica Biobío", 3500) }

        assertTrue(resultado.exceptionOrNull() is OperacionViajeException)
        assertEquals(activo, repo.obtener(activo.id))
        assertTrue(repo.historial.first().isEmpty())
    }

    @Test
    fun soloUnoDeDosCierresConcurrentesSeGuarda() = runBlocking {
        val repo = RoomViajeRepository(db)
        val viaje = repo.iniciar(nuevoViaje())
        val resultados = List(2) {
            async(Dispatchers.Default) { runCatching { repo.finalizar(viaje.id, 1025, 2000) } }
        }.awaitAll()

        assertEquals(1, resultados.count { it.isSuccess })
        assertTrue(resultados.single { it.isFailure }.exceptionOrNull() is OperacionViajeException)
        val cerrado = repo.historial.first().single()
        assertEquals(viaje.id, cerrado.id)
        assertEquals(EstadoViajeLocal.FINALIZADO, cerrado.estado)
        assertEquals(EstadoSincronizacion.PENDIENTE, cerrado.sincronizacion)
        assertEquals(2L, cerrado.revisionLocal)
        assertEquals(5750, cerrado.costoProvisional)
        assertNull(repo.activo.first())
        assertNull(cerrado.indicadorActivo)
    }

    @Test
    fun conservaViajesEnDiscoYElViewModelRecuperaActivoEHistorial() = runBlocking {
        val repo = RoomViajeRepository(db)
        val inicial = repo.iniciar(nuevoViaje())
        val cerrado = repo.finalizar(inicial.id, 1025, 2000)
        val editado = repo.editar(inicial.id, "Talcahuano", "Clínica Biobío", 3500)
        val activo = repo.iniciar(nuevoViaje())
        assertEquals(cerrado.copy(
            origen = "Talcahuano",
            destino = "Clínica Biobío",
            peajes = 3500,
            costoProvisional = 7250,
            revisionLocal = 3L,
            modificadoUtc = editado.modificadoUtc
        ), editado)
        assertTrue(editado.modificadoUtc >= cerrado.modificadoUtc)
        assertEquals(EstadoSincronizacion.PENDIENTE, editado.sincronizacion)
        assertTrue(checkNotNull(cerrado.finUtc) >= inicial.inicioUtc)
        assertEquals(EstadoSincronizacion.PENDIENTE, activo.sincronizacion)

        db.close()
        db = abrir()
        val reabierto = RoomViajeRepository(db)
        assertEquals(editado, reabierto.obtener(inicial.id))
        assertEquals(activo, reabierto.activo.first())
        assertEquals(listOf(editado), reabierto.historial.first())
        assertEquals(setOf(editado.id, activo.id), reabierto.pendientes.first().map { it.id }.toSet())

        val store = ViewModelStore()
        try {
            val vm = withContext(Dispatchers.Main) {
                val factory = viewModelFactory { initializer { ViajeViewModel(reabierto) } }
                ViewModelProvider(store, factory)[ViajeViewModel::class.java]
            }
            val estado = withTimeout(10_000) { vm.estado.first { !it.isRestoring } }
            val historial = withTimeout(10_000) { vm.historial.first { it.isNotEmpty() } }
            assertEquals(activo.id, estado.id)
            assertEquals(EstadoViaje.EN_CURSO, estado.estadoViaje)
            assertEquals(editado.id, historial.single().id)
            assertEquals(7250, historial.single().costoTotal)
        } finally {
            withContext(Dispatchers.Main) { store.clear() }
        }
    }

    @Test
    fun registraFinalizaYEditaSinPermisoDeInternet() = runBlocking {
        assertEquals(
            PackageManager.PERMISSION_DENIED,
            contexto.checkPermission(Manifest.permission.INTERNET, Process.myPid(), Process.myUid())
        )
        val repo = RoomViajeRepository(db)
        val activo = repo.iniciar(nuevoViaje())
        repo.finalizar(activo.id, 1025, 2000)
        val editado = repo.editar(activo.id, "Talcahuano", "Clínica Biobío", 3500)

        assertEquals(7250, editado.costoProvisional)
        assertEquals(3L, editado.revisionLocal)
        assertEquals(listOf(editado), repo.pendientes.first())
        assertEquals(editado, repo.obtener(activo.id))
    }

    private fun abrir() = Room.databaseBuilder(contexto, AppDatabase::class.java, nombre).build()

    private fun nuevoViaje() = ViajeEntity(
        id = UUID.randomUUID().toString(),
        tecnico = "Ana Torres",
        matricula = "ABCD12",
        vehiculo = "Empresa",
        origen = "Concepción",
        destino = "Hospital Regional",
        odometroInicio = 1000,
        inicioUtc = System.currentTimeMillis()
    )
}
