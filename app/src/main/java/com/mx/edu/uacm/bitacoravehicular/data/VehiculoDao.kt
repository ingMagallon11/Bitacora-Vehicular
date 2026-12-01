package com.mx.edu.uacm.bitacoravehicular.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update

@Dao
interface VehiculoDao {
    @Query("SELECT * FROM vehiculos ORDER BY id ASC")
    suspend fun obtenerTodos(): List<VehiculoEntity>

    @Query("SELECT * FROM vehiculos WHERE id = :id LIMIT 1")
    suspend fun obtenerPorId(id: Int): VehiculoEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertar(vehiculo: VehiculoEntity): Long

    @Update
    suspend fun actualizar(vehiculo: VehiculoEntity)

    @Delete
    suspend fun eliminar(vehiculo: VehiculoEntity)
}