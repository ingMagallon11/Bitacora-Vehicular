package com.mx.edu.uacm.bitacoravehicular.data

import android.content.Context
import android.net.Uri
import android.widget.ImageView
import com.mx.edu.uacm.bitacoravehicular.R
import java.io.File
import java.io.FileOutputStream

object VehiculoActivoHelper {

    private const val PREFS_NAME = "garaje_activo_prefs"
    private const val KEY_VEHICULO_ID = "vehiculo_activo_id"

    fun guardarIdActivo(context: Context, id: Int) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_VEHICULO_ID, id)
            .apply()
    }

    fun obtenerIdActivo(context: Context): Int {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt(KEY_VEHICULO_ID, -1)
    }

    suspend fun obtenerOCrearVehiculoActivo(context: Context): VehiculoEntity {
        val dao = VehiculoDatabase.getInstance(context).vehiculoDao()
        var lista = dao.obtenerTodos()

        if (lista.isEmpty()) {
            val inicial = VehiculoEntity(
                marca = "Chevrolet",
                modelo = "Aveo HB",
                anio = "2025",
                placas = "ABC-123-A",
                combustible = "Gasolina",
                aceiteRecomendado = "5W-30 Sintético",
                kilometrajeActual = 12500,
                intervaloServicioKm = 5000,
                kilometrajeUltimoServicio = 10000
            )
            val nuevoId = dao.insertar(inicial).toInt()
            guardarIdActivo(context, nuevoId)
            lista = dao.obtenerTodos()
        }

        val idGuardado = obtenerIdActivo(context)
        val activo = lista.firstOrNull { it.id == idGuardado } ?: lista.first().also {
            guardarIdActivo(context, it.id)
        }
        return activo
    }

    fun copiarImagenAInterno(context: Context, uri: Uri): String? {
        return try {
            val carpeta = File(context.filesDir, "fotos_vehiculos").apply { mkdirs() }
            val destino = File(carpeta, "auto_${System.currentTimeMillis()}.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destino).use { output ->
                    input.copyTo(output)
                }
            }
            destino.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    fun eliminarArchivoFoto(ruta: String?) {
        if (ruta.isNullOrBlank()) return
        try {
            val file = File(ruta)
            if (file.exists()) file.delete()
        } catch (_: Exception) {
        }
    }

    fun cargarFotoEnImageView(imageView: ImageView, rutaFoto: String?) {
        if (!rutaFoto.isNullOrBlank()) {
            val archivo = File(rutaFoto)
            if (archivo.exists()) {
                imageView.setImageURI(null)
                imageView.setImageURI(Uri.fromFile(archivo))
                return
            }
        }
        imageView.setImageResource(R.drawable.imgvehiculo)
    }
}