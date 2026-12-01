package com.mx.edu.uacm.bitacoravehicular.data

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object AppDatabase {

    private var database: ServicioDatabase? = null

    private val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE servicios ADD COLUMN vehiculoId INTEGER NOT NULL DEFAULT 1")
        }
    }

    fun getDatabase(
        context: Context
    ): ServicioDatabase {

        if (database == null) {

            database = Room.databaseBuilder(
                context.applicationContext,
                ServicioDatabase::class.java,
                "bitacora_vehicular_db"
            )
                .addMigrations(MIGRATION_1_2)
                .fallbackToDestructiveMigration()
                .build()

        }

        return database!!

    }
}