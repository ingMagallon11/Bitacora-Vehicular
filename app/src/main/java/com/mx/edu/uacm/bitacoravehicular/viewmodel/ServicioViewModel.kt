package com.mx.edu.uacm.bitacoravehicular.viewmodel

import androidx.lifecycle.ViewModel
import com.mx.edu.uacm.bitacoravehicular.data.ServicioEntity
import com.mx.edu.uacm.bitacoravehicular.data.ServicioRepository

class ServicioViewModel(
    private val repository: ServicioRepository
) : ViewModel() {

    suspend fun insertarServicio(
        servicio: ServicioEntity
    ) {
        repository.insertarServicio(servicio)
    }

    suspend fun obtenerServicios():
            List<ServicioEntity> {

        return repository.obtenerServicios()
    }

    suspend fun actualizarServicio(
        servicio: ServicioEntity
    ) {
        repository.actualizarServicio(servicio)
    }

    suspend fun eliminarServicio(
        servicio: ServicioEntity
    ) {
        repository.eliminarServicio(servicio)
    }
}