package com.mx.edu.uacm.bitacoravehicular.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update

@Dao
interface ServicioDao {

    @Insert
    suspend fun insertarServicio(
        servicio: ServicioEntity
    ): Long

    @Update
    suspend fun actualizarServicio(
        servicio: ServicioEntity
    )

    @Delete
    suspend fun eliminarServicio(
        servicio: ServicioEntity
    )

    @Query("SELECT * FROM servicios")
    suspend fun obtenerServicios(): List<ServicioEntity>

    @Query("SELECT * FROM servicios WHERE vehiculoId = :vehiculoId ORDER BY id DESC")
    suspend fun obtenerServiciosPorVehiculo(vehiculoId: Int): List<ServicioEntity>

}