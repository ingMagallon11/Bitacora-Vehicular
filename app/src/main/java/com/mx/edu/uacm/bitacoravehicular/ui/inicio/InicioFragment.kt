package com.mx.edu.uacm.bitacoravehicular.ui.inicio

import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.card.MaterialCardView
import com.mx.edu.uacm.bitacoravehicular.data.AppDatabase
import com.mx.edu.uacm.bitacoravehicular.data.ServicioEntity
import com.mx.edu.uacm.bitacoravehicular.data.VehiculoActivoHelper
import com.mx.edu.uacm.bitacoravehicular.databinding.FragmentInicioBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.Normalizer
import java.util.Locale

class InicioFragment : Fragment() {

    private var _binding: FragmentInicioBinding? = null
    private val binding get() = _binding!!

    private var listaServicios: List<ServicioEntity> = emptyList()
    private var sistemaSeleccionado: String = "Motor"

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentInicioBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        configurarEventos()
        cargarDatosDesdeRoom()
    }

    override fun onResume() {
        super.onResume()
        cargarDatosDesdeRoom()
    }

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        if (!hidden && _binding != null) {
            cargarDatosDesdeRoom()
        }
    }

    private fun obtenerMapaTarjetas(): List<Pair<MaterialCardView, String>> {
        return listOf(
            binding.cardMotor to "Motor",
            binding.cardTransmision to "Transmisión",
            binding.cardFrenos to "Frenos",
            binding.cardSuspension to "Suspensión",
            binding.cardElectrico to "Sistema eléctrico",
            binding.cardAire to "Aire acondicionado",
            binding.cardLlantas to "Llantas",
            binding.cardCombustible to "Combustible",
            binding.cardDireccion to "Dirección",
            binding.cardVerificacion to "Verificación"
        )
    }

    private fun configurarEventos() {
        obtenerMapaTarjetas().forEach { (card, nombreCategoria) ->
            card.setOnClickListener {
                sistemaSeleccionado = nombreCategoria
                actualizarDetalleSistema(nombreCategoria)
            }
        }
    }

    private fun cargarDatosDesdeRoom() {
        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            val context = requireContext()
            val vehiculoActivo = VehiculoActivoHelper.obtenerOCrearVehiculoActivo(context)
            val database = AppDatabase.getDatabase(context)
            val serviciosVehiculo = database.servicioDao()
                .obtenerServiciosPorVehiculo(vehiculoActivo.id)

            withContext(Dispatchers.Main) {
                if (_binding == null) return@withContext
                listaServicios = serviciosVehiculo

                // Foto, nombre y placas del vehículo activo
                VehiculoActivoHelper.cargarFotoEnImageView(
                    binding.imgvehiculo,
                    vehiculoActivo.rutaFotoLocal
                )
                val placasTexto = if (vehiculoActivo.placas.isNotBlank()) {
                    " • ${vehiculoActivo.placas}"
                } else {
                    ""
                }
                binding.txtVehiculoNombre.text = "${vehiculoActivo.nombreCompleto()}$placasTexto"

                // Kilometraje y último servicio exclusivo de este vehículo
                val kmMaximoServicios = serviciosVehiculo.maxOfOrNull { it.kilometraje } ?: 0
                val kmActual = maxOf(vehiculoActivo.kilometrajeActual, kmMaximoServicios)
                val ultimoServicio = serviciosVehiculo.maxByOrNull { it.id }

                binding.txtVehiculoKilometraje.text =
                    String.format(Locale.US, "Kilometraje: %,d km", kmActual)
                binding.txtVehiculoUltimoServicio.text = if (ultimoServicio != null) {
                    "Último mantenimiento: ${ultimoServicio.nombreServicio}"
                } else {
                    "Último mantenimiento: Sin registros"
                }

                actualizarEstadoBotonesPorVehiculo()
                actualizarDetalleSistema(sistemaSeleccionado)
            }
        }
    }

    private fun actualizarEstadoBotonesPorVehiculo() {
        obtenerMapaTarjetas().forEach { (card, nombreCategoria) ->
            val objetivo = normalizarTexto(nombreCategoria)
            val tieneRegistros = listaServicios.any {
                coincideCategoria(normalizarTexto(it.categoria), objetivo)
            }
            card.alpha = if (tieneRegistros) 1.0f else 0.65f
        }
    }

    private fun actualizarDetalleSistema(categoriaBuscada: String) {
        resaltarTarjetaActiva(categoriaBuscada)

        val objetivo = normalizarTexto(categoriaBuscada)
        val servicioCategoria = listaServicios
            .filter { coincideCategoria(normalizarTexto(it.categoria), objetivo) }
            .maxByOrNull { it.id }

        binding.txtCategoria.text = categoriaBuscada

        if (servicioCategoria != null) {
            val kmFormateado = String.format(Locale.US, "%,d", servicioCategoria.kilometraje)
            binding.txtServicio.text = "Último servicio: ${servicioCategoria.nombreServicio}"
            binding.txtFecha.text = "Fecha: ${servicioCategoria.fecha}"
            binding.txtKilometraje.text = "Kilometraje: $kmFormateado km"
            binding.txtCosto.text = String.format(Locale.US, "Costo: $%,.2f", servicioCategoria.costo)
        } else {
            binding.txtServicio.text = "Último servicio: Sin registros aún"
            binding.txtFecha.text = "Fecha: --/--/--"
            binding.txtKilometraje.text = "Kilometraje: -- km"
            binding.txtCosto.text = "Costo: $0.00"
        }
    }

    private fun resaltarTarjetaActiva(categoriaActiva: String) {
        val grosorBorde = (2 * resources.displayMetrics.density).toInt()
        val colorNeon = Color.parseColor("#A3FF12")

        obtenerMapaTarjetas().forEach { (card, nombre) ->
            if (nombre == categoriaActiva) {
                card.strokeColor = colorNeon
                card.strokeWidth = grosorBorde
                card.alpha = 1.0f
            } else {
                card.strokeWidth = 0
            }
        }
    }

    private fun normalizarTexto(texto: String): String {
        val sinAcentos = Normalizer.normalize(texto.trim().lowercase(Locale.ROOT), Normalizer.Form.NFD)
        return sinAcentos.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
    }

    private fun coincideCategoria(categoriaRegistro: String, categoriaObjetivo: String): Boolean {
        if (categoriaRegistro == categoriaObjetivo) return true
        if (categoriaObjetivo.contains("electrico") && categoriaRegistro.contains("electrico")) return true
        if (categoriaObjetivo.contains("aire") && categoriaRegistro.contains("aire")) return true
        return false
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}