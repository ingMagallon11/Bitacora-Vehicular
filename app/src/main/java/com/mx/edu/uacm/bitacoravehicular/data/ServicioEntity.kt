package com.mx.edu.uacm.bitacoravehicular.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "servicios")
data class ServicioEntity(

    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,

    val categoria: String,

    val nombreServicio: String,

    val fecha: String,

    val kilometraje: Int,

    val costo: Double,

    val observaciones: String,

    val vehiculoId: Int = 1

)