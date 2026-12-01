package com.mx.edu.uacm.bitacoravehicular.data

import android.content.Context
import com.google.android.gms.tasks.Task
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

object FirebaseSyncHelper {

    private val auth: FirebaseAuth get() = FirebaseAuth.getInstance()
    private val db: FirebaseFirestore get() = FirebaseFirestore.getInstance()

    fun usuarioActualEmail(): String? = auth.currentUser?.email

    fun haySesionActiva(): Boolean = auth.currentUser != null

    fun cerrarSesion() {
        auth.signOut()
    }

    private fun coleccionVehiculos() = auth.currentUser?.uid?.let { uid ->
        db.collection("usuarios").document(uid).collection("vehiculos")
    }

    private fun coleccionServicios() = auth.currentUser?.uid?.let { uid ->
        db.collection("usuarios").document(uid).collection("servicios")
    }

    fun sincronizarVehiculoAsync(vehiculo: VehiculoEntity) {
        val col = coleccionVehiculos() ?: return
        CoroutineScope(Dispatchers.IO).launch {
            try {
                col.document(vehiculo.id.toString()).set(vehiculo.aMapa()).awaitTask()
            } catch (_: Exception) {
            }
        }
    }

    fun eliminarVehiculoAsync(vehiculoId: Int) {
        val col = coleccionVehiculos() ?: return
        CoroutineScope(Dispatchers.IO).launch {
            try {
                col.document(vehiculoId.toString()).delete().awaitTask()
            } catch (_: Exception) {
            }
        }
    }

    fun sincronizarServicioAsync(servicio: ServicioEntity) {
        val col = coleccionServicios() ?: return
        CoroutineScope(Dispatchers.IO).launch {
            try {
                col.document(servicio.id.toString()).set(servicio.aMapa()).awaitTask()
            } catch (_: Exception) {
            }
        }
    }

    fun eliminarServicioAsync(servicioId: Int) {
        val col = coleccionServicios() ?: return
        CoroutineScope(Dispatchers.IO).launch {
            try {
                col.document(servicioId.toString()).delete().awaitTask()
            } catch (_: Exception) {
            }
        }
    }

    suspend fun respaldarTodoEnNube(context: Context): Result<String> = withContext(Dispatchers.IO) {
        val colVehiculos = coleccionVehiculos()
            ?: return@withContext Result.failure(IllegalStateException("Inicia sesión para respaldar"))
        val colServicios = coleccionServicios()
            ?: return@withContext Result.failure(IllegalStateException("Inicia sesión para respaldar"))

        return@withContext try {
            val vehiculos = VehiculoDatabase.getInstance(context).vehiculoDao().obtenerTodos()
            val servicios = AppDatabase.getDatabase(context).servicioDao().obtenerServicios()

            vehiculos.forEach { v ->
                colVehiculos.document(v.id.toString()).set(v.aMapa()).awaitTask()
            }
            servicios.forEach { s ->
                colServicios.document(s.id.toString()).set(s.aMapa()).awaitTask()
            }

            Result.success("Respaldo completado: ${vehiculos.size} vehículo(s) y ${servicios.size} servicio(s)")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun restaurarDesdeNube(context: Context): Result<String> = withContext(Dispatchers.IO) {
        val colVehiculos = coleccionVehiculos()
            ?: return@withContext Result.failure(IllegalStateException("Inicia sesión para restaurar"))
        val colServicios = coleccionServicios()
            ?: return@withContext Result.failure(IllegalStateException("Inicia sesión para restaurar"))

        return@withContext try {
            val snapVehiculos = colVehiculos.get().awaitTask()
            val snapServicios = colServicios.get().awaitTask()

            val vehiculoDao = VehiculoDatabase.getInstance(context).vehiculoDao()
            val servicioDao = AppDatabase.getDatabase(context).servicioDao()
            val idsServiciosLocales = servicioDao.obtenerServicios().map { it.id }.toSet()

            var vehiculosRestaurados = 0
            for (doc in snapVehiculos.documents) {
                val v = VehiculoEntity(
                    id = (doc.getLong("id") ?: doc.id.toLongOrNull() ?: 0L).toInt(),
                    marca = doc.getString("marca").orEmpty(),
                    modelo = doc.getString("modelo").orEmpty(),
                    anio = doc.getString("anio").orEmpty(),
                    placas = doc.getString("placas").orEmpty(),
                    vin = doc.getString("vin").orEmpty(),
                    color = doc.getString("color").orEmpty(),
                    combustible = doc.getString("combustible") ?: "Gasolina",
                    aceiteRecomendado = doc.getString("aceiteRecomendado").orEmpty(),
                    kilometrajeActual = (doc.getLong("kilometrajeActual") ?: 0L).toInt(),
                    intervaloServicioKm = (doc.getLong("intervaloServicioKm") ?: 5000L).toInt(),
                    kilometrajeUltimoServicio = (doc.getLong("kilometrajeUltimoServicio") ?: 0L).toInt(),
                    aseguradora = doc.getString("aseguradora").orEmpty(),
                    numeroPoliza = doc.getString("numeroPoliza").orEmpty(),
                    telefonoSeguro = doc.getString("telefonoSeguro").orEmpty(),
                    vigenciaSeguro = doc.getString("vigenciaSeguro").orEmpty(),
                    rutaFotoLocal = null
                )
                if (v.id > 0) {
                    vehiculoDao.insertar(v)
                    vehiculosRestaurados++
                }
            }

            var serviciosRestaurados = 0
            for (doc in snapServicios.documents) {
                val s = ServicioEntity(
                    id = (doc.getLong("id") ?: doc.id.toLongOrNull() ?: 0L).toInt(),
                    categoria = doc.getString("categoria").orEmpty(),
                    nombreServicio = doc.getString("nombreServicio").orEmpty(),
                    fecha = doc.getString("fecha").orEmpty(),
                    kilometraje = (doc.getLong("kilometraje") ?: 0L).toInt(),
                    costo = doc.getDouble("costo") ?: 0.0,
                    observaciones = doc.getString("observaciones").orEmpty(),
                    vehiculoId = (doc.getLong("vehiculoId") ?: 1L).toInt()
                )
                if (s.id > 0) {
                    if (idsServiciosLocales.contains(s.id)) {
                        servicioDao.actualizarServicio(s)
                    } else {
                        servicioDao.insertarServicio(s)
                    }
                    serviciosRestaurados++
                }
            }

            if (vehiculosRestaurados > 0) {
                VehiculoActivoHelper.obtenerOCrearVehiculoActivo(context)
            }

            Result.success("Restaurados: $vehiculosRestaurados vehículo(s) y $serviciosRestaurados servicio(s)")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun VehiculoEntity.aMapa(): Map<String, Any> = mapOf(
        "id" to id,
        "marca" to marca,
        "modelo" to modelo,
        "anio" to anio,
        "placas" to placas,
        "vin" to vin,
        "color" to color,
        "combustible" to combustible,
        "aceiteRecomendado" to aceiteRecomendado,
        "kilometrajeActual" to kilometrajeActual,
        "intervaloServicioKm" to intervaloServicioKm,
        "kilometrajeUltimoServicio" to kilometrajeUltimoServicio,
        "aseguradora" to aseguradora,
        "numeroPoliza" to numeroPoliza,
        "telefonoSeguro" to telefonoSeguro,
        "vigenciaSeguro" to vigenciaSeguro
    )

    private fun ServicioEntity.aMapa(): Map<String, Any> = mapOf(
        "id" to id,
        "categoria" to categoria,
        "nombreServicio" to nombreServicio,
        "fecha" to fecha,
        "kilometraje" to kilometraje,
        "costo" to costo,
        "observaciones" to observaciones,
        "vehiculoId" to vehiculoId
    )

    private suspend fun <T> Task<T>.awaitTask(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { result -> cont.resume(result) }
        addOnFailureListener { exception -> cont.resumeWithException(exception) }
    }
}