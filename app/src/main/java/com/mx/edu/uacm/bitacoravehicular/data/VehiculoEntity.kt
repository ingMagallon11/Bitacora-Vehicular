package com.mx.edu.uacm.bitacoravehicular.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "vehiculos")
data class VehiculoEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val marca: String,
    val modelo: String,
    val anio: String,
    val placas: String,
    val vin: String = "",
    val color: String = "",
    val combustible: String = "Gasolina",
    val aceiteRecomendado: String = "",
    val kilometrajeActual: Int = 0,
    val intervaloServicioKm: Int = 5000,
    val kilometrajeUltimoServicio: Int = 0,
    val aseguradora: String = "",
    val numeroPoliza: String = "",
    val telefonoSeguro: String = "",
    val vigenciaSeguro: String = "",
    val rutaFotoLocal: String? = null
) {
    fun nombreCompleto(): String = listOf(marca, modelo, anio)
        .filter { it.isNotBlank() }
        .joinToString(" ")
}