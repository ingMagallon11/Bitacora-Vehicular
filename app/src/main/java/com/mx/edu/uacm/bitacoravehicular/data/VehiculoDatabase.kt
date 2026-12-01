package com.mx.edu.uacm.bitacoravehicular.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [VehiculoEntity::class], version = 1, exportSchema = false)
abstract class VehiculoDatabase : RoomDatabase() {

    abstract fun vehiculoDao(): VehiculoDao

    companion object {
        @Volatile
        private var INSTANCE: VehiculoDatabase? = null

        fun getInstance(context: Context): VehiculoDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    VehiculoDatabase::class.java,
                    "vehiculos_garaje_db"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}