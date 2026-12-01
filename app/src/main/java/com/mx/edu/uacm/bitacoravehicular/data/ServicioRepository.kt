package com.mx.edu.uacm.bitacoravehicular.data

class ServicioRepository(
    private val servicioDao: ServicioDao
) {

    suspend fun insertarServicio(
        servicio: ServicioEntity
    ) {
        servicioDao.insertarServicio(servicio)
    }

    suspend fun obtenerServicios():
            List<ServicioEntity> {

        return servicioDao.obtenerServicios()
    }

    suspend fun actualizarServicio(
        servicio: ServicioEntity
    ) {
        servicioDao.actualizarServicio(servicio)
    }

    suspend fun eliminarServicio(
        servicio: ServicioEntity
    ) {
        servicioDao.eliminarServicio(servicio)
    }
}