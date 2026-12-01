package com.mx.edu.uacm.bitacoravehicular.data

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [ServicioEntity::class],
    version = 2,
    exportSchema = false
)
abstract class ServicioDatabase : RoomDatabase() {
    abstract fun servicioDao(): ServicioDao
}